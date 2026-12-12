package com.github.vlw.bcrgui.data.parser

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

data class ShareSearchTarget(
    val phoneNumbers: List<String> = emptyList(),
    val displayName: String? = null,
) {
    val isEmpty: Boolean
        get() = phoneNumbers.isEmpty() && displayName.isNullOrBlank()
}

object ShareIntentParser {

    // Matches phone numbers like "+375 (29) 580-89-00", "8 999 123 45 67", "+380 63 450 0609"
    private val phoneInTextRegex = Regex("""(?<!\d)(\+?\d[\d\s\-().]{4,}\d)(?!\d)""")
    private val pureShortNumberRegex = Regex("""^\+?\d{3,16}$""")
    private val maxVcardBytes = 256 * 1024

    fun extractFromIntent(context: Context, intent: Intent): ShareSearchTarget? {
        if (intent.action != Intent.ACTION_SEND) return null

        val mimeType = intent.type.orEmpty().lowercase()
        val streamUri = getStreamUri(intent)

        // 1. Try vCard or ContactsContract URI stream first
        if (streamUri != null) {
            if (isContactsUri(streamUri, mimeType)) {
                queryContactUri(context, streamUri)?.takeUnless { it.isEmpty }?.let { return it }
            }
            if (isVCardMime(mimeType) || streamUri.toString().contains("vcard", ignoreCase = true) ||
                streamUri.toString().endsWith(".vcf", ignoreCase = true)
            ) {
                readStreamText(context, streamUri)?.let { raw ->
                    val parsed = parseVCard(raw)
                    if (!parsed.isEmpty) return parsed
                }
            }
        }

        // 2. Try plain text / subject (and also handle vCard pasted as plain text)
        val extraText = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
        val subject = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString()

        if (!extraText.isNullOrBlank()) {
            if (extraText.contains("BEGIN:VCARD", ignoreCase = true)) {
                val parsed = parseVCard(extraText)
                if (!parsed.isEmpty) return parsed
            }
            val parsed = parseSharedText(extraText, subject)
            if (!parsed.isEmpty) return parsed
        }

        // 3. Fallback: try reading streamUri as vCard or text even if MIME was generic
        if (streamUri != null) {
            readStreamText(context, streamUri)?.let { raw ->
                val parsed = if (raw.contains("BEGIN:VCARD", ignoreCase = true)) {
                    parseVCard(raw)
                } else {
                    parseSharedText(raw, subject)
                }
                if (!parsed.isEmpty) return parsed
            }
        }

        if (!subject.isNullOrBlank()) {
            val parsed = parseSharedText(subject)
            if (!parsed.isEmpty) return parsed
        }

        return null
    }

