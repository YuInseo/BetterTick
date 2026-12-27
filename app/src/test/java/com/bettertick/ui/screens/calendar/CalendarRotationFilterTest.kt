package com.bettertick.ui.screens.calendar

import com.bettertick.data.model.Task
import com.bettertick.data.model.usesWorkPresentation
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class CalendarRotationFilterTest {
    @Test fun retiredPresetCannotHideNormalTasksOrChangeOldRecords() {
        val hidden = CalendarPrefs.hiddenListIds
        val tags = CalendarPrefs.tagFilter
        val date = LocalDate.of(2026, 12, 17)
        val shift = Task(title = "야간", tagIds = listOf("keep"), repeatRule = "DAILY",
            leaves = mapOf(date.toString() to "연차"), dayShifts = mapOf(date.toString() to "주"))
        try {
            CalendarPrefs.updateFilter(setOf("hidden"), setOf("keep"))
            CalendarPrefs.updateRotationOnly(true)
            assertFalse(CalendarPrefs.rotationOnly)
            assertTrue(CalendarPrefs.passesFilter(Task(title = "운동", tagIds = listOf("keep")), date))
            assertTrue(CalendarPrefs.passesFilter(shift, date))
            assertFalse(CalendarPrefs.passesFilter(shift.copy(listId = "hidden"), date))
            assertFalse(CalendarPrefs.passesFilter(shift.copy(tagIds = emptyList()), date))
            assertFalse(shift.usesWorkPresentation())
            assertEquals("DAILY", shift.repeatRule)
            assertEquals("연차", shift.leaves[date.toString()])
            assertEquals("주", shift.dayShifts[date.toString()])
        } finally {
            CalendarPrefs.updateFilter(hidden, tags)
        }
    }
}
