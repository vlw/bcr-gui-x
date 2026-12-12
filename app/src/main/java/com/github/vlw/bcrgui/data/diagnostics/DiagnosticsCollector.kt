package com.github.vlw.bcrgui.data.diagnostics

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Process
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Immutable
import com.github.vlw.bcrgui.BcrGuiApp
import com.github.vlw.bcrgui.BuildConfig
import com.github.vlw.bcrgui.data.parser.FilenamePatternParser
import com.github.vlw.bcrgui.data.permissions.PermissionStatusChecker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Immutable
data class DiagnosticArchive(
    val file: File,
    val fileName: String,
    val sizeBytes: Long,
    val fileCount: Int,
    val sessionLogLines: Int,
)

object DiagnosticsCollector {

    private const val ARCHIVE_DIR_NAME = "diagnostics"
    private const val MAX_RECORDINGS_DUMP = 150
    private const val MAX_LOGCAT_BYTES = 1024 * 1024 // 1 MB cap before compression

    suspend fun collectArchive(app: BcrGuiApp): DiagnosticArchive = withContext(Dispatchers.IO) {
        val now = LocalDateTime.now()
        val stamp = now.format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.US))
        val fileName = "bcr-gui-x-logs-$stamp.tar.gz"
        val epochSec = System.currentTimeMillis() / 1000L

        val outDir = File(app.cacheDir, ARCHIVE_DIR_NAME).apply { mkdirs() }
        // Keep cache clean by removing older diagnostic archives
        outDir.listFiles()?.forEach { old ->
            if (old.isFile && old.name.startsWith("bcr-gui-x-logs-")) {
                old.delete()
            }
        }

        val envReport = buildEnvironmentReport(app)
        val recordingsReport = buildRecordingsReport(app)
        val sessionLog = AppDiagnosticsLog.dumpText()
        val sessionLogLines = AppDiagnosticsLog.entryCount()
        val logcatDump = captureProcessLogcat()

        val readme = buildString {
            appendLine("BCR GUI X — Diagnostic Log Archive")
            appendLine("Generated: $now (${ZoneId.systemDefault().id})")
            appendLine("App version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine()
            appendLine("Files included:")
            appendLine("  1. device_and_environment.txt — device, Android build, permissions, audio devices, proximity sensor, SIM & contacts summary, app settings")
            appendLine("  2. recordings_diagnostics.txt — recordings folder scan summary, filename pattern matching & audio technical details")
            appendLine("  3. app_session.log            — chronological app event log recorded since process launch ($sessionLogLines entries)")
            appendLine("  4. logcat.txt                 — Android logcat output for app PID ${Process.myPid()} (ExoPlayer, AudioTrack, MediaCodec, SensorManager)")
            appendLine()
            appendLine("Note: Audio recording files are never included in this archive.")
        }

        val entries = listOf(
            TarEntry.utf8("README.txt", readme, epochSec),
            TarEntry.utf8("device_and_environment.txt", envReport, epochSec),
            TarEntry.utf8("recordings_diagnostics.txt", recordingsReport, epochSec),
            TarEntry.utf8("app_session.log", sessionLog, epochSec),
            TarEntry.utf8("logcat.txt", logcatDump, epochSec),
        )

        val outFile = File(outDir, fileName)
        FileOutputStream(outFile).use { fos ->
            TarGzWriter.write(fos, entries)
        }

        AppDiagnosticsLog.i(
            "Diagnostics",
            "Collected diagnostic archive: $fileName (${outFile.length()} bytes, ${entries.size} files, $sessionLogLines session lines)"
        )

        DiagnosticArchive(
            file = outFile,
            fileName = fileName,
            sizeBytes = outFile.length(),
            fileCount = entries.size,
            sessionLogLines = sessionLogLines,
        )
    }

    private suspend fun buildEnvironmentReport(app: BcrGuiApp): String = buildString {
        val settings = app.settingsRepository.current()
        val permissions = PermissionStatusChecker.checkAll(
            context = app,
            safStorageManager = app.safStorageManager,
            recordingsDirectoryUri = settings.recordingsDirectoryUri,
        )

        appendLine("=== APP ===")
        appendLine("applicationId: ${BuildConfig.APPLICATION_ID}")
        appendLine("versionName: ${BuildConfig.VERSION_NAME}")
        appendLine("versionCode: ${BuildConfig.VERSION_CODE}")
        appendLine("buildType: ${BuildConfig.BUILD_TYPE}")
        appendLine("pid: ${Process.myPid()}")
        appendLine("processStartedAt: ${Instant.ofEpochMilli(AppDiagnosticsLog.processStartTimeMs).atZone(ZoneId.systemDefault())}")
        appendLine("systemLocale: ${Locale.getDefault()}")
        appendLine("appLocales: ${AppCompatDelegate.getApplicationLocales().toLanguageTags().ifBlank { "(system)" }}")
        appendLine()

        appendLine("=== DEVICE ===")
        appendLine("manufacturer: ${Build.MANUFACTURER}")
        appendLine("brand: ${Build.BRAND}")
        appendLine("model: ${Build.MODEL}")
        appendLine("device: ${Build.DEVICE}")
        appendLine("product: ${Build.PRODUCT}")
        appendLine("hardware: ${Build.HARDWARE}")
        appendLine("board: ${Build.BOARD}")
        appendLine("fingerprint: ${Build.FINGERPRINT}")
        appendLine("androidRelease: ${Build.VERSION.RELEASE}")
        appendLine("sdkInt: ${Build.VERSION.SDK_INT}")
        appendLine("securityPatch: ${Build.VERSION.SECURITY_PATCH}")
        appendLine("supportedAbis: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
        appendLine()

        appendLine("=== PERMISSIONS (${permissions.grantedCount}/${permissions.totalCount}) ===")
        for (item in permissions.items) {
            val tag = if (item.isGranted) "OK" else "MISSING"
            val req = if (item.isRequired) "required" else "optional"
            appendLine("[$tag] ${item.id.name} ($req)")
        }
        appendLine()

        appendLine("=== AUDIO SUBSYSTEM ===")
        val am = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (am == null) {
            appendLine("AudioManager: null")
        } else {
            appendLine("mode: ${audioModeName(am.mode)} (${am.mode})")
            appendLine("ringerMode: ${am.ringerMode}")
            @Suppress("DEPRECATION")
            appendLine("isSpeakerphoneOn: ${am.isSpeakerphoneOn}")
            @Suppress("DEPRECATION")
            appendLine("isBluetoothScoOn: ${am.isBluetoothScoOn}")
            appendLine("isMusicActive: ${am.isMusicActive}")
            appendLine("STREAM_MUSIC volume: ${am.getStreamVolume(AudioManager.STREAM_MUSIC)}/${am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)}")
            appendLine("STREAM_VOICE_CALL volume: ${am.getStreamVolume(AudioManager.STREAM_VOICE_CALL)}/${am.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL)}")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val activeComm = runCatching { am.communicationDevice }.getOrNull()
                appendLine("activeCommunicationDevice: ${activeComm?.let { describeAudioDevice(it) } ?: "none"}")
                val commDevices = runCatching { am.availableCommunicationDevices }.getOrDefault(emptyList())
                appendLine("availableCommunicationDevices (${commDevices.size}):")
                for (dev in commDevices) {
                    appendLine("  - ${describeAudioDevice(dev)}")
                }
            }
            val outputs = runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrDefault(emptyArray())
            appendLine("outputDevices (${outputs.size}):")
            for (dev in outputs) {
                appendLine("  - ${describeAudioDevice(dev)}")
            }
        }
        appendLine()

        appendLine("=== PROXIMITY SENSORS ===")
        val sm = app.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val defaultProx = sm?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
        appendLine("defaultProximitySensor: ${defaultProx?.let { describeSensor(it) } ?: "NONE"}")
        val allProx = sm?.getSensorList(Sensor.TYPE_PROXIMITY).orEmpty()
        appendLine("allProximitySensors (${allProx.size}):")
        for (sensor in allProx) {
            appendLine("  - ${describeSensor(sensor)}")
        }
        appendLine()

        appendLine("=== SIM & CONTACTS ===")
        val hasPhoneState = app.simSlotManager.hasReadPhoneStatePermission()
        appendLine("hasReadPhoneState: $hasPhoneState")
        if (hasPhoneState) {
            val simMap = app.simSlotManager.getSimSlotNames()
            appendLine("resolvedSimSlots: $simMap")
        }
        val hasContacts = app.contactsManager.hasReadContactsPermission()
        appendLine("hasReadContacts: $hasContacts")
        appendLine("deviceCountryIso: ${app.contactsManager.getDeviceCountryIso()}")
        if (hasContacts) {
            val contacts = runCatching { app.contactsManager.getContactsByE164() }.getOrDefault(emptyMap())
            val withPhotos = contacts.values.count { !it.photoThumbnailUri.isNullOrBlank() }
            appendLine("indexedContactsByE164: ${contacts.size}")
            appendLine("contactsWithPhotoUri: $withPhotos")
        }
        appendLine()

        appendLine("=== SETTINGS ===")
        appendLine("recordingsDirReadable: ${app.safStorageManager.formatReadableDirectoryName(settings.recordingsDirectoryUri).ifBlank { "(none)" }}")
        appendLine("hasValidTreeAccess: ${app.safStorageManager.hasValidTreeAccess(settings.recordingsDirectoryUri)}")
        appendLine("filenamePattern: ${settings.filenamePattern}")
        appendLine("audioOutputMode: ${settings.audioOutputMode.name}")
        appendLine("playbackSpeed: ${settings.playbackSpeed}")
        appendLine("seekTimeSeconds: ${settings.seekTimeSeconds}")
        appendLine("keepAwakeWhenPlaying: ${settings.keepAwakeWhenPlaying}")
        appendLine("themeMode: ${settings.themeMode.name}, dynamicColor: ${settings.dynamicColor}, amoledBlack: ${settings.amoledBlack}")
        appendLine("sortMode: ${settings.sortMode.name}")
        appendLine("autoCheckUpdates: ${settings.autoCheckUpdates}, autoDownloadUpdates: ${settings.autoDownloadUpdates}")
        appendLine()

        val pb = app.playbackController.state.value
        appendLine("=== CURRENT PLAYBACK STATE ===")
        appendLine("isReady: ${pb.isReady}, isPlaying: ${pb.isPlaying}, pos: ${pb.positionMs}ms / dur: ${pb.durationMs}ms")
        appendLine("speed: ${pb.playbackSpeed}, outputMode: ${pb.audioOutputMode}, isEarpieceActive: ${pb.isEarpieceActive}")
        appendLine("error: ${pb.error ?: "none"}")
    }

    private suspend fun buildRecordingsReport(app: BcrGuiApp): String = buildString {
        val settings = app.settingsRepository.current()
        val recordings = app.recordingsRepository.recordings.value
        val compiledPattern = runCatching {
            FilenamePatternParser.compile(settings.filenamePattern)
        }.getOrElse {
            FilenamePatternParser.compile(FilenamePatternParser.defaultPattern)
        }

        appendLine("=== RECORDINGS SUMMARY ===")
        appendLine("totalCachedRecordings: ${recordings.size}")
        appendLine("configuredPattern: ${settings.filenamePattern}")
        appendLine("withJsonMetadata: ${recordings.count { it.hasMetadata }}")
        appendLine("withoutJsonMetadata: ${recordings.count { !it.hasMetadata }}")
        appendLine("directionCounts: ${recordings.groupingBy { it.callDirection.name }.eachCount()}")
        appendLine("formatCounts: ${recordings.groupingBy { it.shortFormatLabel }.eachCount()}")
        appendLine("missingDuration: ${recordings.count { it.duration <= 0 }}")
        appendLine("missingAudioTechDetails: ${recordings.count { !it.hasAudioTechDetails }}")
        appendLine()

        appendLine("=== SAMPLE RECORDINGS (up to $MAX_RECORDINGS_DUMP most recent) ===")
        val sorted = recordings.sortedByDescending { it.date }.take(MAX_RECORDINGS_DUMP)
        for ((idx, rec) in sorted.withIndex()) {
            val primaryMatch = FilenamePatternParser.hasExtractedInfo(
                FilenamePatternParser.extractMetadata(rec.audioDisplayName, compiledPattern)
            )
            val fallbackMeta = FilenamePatternParser.extractMetadataWithFallback(rec.audioDisplayName, compiledPattern)
            val fallbackMatch = FilenamePatternParser.hasExtractedInfo(fallbackMeta)
            appendLine(
                "${idx + 1}. file=\"${rec.audioDisplayName}\" | fmt=${rec.shortFormatLabel} mime=${rec.mimeType.ifBlank { "?" }} " +
                    "size=${rec.filesize}B dur=${rec.duration}s sr=${rec.sampleRate}Hz ch=${rec.channelCount} br=${rec.bitrate}bps | " +
                    "json=${rec.hasMetadata} dir=${rec.direction.ifBlank { "NONE" }} sim=${rec.simSlot} | " +
                    "primaryMatch=$primaryMatch fallbackMatch=$fallbackMatch(dir=${fallbackMeta.direction ?: "NONE"})"
            )
        }
    }

    private fun captureProcessLogcat(): String {
        val pid = Process.myPid()
        return runCatching {
            val process = ProcessBuilder(
                "logcat",
                "-d",
                "-v",
                "threadtime",
                "--pid=$pid",
            ).redirectErrorStream(true).start()

            val output = process.inputStream.bufferedReader().use { reader ->
                val sb = StringBuilder(32_768)
                val buf = CharArray(4096)
                while (sb.length < MAX_LOGCAT_BYTES) {
                    val read = reader.read(buf)
                    if (read <= 0) break
                    val allowed = minOf(read, MAX_LOGCAT_BYTES - sb.length)
                    sb.append(buf, 0, allowed)
                }
                sb.toString()
            }
            process.waitFor()
            output.ifBlank { "(logcat returned empty output for PID $pid)\n" }
        }.getOrElse { e ->
            "Failed to capture logcat for PID $pid: ${e.javaClass.simpleName}: ${e.message}\n"
        }
    }

    internal fun audioModeName(mode: Int): String = when (mode) {
        AudioManager.MODE_NORMAL -> "MODE_NORMAL"
        AudioManager.MODE_RINGTONE -> "MODE_RINGTONE"
        AudioManager.MODE_IN_CALL -> "MODE_IN_CALL"
        AudioManager.MODE_IN_COMMUNICATION -> "MODE_IN_COMMUNICATION"
        AudioManager.MODE_CALL_SCREENING -> "MODE_CALL_SCREENING"
        else -> "MODE_UNKNOWN"
    }

    private fun describeAudioDevice(dev: AudioDeviceInfo): String {
        val typeName = when (dev.type) {
            AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "BUILTIN_EARPIECE"
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "BUILTIN_SPEAKER"
            AudioDeviceInfo.TYPE_WIRED_HEADSET -> "WIRED_HEADSET"
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "WIRED_HEADPHONES"
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "BLUETOOTH_SCO"
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "BLUETOOTH_A2DP"
            AudioDeviceInfo.TYPE_USB_DEVICE -> "USB_DEVICE"
            AudioDeviceInfo.TYPE_USB_HEADSET -> "USB_HEADSET"
            AudioDeviceInfo.TYPE_HEARING_AID -> "HEARING_AID"
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE -> "BUILTIN_SPEAKER_SAFE"
            else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET) {
                "BLE_HEADSET"
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER) {
                "BLE_SPEAKER"
            } else {
                "TYPE_${dev.type}"
            }
        }
        val rates = dev.sampleRates.takeIf { it.isNotEmpty() }?.joinToString(",") ?: "any"
        val chs = dev.channelCounts.takeIf { it.isNotEmpty() }?.joinToString(",") ?: "any"
        return "$typeName (id=${dev.id}, product=${dev.productName}, rates=[$rates], ch=[$chs])"
    }

    private fun describeSensor(sensor: Sensor): String =
        "name=\"${sensor.name}\", vendor=\"${sensor.vendor}\", type=${sensor.stringType}, " +
            "maxRange=${sensor.maximumRange}, resolution=${sensor.resolution}, " +
            "reportingMode=${sensor.reportingMode}, wakeUp=${sensor.isWakeUpSensor}"
}
