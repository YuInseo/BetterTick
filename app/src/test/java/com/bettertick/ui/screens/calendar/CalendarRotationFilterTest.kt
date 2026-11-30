package com.bettertick.ui.screens.calendar

import com.bettertick.data.model.Task
import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarRotationFilterTest {
    @Test fun quickPresetShowsOnlyRotationAndRestoresOrdinaryFilters() {
        val hidden = CalendarPrefs.hiddenListIds
        val tags = CalendarPrefs.tagFilter
        val original = CalendarPrefs.rotationOnly
        val date = LocalDate.of(2026, 12, 17)
        val usual = Task(title = "야간", listId = "hidden", leaves = mapOf(date.toString() to "연차"))
        val switchedIn = Task(title = "일근", dayShifts = mapOf(date.toString() to "야"))
        val switchedOut = usual.copy(dayShifts = mapOf(date.toString() to "일근"))
        try {
            CalendarPrefs.updateFilter(setOf("hidden"), setOf("keep"))
            CalendarPrefs.updateRotationOnly(true)
            listOf("주", "주간", "야", "야간", "비", "비번", "휴", "휴무").forEach {
                assertTrue(it, CalendarPrefs.passesFilter(Task(title = it), date))
            }
            listOf("일근", "당직", "운동", "낮 수면").forEach {
                assertFalse(it, CalendarPrefs.passesFilter(Task(title = it), date))
            }
            assertTrue(CalendarPrefs.passesFilter(usual, date))
            assertTrue(CalendarPrefs.passesFilter(switchedIn))
            assertTrue(CalendarPrefs.passesFilter(switchedIn, date))
            assertFalse(CalendarPrefs.passesFilter(switchedIn, date.plusDays(1)))
            assertFalse(CalendarPrefs.passesFilter(switchedOut, date))

            CalendarPrefs.updateRotationOnly(false)
            assertFalse(CalendarPrefs.passesFilter(usual, date))
            assertTrue(CalendarPrefs.passesFilter(Task(title = "운동", tagIds = listOf("keep")), date))
        } finally {
            CalendarPrefs.updateFilter(hidden, tags)
            CalendarPrefs.updateRotationOnly(original)
        }
    }
}
