package com.ihernux.glasswidgets.calendar

import java.time.YearMonth
import java.util.Locale

data class CalendarDayCell(
    val day: Int?,
    val isToday: Boolean,
    val isWeekend: Boolean,
)

data class CalendarMonthGrid(
    val monthLabel: String,
    val dayHeaders: List<String>,
    val cells: List<CalendarDayCell>,
)

object CalendarGridBuilder {

    private val trMonths = listOf(
        "OCA", "ŞUB", "MAR", "NİS", "MAY", "HAZ",
        "TEM", "AĞU", "EYL", "EKİ", "KAS", "ARA"
    )
    private val enMonths = listOf(
        "JAN", "FEB", "MAR", "APR", "MAY", "JUN",
        "JUL", "AUG", "SEP", "OCT", "NOV", "DEC"
    )
    private val trDayHeaders = listOf("P", "S", "Ç", "P", "C", "C", "P")
    private val enDayHeaders = listOf("M", "T", "W", "T", "F", "S", "S")

    fun buildMonth(
        year: Int,
        month: Int,
        todayDay: Int?,
        locale: Locale = Locale.getDefault(),
    ): CalendarMonthGrid {
        val ym = YearMonth.of(year, month)
        val firstDayOffset = ym.atDay(1).dayOfWeek.value - 1 // Monday = 0 .. Sunday = 6
        val daysInMonth = ym.lengthOfMonth()

        val cells = ArrayList<CalendarDayCell>(42)
        for (idx in 0 until 42) {
            val dayNum = idx - firstDayOffset + 1
            val col = idx % 7
            val isWeekend = col >= 5
            if (dayNum in 1..daysInMonth) {
                cells.add(CalendarDayCell(day = dayNum, isToday = (todayDay == dayNum), isWeekend = isWeekend))
            } else {
                cells.add(CalendarDayCell(day = null, isToday = false, isWeekend = isWeekend))
            }
        }

        val isTr = locale.language.equals("tr", ignoreCase = true)
        val monthLabel = if (isTr) trMonths[month - 1] else enMonths[month - 1]
        val headers = if (isTr) trDayHeaders else enDayHeaders
        return CalendarMonthGrid(monthLabel = monthLabel, dayHeaders = headers, cells = cells)
    }
}
