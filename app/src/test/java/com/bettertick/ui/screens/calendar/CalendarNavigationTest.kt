package com.bettertick.ui.screens.calendar

import com.bettertick.ui.screens.calendar.components.MonthCalendarGrid
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class CalendarNavigationTest {
    @Test fun returningFromDateFindsCorrectWeekEvenAcrossMonthBoundary() {
        val start = LocalDate.of(2026, 11, 30)
        val weeks = List(6) { w -> List(7) { d -> start.plusDays((w * 7 + d).toLong()) } }
        val grid = MonthCalendarGrid(weeks)
        assertEquals(0, grid.weekIndexFor(LocalDate.of(2026, 12, 1)))
        assertEquals(3, grid.weekIndexFor(LocalDate.of(2026, 12, 24)))
        assertEquals(4, grid.weekIndexFor(LocalDate.of(2027, 1, 1)))
        assertEquals(-1, grid.weekIndexFor(start.minusDays(1)))
        assertEquals(-1, grid.weekIndexFor(start.plusWeeks(6)))
        assertEquals(-1, MonthCalendarGrid(emptyList()).weekIndexFor(start))
    }

    @Test fun shortPullResetsAndStrongPullOrFlingOpensMonth() {
        assertFalse(shouldOpenMonthFromPull(0f, 1500f, 72f, 900f))
        assertFalse(shouldOpenMonthFromPull(25f, 500f, 72f, 900f))
        assertTrue(shouldOpenMonthFromPull(90f, 0f, 72f, 900f))
        assertTrue(shouldOpenMonthFromPull(25f, 1200f, 72f, 900f))
    }
}
