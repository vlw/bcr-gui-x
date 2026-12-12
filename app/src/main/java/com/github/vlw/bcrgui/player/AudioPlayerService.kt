package com.github.vlw.bcrgui.player

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.amr.AmrExtractor
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.github.vlw.bcrgui.MainActivity
import com.github.vlw.bcrgui.data.diagnostics.AppDiagnosticsLog
import com.github.vlw.bcrgui.data.model.AudioOutputMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Immutable
data class PlaybackState(
    val currentUri: String? = null,
    val title: String = "",
    val isReady: Boolean = false,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val audioOutputMode: AudioOutputMode = AudioOutputMode.AUTO,
    val isEarpieceActive: Boolean = false,
    val error: String? = null,
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

@OptIn(UnstableApi::class)
class AudioPlayerService : MediaSessionService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var player: ExoPlayer
    private var mediaSession: MediaSession? = null
    private lateinit var audioManager: AudioManager
    private lateinit var powerManager: PowerManager

    private var sensorManager: SensorManager? = null
    private var proximitySensor: Sensor? = null
    private var proximityListener: SensorEventListener? = null
    private var proximityWakeLock: PowerManager.WakeLock? = null
    private var playWakeLock: PowerManager.WakeLock? = null

    private var audioOutputMode: AudioOutputMode = AudioOutputMode.AUTO
    private var keepAwakeEnabled: Boolean = true
    private var isNearEar: Boolean = false
    private var appliedEarpieceRouting: Boolean = false
    private var audioRoutingModifiedByUs: Boolean = false
    private var proximityPolicy: ProximityPolicy? = null
    private var proximityDebounceJob: Job? = null
    private var proximityArmTimeoutJob: Job? = null
    private var lastLoggedProximityKey: String? = null
    private var positionTickerJob: Job? = null

    private val mediaAudioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    private val earpieceAudioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_VOICE_COMMUNICATION)
        .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
        .build()

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val binder = LocalBinder()

    inner class LocalBinder : Binder() {
        fun getService(): AudioPlayerService = this@AudioPlayerService
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        proximitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
        AppDiagnosticsLog.i(
            "Player",
            "Service created: proxSensor=${proximitySensor?.let { "${it.name} (maxRange=${it.maximumRange})" } ?: "NONE"}, " +
                "audioMode=${audioManager.mode}, musicVol=${audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)}/${audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)}, " +
                "voiceVol=${audioManager.getStreamVolume(AudioManager.STREAM_VOICE_CALL)}/${audioManager.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL)}"
        )

        val extractorsFactory = DefaultExtractorsFactory()
            .setAmrExtractorFlags(AmrExtractor.FLAG_ENABLE_CONSTANT_BITRATE_SEEKING)
        val mediaSourceFactory = ProgressiveMediaSource.Factory(
            DefaultDataSource.Factory(applicationContext),
            extractorsFactory,
        )

        val renderersFactory = DefaultRenderersFactory(applicationContext)
            .setEnableDecoderFallback(true)

        player = ExoPlayer.Builder(applicationContext, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(mediaAudioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        player.volume = 1.0f

        player.addListener(playerListener)

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onBind(intent: Intent?): IBinder {
        val superBinder = super.onBind(intent)
        return if (intent?.action == ACTION_LOCAL_BIND) binder else (superBinder ?: binder)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.isPlaying) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        positionTickerJob?.cancel()
        unregisterProximitySensor()
        releasePlayWakeLock()
        resetAudioRouting()
        mediaSession?.release()
        mediaSession = null
        player.removeListener(playerListener)
        player.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    fun loadAndOptionallyPlay(
        uriStr: String,
        title: String,
        subtitle: String,
        playbackSpeed: Float,
        audioOutputMode: AudioOutputMode,
        keepAwake: Boolean,
        autoPlay: Boolean,
    ) {
        this.audioOutputMode = audioOutputMode
        keepAwakeEnabled = keepAwake
        AppDiagnosticsLog.i(
            "Player",
            "Load: title=\"$title\", mode=$audioOutputMode, speed=$playbackSpeed, autoPlay=$autoPlay, " +
                "musicVol=${audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)}/${audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)}"
        )

        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(uriStr))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(subtitle)
                    .build()
            )
            .build()

        _state.update {
            it.copy(
                currentUri = uriStr,
                title = title,
                isReady = false,
                isPlaying = false,
                positionMs = 0L,
                durationMs = 0L,
                playbackSpeed = playbackSpeed,
                audioOutputMode = audioOutputMode,
                isEarpieceActive = audioOutputMode == AudioOutputMode.EARPIECE,
                error = null,
            )
        }

        if (audioOutputMode == AudioOutputMode.SPEAKER) {
            unregisterProximitySensor()
        }
        updateEffectiveAudioOutput()

        player.setMediaItem(mediaItem)
        player.setPlaybackSpeed(playbackSpeed)
        player.prepare()
        if (autoPlay) {
            player.play()
        } else {
            player.pause()
        }
    }

    fun play() {
        if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0L)
        }
        player.play()
    }

    fun pause() {
        player.pause()
    }

    fun togglePlayPause() {
        if (isEffectivelyPlaying()) pause() else play()
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, player.duration.coerceAtLeast(0L))
        player.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun seekBy(deltaMs: Long) {
        seekTo(player.currentPosition + deltaMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        player.setPlaybackSpeed(speed)
        _state.update { it.copy(playbackSpeed = speed) }
    }

    fun setAudioOutputMode(mode: AudioOutputMode) {
        audioOutputMode = mode
        if (mode == AudioOutputMode.SPEAKER) {
            unregisterProximitySensor()
        } else if (player.isPlaying) {
            registerProximitySensor()
        }
        updateEffectiveAudioOutput()
    }

    fun updatePreferences(audioOutputMode: AudioOutputMode, keepAwake: Boolean) {
        this.audioOutputMode = audioOutputMode
        keepAwakeEnabled = keepAwake
        AppDiagnosticsLog.i("Player", "Preferences updated: mode=$audioOutputMode, keepAwake=$keepAwake")
        if (player.isPlaying) {
            if (audioOutputMode == AudioOutputMode.SPEAKER) {
                unregisterProximitySensor()
            } else {
                registerProximitySensor()
            }
            if (keepAwakeEnabled) acquirePlayWakeLock() else releasePlayWakeLock()
        } else if (audioOutputMode == AudioOutputMode.SPEAKER) {
            unregisterProximitySensor()
        }
        updateEffectiveAudioOutput()
    }

    fun unload() {
        positionTickerJob?.cancel()
        player.stop()
        player.clearMediaItems()
        unregisterProximitySensor()
        releasePlayWakeLock()
        isNearEar = false
        applyAudioOutput(false)
        _state.value = PlaybackState(audioOutputMode = audioOutputMode)
    }

    private fun isEffectivelyPlaying(): Boolean =
        player.playWhenReady &&
            player.playbackState != Player.STATE_IDLE &&
            player.playbackState != Player.STATE_ENDED

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val stateName = when (playbackState) {
                Player.STATE_IDLE -> "IDLE"
                Player.STATE_BUFFERING -> "BUFFERING"
                Player.STATE_READY -> "READY"
                Player.STATE_ENDED -> "ENDED"
                else -> playbackState.toString()
            }
            AppDiagnosticsLog.i("Player", "State=$stateName, playWhenReady=${player.playWhenReady}, dur=${player.duration}ms, vol=${player.volume}")
            when (playbackState) {
                Player.STATE_READY -> {
                    val dur = player.duration.coerceAtLeast(0L)
                    _state.update {
                        it.copy(
                            isReady = true,
                            isPlaying = isEffectivelyPlaying(),
                            durationMs = dur,
                            positionMs = player.currentPosition.coerceAtLeast(0L),
                            error = null,
                        )
                    }
                }
                Player.STATE_ENDED -> {
                    player.pause()
                    player.seekTo(0L)
                    positionTickerJob?.cancel()
                    releasePlayWakeLock()
                    unregisterProximitySensor()
                    if (audioOutputMode != AudioOutputMode.EARPIECE) {
                        applyAudioOutput(false)
                    }
                    _state.update { it.copy(isPlaying = false, isEarpieceActive = appliedEarpieceRouting, positionMs = 0L) }
                }
                Player.STATE_IDLE -> {
                    _state.update { it.copy(isPlaying = false) }
                }
                Player.STATE_BUFFERING -> {
                    // Do not flip isPlaying to false during transient seek buffering
                }
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            val active = isEffectivelyPlaying()
            _state.update {
                it.copy(
                    isPlaying = active,
                    positionMs = player.currentPosition.coerceAtLeast(0L),
                    durationMs = player.duration.coerceAtLeast(it.durationMs),
                )
            }
            if (active) {
                startPositionTicker()
                if (keepAwakeEnabled) acquirePlayWakeLock()
                if (audioOutputMode != AudioOutputMode.SPEAKER) {
                    registerProximitySensor()
                } else {
                    unregisterProximitySensor()
                }
                updateEffectiveAudioOutput()
            } else {
                positionTickerJob?.cancel()
                releasePlayWakeLock()
                unregisterProximitySensor()
                if (audioOutputMode != AudioOutputMode.EARPIECE) {
                    applyAudioOutput(false)
                }
                _state.update { it.copy(isEarpieceActive = appliedEarpieceRouting) }
            }
        }

        override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
            if (playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE) {
                AppDiagnosticsLog.w("Player", "Playback suppressed: reason=$playbackSuppressionReason")
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
            if (audioGroups.isEmpty()) {
                AppDiagnosticsLog.w("Player", "Tracks changed: NO audio tracks found (totalGroups=${tracks.groups.size})")
            } else {
                val desc = audioGroups.joinToString("; ") { group ->
                    val fmt = if (group.length > 0) group.getTrackFormat(0) else null
                    "selected=${group.isSelected} supported=${group.isSupported} " +
                        "mime=${fmt?.sampleMimeType} codec=${fmt?.codecs} sr=${fmt?.sampleRate}Hz ch=${fmt?.channelCount} br=${fmt?.bitrate}"
                }
                AppDiagnosticsLog.i("Player", "Audio tracks: $desc")
            }
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            AppDiagnosticsLog.e("Player", "Playback error [${error.errorCodeName}]: ${error.localizedMessage}", error)
            _state.update {
                it.copy(
                    isPlaying = false,
                    error = error.localizedMessage ?: "Playback error",
                )
            }
        }
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = serviceScope.launch {
            while (isActive && isEffectivelyPlaying()) {
                _state.update {
                    it.copy(
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                        durationMs = player.duration.coerceAtLeast(it.durationMs),
                    )
                }
                delay(50L)
            }
        }
    }

    private fun updateEffectiveAudioOutput() {
        val wantEarpiece = when (audioOutputMode) {
            AudioOutputMode.SPEAKER -> false
            AudioOutputMode.EARPIECE -> true
            AudioOutputMode.AUTO -> isNearEar && !hasExternalAudioOutput()
        }
        val actualEarpiece = applyAudioOutput(wantEarpiece)
        _state.update {
            it.copy(
                audioOutputMode = audioOutputMode,
                isEarpieceActive = actualEarpiece,
            )
        }
    }

    private fun hasExternalAudioOutput(): Boolean {
        val devices = runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        }.getOrNull() ?: return false
        return devices.any { dev ->
            when (dev.type) {
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_HEARING_AID -> true
                else -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET
            }
        }
    }

    @SuppressLint("WakelockTimeout")
    private fun applyAudioOutput(useEarpiece: Boolean): Boolean {
        if (useEarpiece == appliedEarpieceRouting) {
            // Routing already matches; only refresh screen-off lock when near ear during playback
            if (appliedEarpieceRouting && isNearEar && isEffectivelyPlaying()) {
                acquireProximityScreenOffLock()
            } else {
                releaseProximityScreenOffLock()
            }
            return appliedEarpieceRouting
        }

        val wasPlaying = isEffectivelyPlaying()
        AppDiagnosticsLog.i(
            "AudioRoute",
            "Switching output: useEarpiece=$useEarpiece (mode=$audioOutputMode, isNearEar=$isNearEar, external=${hasExternalAudioOutput()}, wasPlaying=$wasPlaying)"
        )
        if (useEarpiece) {
            val routed = tryRouteToEarpiece()
            if (!routed) {
                // Device has no earpiece (e.g. tablet) or OEM rejected routing — stay on speaker cleanly
                AppDiagnosticsLog.w("AudioRoute", "tryRouteToEarpiece returned false; staying on speaker")
                releaseProximityScreenOffLock()
                return false
            }
            audioRoutingModifiedByUs = true
            appliedEarpieceRouting = true
            player.setAudioAttributes(earpieceAudioAttributes, false)
            if (wasPlaying && !player.playWhenReady) {
                player.play()
            }
            if (isNearEar && isEffectivelyPlaying()) {
                acquireProximityScreenOffLock()
            }
            return true
        } else {
            releaseProximityScreenOffLock()
            appliedEarpieceRouting = false
            resetAudioRouting()
            player.setAudioAttributes(mediaAudioAttributes, true)
            if (wasPlaying && !player.playWhenReady) {
                player.play()
            }
            return false
        }
    }

    private fun tryRouteToEarpiece(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val earpiece = runCatching {
                audioManager.availableCommunicationDevices
                    .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
            }.getOrNull() ?: return false

            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            val ok = runCatching { audioManager.setCommunicationDevice(earpiece) }.getOrDefault(false)
            AppDiagnosticsLog.i("AudioRoute", "setCommunicationDevice(earpiece id=${earpiece.id}) -> $ok")
            if (!ok) {
                runCatching { audioManager.clearCommunicationDevice() }
                audioManager.mode = AudioManager.MODE_NORMAL
                return false
            }
            return true
        } else {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = false
            return true
        }
    }

    private fun resetAudioRouting() {
        if (!audioRoutingModifiedByUs) return
        audioRoutingModifiedByUs = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { audioManager.clearCommunicationDevice() }
        } else {
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = true
        }
        audioManager.mode = AudioManager.MODE_NORMAL
    }

    private fun registerProximitySensor() {
        val sensor = proximitySensor ?: return
        if (proximityListener != null) return

        val policy = ProximityPolicy(sensor.maximumRange)
        proximityPolicy = policy
        lastLoggedProximityKey = null
        AppDiagnosticsLog.i(
            "Proximity",
            "Registered listener on \"${sensor.name}\" (maxRange=${sensor.maximumRange}, nearThreshold=${policy.nearThreshold})"
        )
        proximityDebounceJob?.cancel()
        proximityArmTimeoutJob?.cancel()
        proximityArmTimeoutJob = serviceScope.launch {
            delay(ProximityPolicy.SILENT_STARTUP_ARM_MS)
            policy.onSilentStartupTimeout()
            AppDiagnosticsLog.d("Proximity", "Silent startup arm timeout reached")
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val distance = event.values.firstOrNull() ?: return
                val action = policy.onReading(distance)
                val logKey = "$distance:${action.javaClass.simpleName}"
                if (logKey != lastLoggedProximityKey) {
                    lastLoggedProximityKey = logKey
                    AppDiagnosticsLog.d("Proximity", "Reading=$distance -> $action")
                }
                when (action) {
                    ProximityPolicy.Action.Ignore -> Unit
                    ProximityPolicy.Action.CancelPendingNear -> {
                        proximityDebounceJob?.cancel()
                        proximityDebounceJob = null
                    }
                    is ProximityPolicy.Action.ScheduleNearConfirmation -> {
                        proximityDebounceJob?.cancel()
                        proximityDebounceJob = serviceScope.launch {
                            delay(action.delayMs)
                            if (policy.confirmNear()) {
                                AppDiagnosticsLog.i("Proximity", "Confirmed NEAR after ${action.delayMs}ms debounce")
                                isNearEar = true
                                updateEffectiveAudioOutput()
                            }
                        }
                    }
                    ProximityPolicy.Action.SwitchToSpeaker -> {
                        proximityDebounceJob?.cancel()
                        proximityDebounceJob = null
                        if (isNearEar) {
                            AppDiagnosticsLog.i("Proximity", "FAR detected -> switching back to speaker")
                            isNearEar = false
                            updateEffectiveAudioOutput()
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        proximityListener = listener
        sensorManager?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
    }

    private fun unregisterProximitySensor() {
        proximityDebounceJob?.cancel()
        proximityDebounceJob = null
        proximityArmTimeoutJob?.cancel()
        proximityArmTimeoutJob = null
        proximityPolicy?.reset()
        proximityPolicy = null
        proximityListener?.let { sensorManager?.unregisterListener(it) }
        proximityListener = null
        isNearEar = false
        releaseProximityScreenOffLock()
    }

    private fun acquirePlayWakeLock() {
        if (playWakeLock == null) {
            playWakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "BcrGui::PlaybackWakeLock"
            )
        }
        if (playWakeLock?.isHeld == false) {
            playWakeLock?.acquire(4 * 60 * 60 * 1000L)
        }
    }

    private fun releasePlayWakeLock() {
        if (playWakeLock?.isHeld == true) {
            playWakeLock?.release()
        }
    }

    private fun acquireProximityScreenOffLock() {
        if (proximityWakeLock == null) {
            proximityWakeLock = runCatching {
                powerManager.newWakeLock(
                    PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK,
                    "BcrGui::ProximityWakeLock"
                )
            }.getOrNull()
        }
        if (proximityWakeLock?.isHeld == false) {
            proximityWakeLock?.acquire(4 * 60 * 60 * 1000L)
        }
    }

    private fun releaseProximityScreenOffLock() {
        if (proximityWakeLock?.isHeld == true) {
            proximityWakeLock?.release()
        }
    }

    companion object {
        const val ACTION_LOCAL_BIND = "com.github.vlw.bcrgui.ACTION_LOCAL_BIND"
    }
}
