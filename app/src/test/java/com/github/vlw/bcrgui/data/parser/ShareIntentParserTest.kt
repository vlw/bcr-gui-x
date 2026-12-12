package com.github.vlw.bcrgui.data.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareIntentParserTest {

    @Test
    fun parsesVCardWithPrefPriorityAndCyrillicQuotedPrintableName() {
        val vcard = """
            BEGIN:VCARD
            VERSION:2.1
            N;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:=D0=9F=D0=B5=D1=82=D1=80=D0=BE=D0=B2;=D0=98=D0=B2=D0=B0=D0=BD;;;
            FN;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:=D0=98=D0=B2=D0=B0=D0=BD =D0=9F=D0=B5=D1=82=D1=80=D0=BE=D0=B2
            TEL;WORK:+375 (17) 111-22-33
            TEL;CELL;PREF:+375 (29) 580-89-00
            TEL;CELL:+375295808900
            END:VCARD
        """.trimIndent()

        val parsed = ShareIntentParser.parseVCard(vcard)
        assertEquals("Иван Петров", parsed.displayName)
        assertEquals(listOf("+375295808900", "+375171112233"), parsed.phoneNumbers)
    }

    @Test
    fun parsesVCardWithFoldedLinesAndTelUriScheme() {
        val vcard = "BEGIN:VCARD\r\n" +
            "VERSION:4.0\r\n" +
            "FN:Тётя\r\n" +
            " Люда\r\n" +
            "item1.TEL;VALUE=uri;PREF=1:tel:+375-33-624-59-99\r\n" +
            "END:VCARD\r\n"

        val parsed = ShareIntentParser.parseVCard(vcard)
        assertEquals("ТётяЛюда", parsed.displayName)
        assertEquals(listOf("+375336245999"), parsed.phoneNumbers)
    }

    @Test
    fun parsesVCardWithNameOnlyWhenNoPhonePresent() {
        val vcard = """
            BEGIN:VCARD
            VERSION:3.0
            FN:Alex Support
            END:VCARD
        """.trimIndent()

        val parsed = ShareIntentParser.parseVCard(vcard)
        assertTrue(parsed.phoneNumbers.isEmpty())
        assertEquals("Alex Support", parsed.displayName)
    }

    @Test
    fun parsesSharedPlainTextNumbersAndIgnoresDates() {
        val fromFormatted = ShareIntentParser.parseSharedText("+375 (29) 580-89-00")
        assertEquals(listOf("+375295808900"), fromFormatted.phoneNumbers)

        val fromTelUri = ShareIntentParser.parseSharedText("tel:+7 999 123-45-67")
        assertEquals(listOf("+79991234567"), fromTelUri.phoneNumbers)

        val fromShort = ShareIntentParser.parseSharedText("466")
        assertEquals(listOf("466"), fromShort.phoneNumbers)

        val fromMessage = ShareIntentParser.parseSharedText("Звонок 2026-12-12, номер +380 63 450 0609 (lifecell)")
        assertEquals(listOf("+380634500609"), fromMessage.phoneNumbers)

        val nameOnly = ShareIntentParser.parseSharedText("Иван Петров")
        assertTrue(nameOnly.phoneNumbers.isEmpty())
        assertEquals("Иван Петров", nameOnly.displayName)
    }

    @Test
    fun matchesRecordingQueryAcrossDifferentPhoneFormatsAndPrefixes() {
        // Formatted query against unformatted BCR number
        assertTrue(
            ShareIntentParser.matchesRecordingQuery(
                query = "+375 (29) 580-89-00",
                opName = "Мама",
                opNumber = "+375295808900",
                audioDisplayName = "20261209_114509_OUT_sim2_+375295808900_Мама.oga",
            )
        )

        // Local prefix (8029...) against international (+37529...)
        assertTrue(
            ShareIntentParser.matchesRecordingQuery(
                query = "80295808900",
                opName = "Мама",
                opNumber = "+375295808900",
                audioDisplayName = "20261209_114509_OUT_sim2_+375295808900_Мама.oga",
            )
        )

        // Unformatted query against spaced True Phone number
        assertTrue(
            ShareIntentParser.matchesRecordingQuery(
                query = "+380634500609",
                opName = "+380 63 450 0609",
                opNumber = "+380 63 450 0609",
                audioDisplayName = "+380 63 450 0609 (lifecell, Украина) 2026-12-11_151057_inc.m4a",
            )
        )

        // Unrelated number must not match
        assertFalse(
            ShareIntentParser.matchesRecordingQuery(
                query = "+375291112233",
                opName = "Мама",
                opNumber = "+375295808900",
                audioDisplayName = "20261209_114509_OUT_sim2_+375295808900_Мама.oga",
            )
        )
    }
}
