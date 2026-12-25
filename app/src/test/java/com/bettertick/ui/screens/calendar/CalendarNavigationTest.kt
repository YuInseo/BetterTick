package com.bettertick.ui.screens.calendar

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.runBlocking
import com.bettertick.ui.screens.calendar.components.MonthCalendarGrid
import com.bettertick.ui.screens.calendar.components.relativeDayLabel
import com.bettertick.ui.screens.calendar.components.calendarFlingVelocity
import com.bettertick.ui.screens.calendar.components.shouldTurnPage
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class CalendarNavigationTest {
    @Test fun calendarReleaseIsGentleAtLowSpeedAndLimitsFastFlingsAcrossDensities() {
        val velocities = listOf(0f, 200f, 800f, 2400f, 4800f, 12000f)
        val speeds = velocities.map { calendarFlingVelocity(it, 1f) }
        assertEquals(0f, speeds.first(), 0f)
        assertTrue(speeds[1] > 180f)
        assertTrue(speeds.last() < 3600f)
        assertTrue(speeds.zipWithNext().all { (a, b) -> a < b })
        for (v in velocities) {
            assertEquals(calendarFlingVelocity(v, 1f), -calendarFlingVelocity(-v * 3f, 3f) / 3f, .01f)
        }
    }

    @Test fun horizontalReleaseUsesDistanceDirectionAndSpeed() {
        for (density in listOf(1f, 2f, 3.5f)) {
            fun turn(dx: Float, velocity: Float) = shouldTurnPage(dx * density, velocity * density, density)
            assertFalse(turn(5f, 1300f))
            assertFalse(turn(-36f, -200f))
            assertTrue(turn(23f, 850f))
            assertTrue(turn(-72f, 0f))
            assertFalse(turn(-72f, 850f))
        }
    }

    @Test fun relativeDayBadgesUseCalendarDaysAcrossNewYearAndLeapDay() {
        for (today in listOf(LocalDate.of(2027, 1, 1), LocalDate.of(2028, 3, 1))) {
            val labels = (-3L..3L).map { relativeDayLabel(today.plusDays(it), today) }
            assertEquals(listOf(null, "그제", "어제", "오늘", "내일", "모레", null), labels)
        }
    }

    @Test fun weekCanBePulledBackAfterReachingTheEndWithoutOpeningMonth() {
        val visible = mutableListOf<Float>()
        val drag = MonthDrag({ 100f }, visible::add, null)
        drag.move(145f)
        drag.move(-28f)
        drag.move(-90f)
        assertEquals(listOf(100f, 72f, 0f), visible)
    }

    @Test fun returningFromDateFindsCorrectWeekEvenAcrossMonthBoundary() {
        val start = LocalDate.of(2026, 11, 30)
        val weeks = List(6) { w -> List(7) { d -> start.plusDays((w * 7 + d).toLong()) } }
        val grid = MonthCalendarGrid(weeks)
        assertEquals(0, grid.weekIndexFor(LocalDate.of(2026, 12, 1)))
        assertEquals(3, grid.weekIndexFor(LocalDate.of(2026, 12, 24)))
        assertEquals(4, grid.weekIndexFor(LocalDate.of(2027, 1, 1)))
        val december = java.time.YearMonth.of(2026, 12)
        assertEquals(0, grid.startIndex(december, december.atDay(1)))
        assertEquals(1, grid.startIndex(december, december.atDay(24)))
        assertEquals(2, grid.startIndex(december, december.atEndOfMonth()))
        assertEquals(-1, grid.weekIndexFor(start.minusDays(1)))
        assertEquals(-1, grid.weekIndexFor(start.plusWeeks(6)))
        assertEquals(-1, MonthCalendarGrid(emptyList()).weekIndexFor(start))
    }

    @Test fun monthTracksPastTheOldThresholdAndOpensOnceAtTheEnd() {
        val pulled = mutableListOf<Float>()
        var opens = 0
        val drag = MonthDrag({ 480f }, { pulled.add(it) }) { opens++ }
        drag.move(32f)
        drag.move(80f)
        drag.move(97f)
        drag.move(-152f)
        assertEquals(listOf(32f, 112f, 209f, 57f), pulled)
        assertEquals(0, opens)
        drag.move(423f)
        drag.move(10f)
        assertEquals(480f, pulled.last())
        assertEquals(1, opens)
    }

    @Test fun newDragCanCatchTheSettlingPanelWithoutJumping() {
        val pulled = mutableListOf<Float>()
        val drag = MonthDrag({ 500f }, { pulled.add(it) }) { fail("Unfinished drag") }
        drag.move(90f)
        drag.reset(172f)
        drag.move(-15f)
        drag.reset()
        drag.move(10f)
        assertEquals(listOf(90f, 157f, 10f), pulled)
    }

    @Test fun reversingPullClosesThePreviewBeforeScrollingTasks() {
        val pulled = mutableListOf<Float>()
        val drag = MonthDrag({ 480f }, { pulled.add(it) }) { fail("Cancelled drag must not open the month") }
        drag.move(27f)
        val up = Offset(0f, -11f)
        assertEquals(Offset.Zero, drag.onPreScroll(up, NestedScrollSource.Fling))
        assertEquals(up, drag.onPreScroll(up, NestedScrollSource.Drag))
        assertEquals(Offset(0f, -16f), drag.onPreScroll(Offset(0f, -60f), NestedScrollSource.Drag))
        assertEquals(Offset.Zero, drag.onPreScroll(up, NestedScrollSource.Drag))
        assertEquals(listOf(27f, 16f, 0f), pulled)
    }

    @Test fun returningFromAPartialPullDoesNotFlingTheList() = runBlocking {
        val drag = MonthDrag({ 480f }, {}) { fail("Too short to open") }
        val velocity = Velocity(0f, -1800f)
        drag.move(24f)
        assertEquals(velocity, drag.onPreFling(velocity))
        drag.reset()
        assertEquals(Velocity.Zero, drag.onPreFling(velocity))
    }

    @Test fun onlyUnusedDownwardFingerMovementAtTopCounts() {
        var opens = 0
        val drag = MonthDrag({ 32f }, {}) { opens++ }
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
