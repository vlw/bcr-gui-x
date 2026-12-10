package com.github.vlw.bcrgui.player

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import com.github.vlw.bcrgui.data.model.AudioOutputMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PlaybackController(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var service: AudioPlayerService? = null
    private var isBound = false
    private var stateCollectJob: Job? = null
    private var pendingAction: ((AudioPlayerService) -> Unit)? = null

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val localBinder = binder as? AudioPlayerService.LocalBinder ?: return
            val svc = localBinder.getService()
            service = svc
            isBound = true
            stateCollectJob?.cancel()
            stateCollectJob = scope.launch {
                svc.state.collect { _state.value = it }
            }
            pendingAction?.invoke(svc)
            pendingAction = null
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            stateCollectJob?.cancel()
            service = null
            isBound = false
        }
    }

    fun ensureBound() {
        if (isBound) return
        val intent = Intent(context, AudioPlayerService::class.java).apply {
            action = AudioPlayerService.ACTION_LOCAL_BIND
        }
        context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
    }

    private fun withService(block: (AudioPlayerService) -> Unit) {
        val svc = service
        if (svc != null) {
            block(svc)
        } else {
            pendingAction = block
            ensureBound()
        }
    }

    fun load(
        uriStr: String,
        title: String,
        subtitle: String,
        playbackSpeed: Float,
        audioOutputMode: AudioOutputMode,
        keepAwake: Boolean,
        autoPlay: Boolean = false,
    ) {
        withService { svc ->
            svc.loadAndOptionallyPlay(
                uriStr = uriStr,
                title = title,
                subtitle = subtitle,
                playbackSpeed = playbackSpeed,
                audioOutputMode = audioOutputMode,
                keepAwake = keepAwake,
                autoPlay = autoPlay,
            )
        }
    }

    fun togglePlayPause() = withService { it.togglePlayPause() }
    fun play() = withService { it.play() }
    fun pause() = service?.pause()
    fun seekTo(positionMs: Long) = service?.seekTo(positionMs)
    fun seekBy(deltaMs: Long) = service?.seekBy(deltaMs)
    fun setPlaybackSpeed(speed: Float) = withService { it.setPlaybackSpeed(speed) }
    fun setAudioOutputMode(mode: AudioOutputMode) = withService { it.setAudioOutputMode(mode) }
    fun updatePreferences(audioOutputMode: AudioOutputMode, keepAwake: Boolean) {
        service?.updatePreferences(audioOutputMode, keepAwake)
    }
    fun unload() {
        service?.unload()
        _state.value = PlaybackState()
    }
}
