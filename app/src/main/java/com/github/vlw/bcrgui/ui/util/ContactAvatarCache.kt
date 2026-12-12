package com.github.vlw.bcrgui.ui.util

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.github.vlw.bcrgui.data.contacts.ContactsManager
import com.github.vlw.bcrgui.data.model.UNKNOWN_NAME_OR_NUMBER
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ContactAvatarCache {
    private val cache = LruCache<String, ImageBitmap>(128)

    fun getCached(uriStr: String?): ImageBitmap? =
        if (uriStr.isNullOrBlank()) null else cache.get(uriStr)

    suspend fun load(context: Context, uriStr: String): ImageBitmap? {
        cache.get(uriStr)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(uriStr))?.use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()?.also { bmp ->
                cache.put(uriStr, bmp)
            }
        }
    }

    private val rawAudioFilenameRegex = Regex(
        """\.(oga|ogg|opus|m4a|mp4|mp3|wav|amr|flac|3gp|aac)$""",
        RegexOption.IGNORE_CASE,
    )

    /**
     * Returns 1–2 uppercase initials for a signed contact name, or null when unnamed / starts with '+' / phone number / raw filename.
     */
    fun extractInitials(displayName: String): String? {
        val trimmed = displayName.trim()
        if (trimmed.isEmpty() ||
            trimmed == UNKNOWN_NAME_OR_NUMBER ||
            trimmed.startsWith("+") ||
            rawAudioFilenameRegex.containsMatchIn(trimmed) ||
            ContactsManager.isPhoneNumber(trimmed)
        ) {
            return null
        }

        val words = trimmed.split(Regex("""[\s\-_.]+"""))
            .mapNotNull { word -> word.firstOrNull { it.isLetter() }?.uppercaseChar() }

        return when {
            words.isEmpty() -> null
            words.size == 1 -> words[0].toString()
            else -> "${words[0]}${words[1]}"
        }
    }
}
