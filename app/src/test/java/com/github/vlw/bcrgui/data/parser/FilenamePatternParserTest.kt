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
}
