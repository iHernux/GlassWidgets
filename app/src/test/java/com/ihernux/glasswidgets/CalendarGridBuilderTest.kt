package com.ihernux.glasswidgets

import com.ihernux.glasswidgets.calendar.CalendarGridBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class CalendarGridBuilderTest {

    @Test
    fun buildMonth_december2026StartsTuesdayAndHas42Cells() {
        val grid = CalendarGridBuilder.buildMonth(2026, 12, todayDay = 6, locale = Locale.forLanguageTag("tr-TR"))
        assertEquals("ARA", grid.monthLabel)
        assertEquals(42, grid.cells.size)
        // Dec 1, 2026 is Tuesday -> Monday (index 0) is null, Tuesday (index 1) is day 1
        assertNull(grid.cells[0].day)
        assertEquals(1, grid.cells[1].day)
        // Dec 6 is Sunday (index 6) and marked today
        assertEquals(6, grid.cells[6].day)
        assertTrue(grid.cells[6].isToday)
        assertTrue(grid.cells[6].isWeekend)
    }

    @Test
    fun buildMonth_leapYearFebruaryHas29Days() {
        val grid = CalendarGridBuilder.buildMonth(2024, 2, todayDay = null, locale = Locale.US)
        assertEquals("FEB", grid.monthLabel)
        val nonNullDays = grid.cells.mapNotNull { it.day }
        assertEquals(29, nonNullDays.size)
        assertEquals(1, nonNullDays.first())
        assertEquals(29, nonNullDays.last())
    }
}
