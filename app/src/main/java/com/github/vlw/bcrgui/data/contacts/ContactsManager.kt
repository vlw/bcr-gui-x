package com.github.vlw.bcrgui.data.contacts

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.github.vlw.bcrgui.data.diagnostics.AppDiagnosticsLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class ContactInfo(
    val displayName: String,
    val e164Number: String,
    val rawNumber: String,
    val photoThumbnailUri: String? = null,
)

data class ContactPhotoLookup(
    val byNormalizedNumber: Map<String, String> = emptyMap(),
    val byDisplayNameLower: Map<String, String> = emptyMap(),
) {
    fun resolve(opName: String, opNumber: String): String? {
        if (opNumber.isNotBlank()) {
            val cleaned = opNumber.replace(Regex("[^0-9+]"), "")
            byNormalizedNumber[cleaned]?.let { return it }
            val digitsOnly = cleaned.trimStart('+')
            if (digitsOnly.length >= 7) {
                byNormalizedNumber[digitsOnly.takeLast(9)]?.let { return it }
            }
        }
        if (opName.isNotBlank()) {
            byDisplayNameLower[opName.trim().lowercase()]?.let { return it }
        }
        return null
    }
}

class ContactsManager(private val context: Context) {

    fun hasReadContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

    fun getDeviceCountryIso(): String {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val sim = tm?.simCountryIso?.takeIf { it.isNotBlank() }
        if (sim != null) return sim.uppercase(Locale.US)
        val network = tm?.networkCountryIso?.takeIf { it.isNotBlank() }
        if (network != null) return network.uppercase(Locale.US)
        return context.resources.configuration.locales[0].country.uppercase(Locale.US).ifBlank { "US" }
    }

    fun formatToE164(phoneNumber: String): String {
        if (phoneNumber.isBlank()) return ""
        val countryIso = getDeviceCountryIso()
        val formatted = PhoneNumberUtils.formatNumberToE164(phoneNumber, countryIso)
        return if (!formatted.isNullOrBlank()) {
            formatted
        } else {
            phoneNumber.replace(Regex("[^0-9+]"), "")
        }
    }

    suspend fun getContactsByE164(): Map<String, ContactInfo> = withContext(Dispatchers.IO) {
        if (!hasReadContactsPermission()) {
            AppDiagnosticsLog.i("Contacts", "READ_CONTACTS not granted; skipping contact index")
            return@withContext emptyMap()
        }

        val countryIso = getDeviceCountryIso()
        val result = HashMap<String, ContactInfo>(256)
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI,
            ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
        )

        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                "${ContactsContract.CommonDataKinds.Phone.HAS_PHONE_NUMBER} = 1",
                null,
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val displayName = cursor.getString(0)?.takeIf { it.isNotBlank() } ?: continue
                    val rawNumber = cursor.getString(1)?.takeIf { it.isNotBlank() } ?: continue
                    val photoThumb = cursor.getString(2)?.takeIf { it.isNotBlank() }
                    val photoFull = cursor.getString(3)?.takeIf { it.isNotBlank() }
                    val photoUri = photoThumb ?: photoFull
                    val e164 = PhoneNumberUtils.formatNumberToE164(rawNumber, countryIso)
                        ?.takeIf { it.isNotBlank() }
                        ?: rawNumber.replace(Regex("[^0-9+]"), "")
                    if (e164.isNotBlank()) {
                        val existing = result[e164]
                        // Never overwrite an existing contact photo with null from a duplicate entry (e.g. SIM/messenger copy)
                        val mergedPhoto = photoUri ?: existing?.photoThumbnailUri
                        val mergedName = if (existing != null && existing.photoThumbnailUri != null && photoUri == null) {
                            existing.displayName
                        } else {
                            displayName
                        }
                        result[e164] = ContactInfo(
                            displayName = mergedName,
                            e164Number = e164,
                            rawNumber = rawNumber,
                            photoThumbnailUri = mergedPhoto,
                        )
                    }
                }
            }
        }.onFailure { e ->
            AppDiagnosticsLog.w("Contacts", "Failed querying ContactsContract", e)
        }
        val withPhotos = result.values.count { !it.photoThumbnailUri.isNullOrBlank() }
        AppDiagnosticsLog.i("Contacts", "Indexed ${result.size} unique contacts ($withPhotos with photos), countryIso=$countryIso")
        result
    }

    suspend fun getContactPhotoLookup(): ContactPhotoLookup = withContext(Dispatchers.IO) {
        if (!hasReadContactsPermission()) return@withContext ContactPhotoLookup()
        val contacts = getContactsByE164()
        val byNumber = HashMap<String, String>(contacts.size * 2)
        val byName = HashMap<String, String>(contacts.size)
        for (info in contacts.values) {
            val photo = info.photoThumbnailUri ?: continue
            byNumber.putIfAbsent(info.e164Number, photo)
            val cleanedRaw = info.rawNumber.replace(Regex("[^0-9+]"), "")
            if (cleanedRaw.isNotBlank()) {
                byNumber.putIfAbsent(cleanedRaw, photo)
                val digits = cleanedRaw.trimStart('+')
                if (digits.length >= 7) {
                    byNumber.putIfAbsent(digits.takeLast(9), photo)
                }
            }
            byName.putIfAbsent(info.displayName.trim().lowercase(), photo)
        }
        ContactPhotoLookup(byNormalizedNumber = byNumber, byDisplayNameLower = byName)
    }

    suspend fun lookupDisplayName(phoneNumber: String): String? {
        if (!hasReadContactsPermission()) return null
        val key = formatToE164(phoneNumber)
        if (key.isBlank()) return null
        return getContactsByE164()[key]?.displayName
    }

    fun getContactDisplayNameFromUri(contactUri: Uri): String? {
        if (!hasReadContactsPermission()) return null
        return runCatching {
            context.contentResolver.query(
                contactUri,
                arrayOf(ContactsContract.Contacts.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    fun buildCreateOrEditContactIntent(phoneNumber: String, displayName: String?): Intent {
        return Intent(Intent.ACTION_INSERT_OR_EDIT).apply {
            type = ContactsContract.Contacts.CONTENT_ITEM_TYPE
            putExtra(ContactsContract.Intents.Insert.PHONE, phoneNumber)
            if (!displayName.isNullOrBlank() && !isPhoneNumber(displayName)) {
                putExtra(ContactsContract.Intents.Insert.NAME, displayName)
            }
            putExtra("finishActivityOnSaveCompleted", true)
        }
    }

    companion object {
        private val phoneCharsRegex = Regex("""^[+\d\s\-().#*,;]+$""")

        fun isPhoneNumber(value: String?): Boolean {
            if (value.isNullOrBlank()) return false
            val trimmed = value.trim()
            val digits = trimmed.count { it.isDigit() }
            return digits >= 3 && phoneCharsRegex.matches(trimmed)
        }
    }
}
