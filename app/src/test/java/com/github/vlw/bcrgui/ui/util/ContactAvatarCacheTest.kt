package com.github.vlw.bcrgui.ui.util

import com.github.vlw.bcrgui.data.model.UNKNOWN_NAME_OR_NUMBER
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContactAvatarCacheTest {

    @Test
    fun extractsInitialsForSignedNamesAndNullForPhoneNumbers() {
        assertEquals("ТЛ", ContactAvatarCache.extractInitials("Т Люда"))
        assertEquals("П", ContactAvatarCache.extractInitials("Папа"))
        assertEquals("AS", ContactAvatarCache.extractInitials("Alex Smith"))
        assertNull(ContactAvatarCache.extractInitials("+375336245999"))
        assertNull(ContactAvatarCache.extractInitials("+7 999 123-45-67"))
        assertNull(ContactAvatarCache.extractInitials("80291234567"))
        assertNull(ContactAvatarCache.extractInitials("466 @ 2026-12-11_165815_out.m4a"))
        assertNull(ContactAvatarCache.extractInitials("20261211_165815_out.oga"))
        assertNull(ContactAvatarCache.extractInitials(UNKNOWN_NAME_OR_NUMBER))
        assertNull(ContactAvatarCache.extractInitials(""))
    }
}
