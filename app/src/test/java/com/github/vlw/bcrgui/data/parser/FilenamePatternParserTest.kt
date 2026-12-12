package com.github.vlw.bcrgui.data.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FilenamePatternParserTest {

    @Test
    fun allBuiltInTemplatesValidateAndParseTheirSample() {
        for (template in FilenamePatternParser.templates) {
            assertNull("Template ${template.name} should be valid", FilenamePatternParser.validate(template.pattern))
            val compiled = FilenamePatternParser.compile(template.pattern)
            val parsed = FilenamePatternParser.extractMetadata(template.sampleFilename, compiled)
            assertNotNull("Timestamp missing for ${template.name}", parsed.timestampUnixMs)
            assertTrue("Timestamp should be positive for ${template.name}", (parsed.timestampUnixMs ?: 0L) > 0L)
            assertTrue("Calls should not be empty for ${template.name}", parsed.calls.isNotEmpty())
        }
    }

    @Test
    fun bcrDefaultPatternExtractsAllFields() {
        val compiled = FilenamePatternParser.compile(FilenamePatternParser.defaultPattern)
        val parsed = FilenamePatternParser.extractMetadata(
            "20260412_143522.125+0300_in_sim1_+79991234567_Alex.oga",
            compiled,
        )
        assertEquals("in", parsed.direction)
        assertEquals(1, parsed.simSlot)
        assertEquals("+79991234567", parsed.calls.first().phoneNumber)
        assertEquals("Alex", parsed.calls.first().contactName)
    }

    @Test
    fun invalidPatternRejected() {
        assertNotNull(FilenamePatternParser.validate("no_vars_here"))
        assertNotNull(FilenamePatternParser.validate("{unknown_var}"))
    }

    @Test
    fun autoDetectParsesTruePhoneRecordingEvenWithDefaultBcrPattern() {
        val defaultCompiled = FilenamePatternParser.compile(FilenamePatternParser.defaultPattern)
        val parsed = FilenamePatternParser.extractMetadataWithFallback(
            "466 @ 2026-12-11_165815_out.m4a",
            defaultCompiled,
        )
        assertEquals("out", parsed.direction)
        assertEquals("466", parsed.calls.first().phoneNumber)
        assertNotNull(parsed.timestampUnixMs)
        assertTrue((parsed.timestampUnixMs ?: 0L) > 0L)
    }

    @Test
    fun autoDetectParsesTruePhoneContactNameBeforeAtSign() {
        val defaultCompiled = FilenamePatternParser.compile(FilenamePatternParser.defaultPattern)
        val parsed = FilenamePatternParser.extractMetadataWithFallback(
            "Оператор @ 2026-12-11_165815_out.m4a",
            defaultCompiled,
        )
        assertEquals("out", parsed.direction)
        assertEquals("Оператор", parsed.calls.first().contactName)
        assertNotNull(parsed.timestampUnixMs)
    }

    @Test
    fun autoDetectParsesMiuiAndSamsungRecordings() {
        val defaultCompiled = FilenamePatternParser.compile(FilenamePatternParser.defaultPattern)

        val miui = FilenamePatternParser.extractMetadataWithFallback(
            "Alex(+79991234567)_20261211165815.mp3",
            defaultCompiled,
        )
        assertEquals("Alex", miui.calls.first().contactName)
        assertEquals("+79991234567", miui.calls.first().phoneNumber)
        assertNotNull(miui.timestampUnixMs)

        val samsung = FilenamePatternParser.extractMetadataWithFallback(
            "Запись вызова +79991234567_261211_165815.m4a",
            defaultCompiled,
        )
        assertEquals("+79991234567", samsung.calls.first().contactName)
        assertNotNull(samsung.timestampUnixMs)
    }

    @Test
    fun directionHeuristicDetectsBoundedTokensWithoutFalsePositives() {
        val defaultCompiled = FilenamePatternParser.compile(FilenamePatternParser.defaultPattern)

        val unknownOut = FilenamePatternParser.extractMetadataWithFallback(
            "custom_call_recording_out_sim2.m4a",
            defaultCompiled,
        )
        assertEquals("out", unknownOut.direction)
        assertEquals(2, unknownOut.simSlot)

        val unknownIn = FilenamePatternParser.extractMetadataWithFallback(
            "memo_2026_in.wav",
            defaultCompiled,
        )
        assertEquals("in", unknownIn.direction)

        val unknownInc = FilenamePatternParser.extractMetadataWithFallback(
            "memo_2026_inc.m4a",
            defaultCompiled,
        )
        assertEquals("in", unknownInc.direction)

        // Words containing "in", "inc", or "out" as substrings must NOT falsely match
        val noFalsePositive = FilenamePatternParser.extractMetadataWithFallback(
            "info_about_login_scout_include.m4a",
            defaultCompiled,
        )
        assertNull(noFalsePositive.direction)
    }

    @Test
    fun autoDetectParsesTruePhoneIncomingWithCarrierAndIncSuffix() {
        val defaultCompiled = FilenamePatternParser.compile(FilenamePatternParser.defaultPattern)
        val parsed = FilenamePatternParser.extractMetadataWithFallback(
            "+380 63 450 0609 (lifecell, Украина) 2026-12-11_151057_inc.m4a",
            defaultCompiled,
        )
        assertEquals("in", parsed.direction)
        assertEquals("+380 63 450 0609", parsed.calls.first().phoneNumber)
        assertNotNull(parsed.timestampUnixMs)
    }
}
