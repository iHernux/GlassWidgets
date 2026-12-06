package com.ihernux.glasswidgets

import com.ihernux.glasswidgets.screentime.ScreenTimeCalculator
import com.ihernux.glasswidgets.screentime.ScreenTimeLayout
import com.ihernux.glasswidgets.screentime.UsageEventRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    @Test
    fun aggregateUsageEvents_stopsAtScreenOffAndExcludesLauncher() {
        val t0 = 1_700_000_000_000L
        val m = 60_000L
        val events = listOf(
            // 30m in YouTube Music
            UsageEventRecord("com.google.android.apps.youtube.music", ScreenTimeCalculator.EVENT_ACTIVITY_RESUMED, t0 + 1 * m, "Main"),
            UsageEventRecord("com.google.android.apps.youtube.music", ScreenTimeCalculator.EVENT_ACTIVITY_PAUSED, t0 + 31 * m, "Main"),
            // 45m on One UI launcher -> should be excluded!
            UsageEventRecord("com.sec.android.app.launcher", ScreenTimeCalculator.EVENT_ACTIVITY_RESUMED, t0 + 31 * m, "Launcher"),
            UsageEventRecord("com.sec.android.app.launcher", ScreenTimeCalculator.EVENT_ACTIVITY_PAUSED, t0 + 76 * m, "Launcher"),
            // 15m in Chrome before screen turns off
            UsageEventRecord("com.android.chrome", ScreenTimeCalculator.EVENT_ACTIVITY_RESUMED, t0 + 76 * m, "Tab"),
            UsageEventRecord("android", ScreenTimeCalculator.EVENT_SCREEN_NON_INTERACTIVE, t0 + 91 * m),
        )
        val summary = ScreenTimeCalculator.aggregateUsageEvents(
            events = events,
            startOfDayMs = t0,
            nowMs = t0 + 200 * m,
            isScreenInteractive = false,
        )
        assertEquals(45L, summary.totalMinutes)
        assertEquals(2, summary.topShares.size)
        assertEquals(30f / 45f, summary.topShares[0], 0.01f)
        assertEquals(15f / 45f, summary.topShares[1], 0.01f)
    }

    @Test
    fun aggregateUsageEvents_ignoresTrailingTimeWhenScreenNotInteractive() {
        val t0 = 1_700_000_000_000L
        val m = 60_000L
        val events = listOf(
            UsageEventRecord("com.android.chrome", ScreenTimeCalculator.EVENT_ACTIVITY_RESUMED, t0 + 10 * m),
        )
        val offSummary = ScreenTimeCalculator.aggregateUsageEvents(
            events = events,
            startOfDayMs = t0,
            nowMs = t0 + 70 * m,
            isScreenInteractive = false,
        )
        assertEquals(0L, offSummary.totalMinutes)
        assertTrue(offSummary.topShares.isEmpty())

        val onSummary = ScreenTimeCalculator.aggregateUsageEvents(
            events = events,
            startOfDayMs = t0,
            nowMs = t0 + 70 * m,
            isScreenInteractive = true,
        )
        assertEquals(60L, onSummary.totalMinutes)
    }

    @Test
    fun aggregateUsageEvents_handlesActivitySwitchWithinSamePackageWithoutDroppingSession() {
        val t0 = 1_700_000_000_000L
        val m = 60_000L
        val pkg = "com.example.app"
        val events = listOf(
            UsageEventRecord(pkg, ScreenTimeCalculator.EVENT_ACTIVITY_RESUMED, t0, "A1"),
            UsageEventRecord(pkg, ScreenTimeCalculator.EVENT_ACTIVITY_RESUMED, t0 + 5 * m, "A2"),
            UsageEventRecord(pkg, ScreenTimeCalculator.EVENT_ACTIVITY_PAUSED, t0 + 5 * m + 100L, "A1"),
            UsageEventRecord(pkg, ScreenTimeCalculator.EVENT_ACTIVITY_STOPPED, t0 + 6 * m, "A1"),
            UsageEventRecord(pkg, ScreenTimeCalculator.EVENT_ACTIVITY_PAUSED, t0 + 20 * m, "A2"),
        )
        val summary = ScreenTimeCalculator.aggregateUsageEvents(events, t0, t0 + 30 * m, isScreenInteractive = false)
        assertEquals(20L, summary.totalMinutes)
    }

    @Test
    fun aggregateUsageEvents_enforcesAllowedPackagesAndIgnoresResumesWhileScreenOff() {
        val t0 = 1_700_000_000_000L
        val m = 60_000L
        val events = listOf(
            // 10m in allowed app, then non-launchable overlay closes it
            UsageEventRecord("com.google.android.apps.youtube.music", ScreenTimeCalculator.EVENT_ACTIVITY_RESUMED, t0),
            UsageEventRecord("com.samsung.android.overlay", ScreenTimeCalculator.EVENT_ACTIVITY_RESUMED, t0 + 10 * m),
            UsageEventRecord("com.samsung.android.overlay", ScreenTimeCalculator.EVENT_ACTIVITY_PAUSED, t0 + 15 * m),
            // Screen goes off, then a spurious wakeup resumes Chrome without SCREEN_INTERACTIVE -> ignored!
            UsageEventRecord("android", ScreenTimeCalculator.EVENT_SCREEN_NON_INTERACTIVE, t0 + 20 * m),
            UsageEventRecord("com.android.chrome", ScreenTimeCalculator.EVENT_ACTIVITY_RESUMED, t0 + 25 * m),
            // Screen turns on and Chrome opens cleanly for 12m
            UsageEventRecord("android", ScreenTimeCalculator.EVENT_SCREEN_INTERACTIVE, t0 + 50 * m),
            UsageEventRecord("com.android.chrome", ScreenTimeCalculator.EVENT_ACTIVITY_RESUMED, t0 + 51 * m),
            UsageEventRecord("com.android.chrome", ScreenTimeCalculator.EVENT_ACTIVITY_PAUSED, t0 + 63 * m),
        )
        val summary = ScreenTimeCalculator.aggregateUsageEvents(
            events = events,
            startOfDayMs = t0,
            nowMs = t0 + 70 * m,
            isScreenInteractive = false,
            allowedPackages = setOf("com.google.android.apps.youtube.music", "com.android.chrome"),
        )
        assertEquals(22L, summary.totalMinutes)
        assertEquals(2, summary.topShares.size)
    }

    @Test
    fun screenTimeLayout_preventsTextDonutOverlapAndScalesChunkyStrokeAcrossSizes() {
        val pillSizes = listOf(320f to 160f, 440f to 219f, 600f to 180f)
        for ((w, h) in pillSizes) {
            val m = ScreenTimeLayout.compute(w, h)
            assertTrue("Expected donut for ${w}x${h}", m.showDonut)
            assertTrue("Expected pill shape for ${w}x${h}", m.isPillShape)
            assertTrue(
                "Text overlaps donut for ${w}x${h}: ${m.textLeftX + m.maxTextWidth} >= ${m.ringLeftEdge}",
                m.textLeftX + m.maxTextWidth < m.ringLeftEdge,
            )
            assertTrue(m.ringCenterX + m.donutDiameter / 2f <= w)
            assertTrue(m.ringCenterY - m.donutDiameter / 2f >= 0f)
            assertTrue(m.ringCenterY + m.donutDiameter / 2f <= h)
        }

        val a55Default = ScreenTimeLayout.compute(440f, 219f)
        assertTrue("Expected chunky stroke on 440x219, got ${a55Default.strokeWidth}", a55Default.strokeWidth > 35f)

        val a55ThreeByTwo = ScreenTimeLayout.compute(690f, 498f)
        assertTrue(a55ThreeByTwo.showDonut)
        assertFalse(a55ThreeByTwo.isPillShape)
        assertTrue("Expected chunky stroke on 690x498, got ${a55ThreeByTwo.strokeWidth}", a55ThreeByTwo.strokeWidth > 60f)
        assertTrue(a55ThreeByTwo.textLeftX + a55ThreeByTwo.maxTextWidth < a55ThreeByTwo.ringLeftEdge)

        val narrow3x2 = ScreenTimeLayout.compute(240f, 180f)
        assertTrue(narrow3x2.showDonut)
        assertFalse(narrow3x2.isPillShape)
        assertTrue(narrow3x2.textLeftX + narrow3x2.maxTextWidth < narrow3x2.ringLeftEdge)

        val square = ScreenTimeLayout.compute(180f, 180f)
        assertFalse(square.showDonut)
        assertFalse(square.isPillShape)
        assertTrue(square.textLeftX + square.maxTextWidth <= 180f)
    }
}
