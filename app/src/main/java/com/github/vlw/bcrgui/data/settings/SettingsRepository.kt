package com.github.vlw.bcrgui.data.settings

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.github.vlw.bcrgui.data.model.AudioOutputMode
import com.github.vlw.bcrgui.data.model.SortMode
import com.github.vlw.bcrgui.data.model.ThemeMode
import com.github.vlw.bcrgui.data.parser.FilenamePatternParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "bcr_gui_settings")

@Immutable
data class AppSettings(
    val recordingsDirectoryUri: String = "",
    val dbFileUri: String = "",
    val filenamePattern: String = FilenamePatternParser.defaultPattern,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val amoledBlack: Boolean = false,
    val sortMode: SortMode = SortMode.DATE_DESC,
    val seekTimeSeconds: Int = 10,
    val playbackSpeed: Float = 1.0f,
    val audioOutputMode: AudioOutputMode = AudioOutputMode.AUTO,
    val keepAwakeWhenPlaying: Boolean = true,
    val autoCheckUpdates: Boolean = true,
    val autoDownloadUpdates: Boolean = true,
    val lastUpdateCheckMs: Long = 0L,
    val dismissedUpdateTag: String = "",
)

@Serializable
data class ExportedSettings(
    val recordingsDirectoryUri: String = "",
    val filenamePattern: String = FilenamePatternParser.defaultPattern,
    val appearance: String = ThemeMode.SYSTEM.key,
    val dynamicColor: Boolean = true,
    val amoledBlack: Boolean = false,
    val recordingsSortMode: Int = SortMode.DATE_DESC.legacyCode,
    val seekTime: Int = 10,
    val playbackSpeed: Float = 1.0f,
    val audioOutputMode: String? = null,
    val enableEarpiece: Boolean = true,
    val keepAwakeWhenPlaying: Boolean = true,
    val autoCheckUpdates: Boolean = true,
    val autoDownloadUpdates: Boolean = true,
)

class SettingsRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private object Keys {
        val RECORDINGS_DIR_URI = stringPreferencesKey("recordings_directory_uri")
        val DB_FILE_URI = stringPreferencesKey("db_file_uri")
        val FILENAME_PATTERN = stringPreferencesKey("filename_pattern")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val AMOLED_BLACK = booleanPreferencesKey("amoled_black")
        val SORT_MODE = intPreferencesKey("sort_mode")
        val SEEK_TIME = intPreferencesKey("seek_time")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val AUDIO_OUTPUT_MODE = stringPreferencesKey("audio_output_mode")
        val ENABLE_EARPIECE = booleanPreferencesKey("enable_earpiece")
        val KEEP_AWAKE = booleanPreferencesKey("keep_awake")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val AUTO_DOWNLOAD_UPDATES = booleanPreferencesKey("auto_download_updates")
        val LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")
        val DISMISSED_UPDATE_TAG = stringPreferencesKey("dismissed_update_tag")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val resolvedOutputMode = prefs[Keys.AUDIO_OUTPUT_MODE]?.let { AudioOutputMode.fromKey(it) }
            ?: if (prefs[Keys.ENABLE_EARPIECE] == false) AudioOutputMode.SPEAKER else AudioOutputMode.AUTO
        AppSettings(
            recordingsDirectoryUri = prefs[Keys.RECORDINGS_DIR_URI] ?: "",
            dbFileUri = prefs[Keys.DB_FILE_URI] ?: "",
            filenamePattern = prefs[Keys.FILENAME_PATTERN]?.takeIf { it.isNotBlank() }
                ?: FilenamePatternParser.defaultPattern,
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
            amoledBlack = prefs[Keys.AMOLED_BLACK] ?: false,
            sortMode = SortMode.fromLegacyCode(prefs[Keys.SORT_MODE] ?: SortMode.DATE_DESC.legacyCode),
            seekTimeSeconds = prefs[Keys.SEEK_TIME] ?: 10,
            playbackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
            audioOutputMode = resolvedOutputMode,
            keepAwakeWhenPlaying = prefs[Keys.KEEP_AWAKE] ?: true,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            autoDownloadUpdates = prefs[Keys.AUTO_DOWNLOAD_UPDATES] ?: true,
            lastUpdateCheckMs = prefs[Keys.LAST_UPDATE_CHECK_MS] ?: 0L,
            dismissedUpdateTag = prefs[Keys.DISMISSED_UPDATE_TAG] ?: "",
        )
    }

    suspend fun current(): AppSettings = settingsFlow.first()

    suspend fun setRecordingsDirectoryUri(uri: String) {
        context.settingsDataStore.edit {
            it[Keys.RECORDINGS_DIR_URI] = uri
            it[Keys.DB_FILE_URI] = ""
        }
    }

    suspend fun setDbFileUri(uri: String) {
        context.settingsDataStore.edit {
            it[Keys.DB_FILE_URI] = uri
        }
    }

    suspend fun setFilenamePattern(pattern: String) {
        context.settingsDataStore.edit {
            it[Keys.FILENAME_PATTERN] = pattern
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit {
            it[Keys.THEME_MODE] = mode.key
        }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.settingsDataStore.edit {
            it[Keys.DYNAMIC_COLOR] = enabled
        }
    }

    suspend fun setAmoledBlack(enabled: Boolean) {
        context.settingsDataStore.edit {
            it[Keys.AMOLED_BLACK] = enabled
        }
    }

    suspend fun setSortMode(mode: SortMode) {
        context.settingsDataStore.edit {
            it[Keys.SORT_MODE] = mode.legacyCode
        }
    }

    suspend fun setSeekTimeSeconds(seconds: Int) {
        context.settingsDataStore.edit {
            it[Keys.SEEK_TIME] = seconds
        }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.settingsDataStore.edit {
            it[Keys.PLAYBACK_SPEED] = speed
        }
    }

    suspend fun setAudioOutputMode(mode: AudioOutputMode) {
        context.settingsDataStore.edit {
            it[Keys.AUDIO_OUTPUT_MODE] = mode.key
            it[Keys.ENABLE_EARPIECE] = (mode != AudioOutputMode.SPEAKER)
        }
    }

    suspend fun setKeepAwakeWhenPlaying(enabled: Boolean) {
        context.settingsDataStore.edit {
            it[Keys.KEEP_AWAKE] = enabled
        }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.settingsDataStore.edit {
            it[Keys.AUTO_CHECK_UPDATES] = enabled
        }
    }

    suspend fun setAutoDownloadUpdates(enabled: Boolean) {
        context.settingsDataStore.edit {
            it[Keys.AUTO_DOWNLOAD_UPDATES] = enabled
        }
    }

    suspend fun setLastUpdateCheckMs(timestampMs: Long) {
        context.settingsDataStore.edit {
            it[Keys.LAST_UPDATE_CHECK_MS] = timestampMs
        }
    }

    suspend fun setDismissedUpdateTag(tag: String) {
        context.settingsDataStore.edit {
            it[Keys.DISMISSED_UPDATE_TAG] = tag
        }
    }

    suspend fun exportToJson(): String {
        val current = current()
        val exported = ExportedSettings(
            recordingsDirectoryUri = current.recordingsDirectoryUri,
            filenamePattern = current.filenamePattern,
            appearance = current.themeMode.key,
            dynamicColor = current.dynamicColor,
            amoledBlack = current.amoledBlack,
            recordingsSortMode = current.sortMode.legacyCode,
            seekTime = current.seekTimeSeconds,
            playbackSpeed = current.playbackSpeed,
            audioOutputMode = current.audioOutputMode.key,
            enableEarpiece = current.audioOutputMode != AudioOutputMode.SPEAKER,
            keepAwakeWhenPlaying = current.keepAwakeWhenPlaying,
            autoCheckUpdates = current.autoCheckUpdates,
            autoDownloadUpdates = current.autoDownloadUpdates,
        )
        return json.encodeToString(exported)
    }

    suspend fun importFromJson(rawJson: String): Result<Unit> = runCatching {
        val imported = json.decodeFromString<ExportedSettings>(rawJson)
        val importedMode = imported.audioOutputMode?.let { AudioOutputMode.fromKey(it) }
            ?: if (imported.enableEarpiece) AudioOutputMode.AUTO else AudioOutputMode.SPEAKER
        context.settingsDataStore.edit { prefs ->
            if (imported.filenamePattern.isNotBlank()) {
                prefs[Keys.FILENAME_PATTERN] = imported.filenamePattern
            }
            prefs[Keys.THEME_MODE] = ThemeMode.fromKey(imported.appearance).key
            prefs[Keys.DYNAMIC_COLOR] = imported.dynamicColor
            prefs[Keys.AMOLED_BLACK] = imported.amoledBlack
            prefs[Keys.SORT_MODE] = SortMode.fromLegacyCode(imported.recordingsSortMode).legacyCode
            prefs[Keys.SEEK_TIME] = imported.seekTime.coerceIn(5, 120)
            prefs[Keys.PLAYBACK_SPEED] = imported.playbackSpeed.coerceIn(0.5f, 2.5f)
            prefs[Keys.AUDIO_OUTPUT_MODE] = importedMode.key
            prefs[Keys.ENABLE_EARPIECE] = (importedMode != AudioOutputMode.SPEAKER)
            prefs[Keys.KEEP_AWAKE] = imported.keepAwakeWhenPlaying
            prefs[Keys.AUTO_CHECK_UPDATES] = imported.autoCheckUpdates
            prefs[Keys.AUTO_DOWNLOAD_UPDATES] = imported.autoDownloadUpdates
        }
    }
}
