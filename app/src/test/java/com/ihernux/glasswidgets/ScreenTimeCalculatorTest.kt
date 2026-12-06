package com.ihernux.glasswidgets

import com.ihernux.glasswidgets.screentime.ScreenTimeCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenTimeCalculatorTest {

    @Test
    fun formatDuration_formatsHoursAndMinutesInTurkishAndEnglish() {
        assertEquals("0 dk", ScreenTimeCalculator.formatDuration(0, isTurkish = true))
        assertEquals("45 dk", ScreenTimeCalculator.formatDuration(45, isTurkish = true))
        assertEquals("4 sa 12 dk", ScreenTimeCalculator.formatDuration(252, isTurkish = true))
        assertEquals("4h 12m", ScreenTimeCalculator.formatDuration(252, isTurkish = false))
    }

    @Test
    fun normalizeTopSegments_groupsRemainderAndSumsToOne() {
        val shares = ScreenTimeCalculator.normalizeTopSegments(
            listOf("a" to 50L, "b" to 20L, "c" to 15L, "d" to 10L, "e" to 3L, "f" to 2L),
            maxSegments = 4
        )
        assertEquals(5, shares.size)
        assertEquals(1.0f, shares.sum(), 0.001f)
        assertEquals(0.50f, shares[0], 0.001f)
        assertEquals(0.05f, shares[4], 0.001f)
    }
}
