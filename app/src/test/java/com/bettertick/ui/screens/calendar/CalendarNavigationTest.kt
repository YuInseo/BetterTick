package com.bettertick.ui.screens.calendar

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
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

    @Test fun monthOpensOnceWhileMovingAndShortDragsDoNotAccumulate() {
        var opens = 0
        val drag = MonthDrag(32f) { opens++ }
        drag.move(24f)
        drag.reset()
        drag.move(21f)
        drag.move(-5f)
        drag.move(15f)
        assertEquals(0, opens)
        drag.move(1f)
        assertEquals(1, opens)
        drag.move(80f)
        assertEquals(1, opens)
        drag.reset()
        drag.move(40f)
        assertEquals(2, opens)
    }

    @Test fun onlyUnusedDownwardFingerMovementAtTopCounts() {
        var opens = 0
        val drag = MonthDrag(32f) { opens++ }
        fun scroll(used: Float, rest: Float) = drag.onPostScroll(
            Offset(0f, used), Offset(10f, rest), NestedScrollSource.Drag
        )
        assertEquals(Offset.Zero, scroll(100f, 0f))
        assertEquals(Offset.Zero, drag.onPostScroll(Offset.Zero, Offset(0f, 200f), NestedScrollSource.Fling))
        assertEquals(Offset(0f, 19f), scroll(15f, 19f))
        assertEquals(Offset.Zero, scroll(-4f, 0f))
        scroll(4f, 20f)
        assertEquals(0, opens)
        scroll(0f, 12f)
        assertEquals(1, opens)
    }
}
