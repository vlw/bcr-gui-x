package com.github.vlw.bcrgui.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val UNKNOWN_NAME_OR_NUMBER = "<unknown>"
const val DB_FILENAME = ".bcr-gui-database.json"
const val DB_SCHEMA_VERSION = 2

enum class CallDirection(val rawValue: String) {
    INCOMING("in"),
    OUTGOING("out"),
    CONFERENCE("conference"),
    UNKNOWN("");

    companion object {
        fun fromRaw(value: String?): CallDirection = when (value?.lowercase()) {
            "in", "inc", "incoming" -> INCOMING
            "out", "outgoing" -> OUTGOING
            "conference", "conf" -> CONFERENCE
            else -> UNKNOWN
        }
    }
}

enum class SortMode(val legacyCode: Int) {
    DATE_ASC(10),
    DATE_DESC(11),
    DURATION_ASC(20),
    DURATION_DESC(21);

    companion object {
        fun fromLegacyCode(code: Int): SortMode =
            entries.firstOrNull { it.legacyCode == code } ?: DATE_DESC
    }
}

enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class AudioOutputMode(val key: String) {
    AUTO("auto"),
    SPEAKER("speaker"),
    EARPIECE("earpiece");

    companion object {
        fun fromKey(key: String?): AudioOutputMode =
            entries.firstOrNull { it.key == key } ?: AUTO
    }
}

@Immutable
@Serializable
data class Recording(
    val audioUri: String = "",
    val audioDisplayName: String = "",
    val metadataUri: String? = null,
    val opName: String = "",
    val opNumber: String = "",
    val direction: String = "",
    val date: Long = 0L,
    val duration: Int = 0,
    val simSlot: Int = 0,
    val filesize: Long = 0L,
    val mimeType: String = "",
    val sampleRate: Int = 0,
    val channelCount: Int = 0,
    val bitrate: Int = 0,
    val audioFile: String? = null, // v1 legacy field migration support
) {
    val hasAudioTechDetails: Boolean
        get() = sampleRate > 0 && channelCount > 0 && bitrate > 0
    val callDirection: CallDirection
        get() = CallDirection.fromRaw(direction)

    val hasMetadata: Boolean
        get() = !metadataUri.isNullOrBlank()

    val effectiveDisplayName: String
        get() = opName.ifBlank { opNumber.ifBlank { audioDisplayName } }

    val shortFormatLabel: String
        get() = when {
            mimeType.contains("ogg", ignoreCase = true) || audioDisplayName.endsWith(".oga", true) || audioDisplayName.endsWith(".ogg", true) -> "OPUS"
            mimeType.contains("mp4", ignoreCase = true) || mimeType.contains("m4a", ignoreCase = true) || audioDisplayName.endsWith(".m4a", true) -> "M4A"
            mimeType.contains("flac", ignoreCase = true) || audioDisplayName.endsWith(".flac", true) -> "FLAC"
            mimeType.contains("wav", ignoreCase = true) || audioDisplayName.endsWith(".wav", true) -> "WAV"
            mimeType.contains("amr", ignoreCase = true) || audioDisplayName.endsWith(".amr", true) -> "AMR"
            mimeType.contains("mpeg", ignoreCase = true) || audioDisplayName.endsWith(".mp3", true) -> "MP3"
            else -> audioDisplayName.substringAfterLast('.', "").uppercase().ifBlank { "AUDIO" }
        }
}

@Serializable
data class DbContent(
    val schemaVersion: Int = DB_SCHEMA_VERSION,
    val data: List<Recording> = emptyList(),
    val lastUpdate: Long = 0L,
)

@Serializable
data class BcrRecordingMetadata(
    @SerialName("timestamp_unix_ms") val timestampUnixMs: Long? = null,
    val timestamp: String? = null,
    val direction: String? = null,
    @SerialName("sim_slot") val simSlot: Int? = null,
    @SerialName("call_log_name") val callLogName: String? = null,
    val calls: List<BcrCallParty> = emptyList(),
    val output: BcrOutputMetadata? = null,
)

@Serializable
data class BcrCallParty(
    @SerialName("phone_number") val phoneNumber: String? = null,
    @SerialName("phone_number_formatted") val phoneNumberFormatted: String? = null,
    @SerialName("contact_name") val contactName: String? = null,
    @SerialName("caller_name") val callerName: String? = null,
)

@Serializable
data class BcrOutputMetadata(
    val format: BcrOutputFormat? = null,
    val recording: BcrOutputRecording? = null,
)

@Serializable
data class BcrOutputFormat(
    val type: String? = null,
    @SerialName("mime_type_container") val mimeTypeContainer: String? = null,
    @SerialName("mime_type_audio") val mimeTypeAudio: String? = null,
    @SerialName("parameter_type") val parameterType: String? = null,
    val parameter: Long? = null,
)

@Serializable
data class BcrOutputRecording(
    @SerialName("sample_rate") val sampleRate: Int? = null,
    @SerialName("channel_count") val channelCount: Int? = null,
    @SerialName("duration_secs_total") val durationSecsTotal: Double? = null,
    @SerialName("duration_secs_encoded") val durationSecsEncoded: Double? = null,
)