    fun parseVCard(rawVCard: String): ShareSearchTarget {
        if (rawVCard.isBlank()) return ShareSearchTarget()
        // Unfold RFC 2426 / 6350 continuation lines (CRLF/LF followed by single space or tab)
        val unfolded = rawVCard
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(Regex("""\n[ \t]"""), "")

        val preferredPhones = ArrayList<String>()
        val regularPhones = ArrayList<String>()
        var fnName: String? = null
        var nName: String? = null

        val lines = unfolded.split('\n')
        var idx = 0
        while (idx < lines.size) {
            var line = lines[idx]
            idx++
            // Handle soft line breaks in QUOTED-PRINTABLE values ending with '='
            while (line.endsWith("=") && line.contains("QUOTED-PRINTABLE", ignoreCase = true) && idx < lines.size) {
                line = line.dropLast(1) + lines[idx]
                idx++
            }
            val colonIdx = line.indexOf(':')
            if (colonIdx <= 0) continue

            val headerPart = line.substring(0, colonIdx)
            val rawValue = line.substring(colonIdx + 1).trim()
            if (rawValue.isEmpty()) continue

            val propTokens = headerPart.split(';')
            val propName = propTokens.first().substringAfterLast('.').uppercase()
            val paramsUpper = propTokens.drop(1).map { it.uppercase() }
            val isQuotedPrintable = paramsUpper.any { it == "QUOTED-PRINTABLE" || it == "ENCODING=QUOTED-PRINTABLE" }

            when (propName) {
                "TEL" -> {
                    val decoded = if (isQuotedPrintable) decodeQuotedPrintableUtf8(rawValue) else rawValue
                    val cleaned = normalizePhoneForSearch(decoded.removePrefix("tel:").removePrefix("TEL:"))
                    if (cleaned.count { it.isDigit() } >= 3) {
                        val isPref = paramsUpper.any { it == "PREF" || it.startsWith("PREF=") || it.contains("PREF") }
                        if (isPref) preferredPhones.add(cleaned) else regularPhones.add(cleaned)
                    }
                }
                "FN" -> {
                    if (fnName == null) {
                        val decoded = if (isQuotedPrintable) decodeQuotedPrintableUtf8(rawValue) else unescapeVCardText(rawValue)
                        fnName = decoded.trim().takeIf { it.isNotEmpty() }
                    }
                }
                "N" -> {
                    if (nName == null) {
                        val decoded = if (isQuotedPrintable) decodeQuotedPrintableUtf8(rawValue) else unescapeVCardText(rawValue)
                        val parts = decoded.split(';').map { it.trim() }.filter { it.isNotEmpty() }
                        // N format is Family;Given;Additional;Prefix;Suffix
                        val display = when (parts.size) {
                            0 -> null
                            1 -> parts[0]
                            else -> "${parts[1]} ${parts[0]}".trim()
                        }
                        nName = display?.takeIf { it.isNotEmpty() }
                    }
                }
            }
        }

        val deduplicated = LinkedHashMap<String, String>()
        for (phone in preferredPhones + regularPhones) {
            val key = phone.filter { it.isDigit() }
            if (key.isNotEmpty()) {
                deduplicated.putIfAbsent(key, phone)
            }
        }

        return ShareSearchTarget(
            phoneNumbers = deduplicated.values.toList(),
            displayName = fnName ?: nName,
        )
    }

    fun parseSharedText(rawText: String, subject: String? = null): ShareSearchTarget {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return ShareSearchTarget()

        // Direct "tel:+..." link
        val strippedTel = trimmed.removePrefix("tel:").removePrefix("TEL:").trim()
        val compact = normalizePhoneForSearch(strippedTel)
        val hasLetters = strippedTel.any { it.isLetter() }
        if (!hasLetters && pureShortNumberRegex.matches(compact)) {
            return ShareSearchTarget(
                phoneNumbers = listOf(compact),
                displayName = subject?.trim()?.takeIf { it.isNotEmpty() },
            )
        }

        // Scan text for embedded phone numbers
        val foundNumbers = LinkedHashMap<String, String>()
        for (match in phoneInTextRegex.findAll(trimmed)) {
            val candidate = normalizePhoneForSearch(match.groupValues[1])
            val digits = candidate.filter { it.isDigit() }
            // Avoid matching dates like 2026-12-12 (8 digits with YYYY-MM-DD shape)
            if (digits.length >= 6 && !looksLikeDate(match.groupValues[1])) {
                foundNumbers.putIfAbsent(digits, candidate)
            }
        }

        val fallbackName = subject?.trim()?.takeIf { it.isNotEmpty() }
            ?: trimmed.lineSequence()
                .map { it.trim() }
                .firstOrNull { it.isNotEmpty() && !it.startsWith("http", ignoreCase = true) }
                ?.take(80)

        return ShareSearchTarget(
            phoneNumbers = foundNumbers.values.toList(),
            displayName = fallbackName,
        )
    }

    fun normalizePhoneForSearch(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val hasLeadingPlus = trimmed.startsWith("+")
        val digits = buildString(trimmed.length) {
            for (ch in trimmed) {
                if (ch.isDigit()) append(ch)
            }
        }
        if (digits.isEmpty()) return ""
        return if (hasLeadingPlus) "+$digits" else digits
    }

    /**
     * Flexible matcher used by the main search bar: supports standard substring matching plus
     * format-independent phone number matching (e.g. "+375 (29) 580-89-00" or "80295808900"
     * matching "+375295808900" or "+375 29 580 89 00").
     */
    fun matchesRecordingQuery(
        query: String,
        opName: String,
        opNumber: String,
        audioDisplayName: String,
    ): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        if (opName.contains(q, ignoreCase = true) ||
            opNumber.contains(q, ignoreCase = true) ||
            audioDisplayName.contains(q, ignoreCase = true)
        ) {
            return true
        }

