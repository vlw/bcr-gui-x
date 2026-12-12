package com.github.vlw.bcrgui.data.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AppDiagnosticsLogTest {

    @Before
    fun setUp() {
        AppDiagnosticsLog.clearForTest()
    }

    @Test
    fun recordsOrderedTimestampedEntriesAndEnforcesRingLimit() {
        AppDiagnosticsLog.recordForTest("I", "App", "started")
        AppDiagnosticsLog.recordForTest("W", "Proximity", "ghost 0.0 ignored")

        assertEquals(2, AppDiagnosticsLog.entryCount())
        val dump = AppDiagnosticsLog.dumpText()
        assertTrue(dump.contains("[I/App] started"))
        assertTrue(dump.contains("[W/Proximity] ghost 0.0 ignored"))

        // Exceed ring buffer cap (4000) and confirm oldest entries roll off
        repeat(4050) { idx ->
            AppDiagnosticsLog.recordForTest("D", "Spam", "event-$idx")
        }
        assertEquals(4000, AppDiagnosticsLog.entryCount())
        val trimmedDump = AppDiagnosticsLog.dumpText()
        assertFalse(trimmedDump.contains("[I/App] started"))
        assertTrue(trimmedDump.contains("event-4049"))
    }
}
