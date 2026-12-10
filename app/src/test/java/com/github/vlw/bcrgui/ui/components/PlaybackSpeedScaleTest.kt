package com.github.vlw.bcrgui.ui.components

import com.github.vlw.bcrgui.ui.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackSpeedScaleTest {

    @Test
    fun stopsContainAllTenthsAndQuarterIntermediates() {
        val expected = listOf(
            0.5f, 0.6f, 0.7f, 0.75f, 0.8f, 0.9f,
            1.0f, 1.1f, 1.2f, 1.25f, 1.3f, 1.4f,
            1.5f, 1.6f, 1.7f, 1.75f, 1.8f, 1.9f,
            2.0f, 2.1f, 2.2f, 2.25f, 2.3f, 2.4f, 2.5f,
        )
        assertEquals(expected, PlaybackSpeedScale.STOPS)
        assertTrue(PlaybackSpeedScale.STOPS.zipWithNext().all { (a, b) -> a < b })
    }

    @Test
    fun snapAndStepBehaveAccurately() {
        assertEquals(0.75f, PlaybackSpeedScale.snapToNearestStop(0.74f), 0.001f)
        assertEquals(1.25f, PlaybackSpeedScale.snapToNearestStop(1.26f), 0.001f)
        assertEquals(1.3f, PlaybackSpeedScale.stepByTenth(1.25f, +1), 0.001f)
        assertEquals(1.2f, PlaybackSpeedScale.stepByTenth(1.25f, -1), 0.001f)
        assertEquals(1.1f, PlaybackSpeedScale.stepByTenth(1.0f, +1), 0.001f)
        assertEquals(2.5f, PlaybackSpeedScale.stepByTenth(2.5f, +1), 0.001f)
        assertEquals(0.5f, PlaybackSpeedScale.stepByTenth(0.5f, -1), 0.001f)
    }

    @Test
    fun formatSpeedProducesCleanLabels() {
        assertEquals("1×", Formatters.formatSpeed(1.0f))
        assertEquals("0.5×", Formatters.formatSpeed(0.5f))
        assertEquals("1.1×", Formatters.formatSpeed(1.1f))
        assertEquals("1.25×", Formatters.formatSpeed(1.25f))
        assertEquals("2.25×", Formatters.formatSpeed(2.25f))
        assertEquals("2.5×", Formatters.formatSpeed(2.5f))
    }
}