        if (q.any { it.isLetter() }) return false
        val queryDigits = q.filter { it.isDigit() }
        if (queryDigits.length < 3) return false

        val numberDigits = opNumber.filter { it.isDigit() }
        if (matchesDigits(queryDigits, numberDigits)) return true

        val fileDigits = audioDisplayName.filter { it.isDigit() }
        return matchesDigits(queryDigits, fileDigits)
    }

    private fun matchesDigits(queryDigits: String, candidateDigits: String): Boolean {
        if (candidateDigits.isEmpty()) return false
        if (candidateDigits.contains(queryDigits)) return true
        // Handle local vs international prefix differences (e.g., 8029... vs +37529..., 063... vs +38063...)
        if (queryDigits.length >= 9) {
            val tail9 = queryDigits.takeLast(9)
            if (candidateDigits.contains(tail9)) return true
        }
        return false
    }

    private fun looksLikeDate(raw: String): Boolean =
        Regex("""^\d{4}[-./]\d{2}[-./]\d{2}$""").matches(raw.trim()) ||
            Regex("""^\d{2}[-./]\d{2}[-./]\d{4}$""").matches(raw.trim())

    private fun decodeQuotedPrintableUtf8(input: String): String {
        val out = ByteArrayOutputStream(input.length)
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            if (ch == '=' && i + 2 < input.length) {
                val hex = input.substring(i + 1, i + 3)
                val byteVal = hex.toIntOrNull(16)
                if (byteVal != null) {
                    out.write(byteVal)
                    i += 3
                    continue
                }
            }
            out.write(ch.code)
            i++
        }
        return String(out.toByteArray(), StandardCharsets.UTF_8)
    }

    private fun unescapeVCardText(raw: String): String =
        raw.replace("\\,", ",")
            .replace("\\;", ";")
            .replace("\\n", " ")
            .replace("\\N", " ")
            .replace("\\\\", "\\")

    private fun getStreamUri(intent: Intent): Uri? {
        val stream = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        if (stream != null) return stream
        return intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri ?: intent.data
    }

    private fun isVCardMime(mimeType: String): Boolean =
        mimeType == "text/x-vcard" || mimeType == "text/vcard" || mimeType == "text/directory"

    private fun isContactsUri(uri: Uri, mimeType: String): Boolean =
        uri.authority == ContactsContract.AUTHORITY ||
            mimeType == ContactsContract.Contacts.CONTENT_ITEM_TYPE ||
            mimeType == ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE

    private fun readStreamText(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val buf = ByteArrayOutputStream()
            val chunk = ByteArray(4096)
            var total = 0
            while (total < maxVcardBytes) {
                val read = stream.read(chunk)
                if (read <= 0) break
                val allowed = minOf(read, maxVcardBytes - total)
                buf.write(chunk, 0, allowed)
                total += allowed
            }
            String(buf.toByteArray(), StandardCharsets.UTF_8)
        }
    }.getOrNull()

    private fun queryContactUri(context: Context, uri: Uri): ShareSearchTarget? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        return runCatching {
            val phones = LinkedHashMap<String, String>()
            var displayName: String? = null
            var contactId: String? = null

            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx)?.trim()?.takeIf { it.isNotEmpty() }

                    val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    if (numIdx >= 0) {
                        val cleaned = normalizePhoneForSearch(cursor.getString(numIdx).orEmpty())
                        if (cleaned.count { it.isDigit() } >= 3) {
                            phones.putIfAbsent(cleaned.filter { it.isDigit() }, cleaned)
                        }
                    }

                    val idIdx = cursor.getColumnIndex(ContactsContract.Contacts._ID)
                    if (idIdx >= 0) contactId = cursor.getString(idIdx)
                }
            }

            if (phones.isEmpty() && !contactId.isNullOrBlank()) {
                context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                    "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                    arrayOf(contactId),
                    null,
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val cleaned = normalizePhoneForSearch(cursor.getString(0).orEmpty())
                        if (cleaned.count { it.isDigit() } >= 3) {
                            phones.putIfAbsent(cleaned.filter { it.isDigit() }, cleaned)
                        }
                    }
                }
            }

            ShareSearchTarget(phoneNumbers = phones.values.toList(), displayName = displayName)
        }.getOrNull()
    }
}
