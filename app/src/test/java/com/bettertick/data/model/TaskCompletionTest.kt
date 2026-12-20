package com.bettertick.data.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskCompletionTest {
    private val nov14 = LocalDate.parse("2026-11-14")
    private val nov15 = LocalDate.parse("2026-11-15")
    private val repeat = Task(id = "r", title = "운동", repeatRule = "DAILY", completedDates = listOf("2026-11-14"))

    @Test fun repeatingTaskIsCheckedPerDay() {
        assertTrue(repeat.checksPerDay())
        assertTrue(repeat.completedOn(nov14))
        assertFalse(repeat.completedOn(nov15))
        assertTrue(repeat.forDay(nov14).isCompleted)
        assertFalse(repeat.forDay(nov15).isCompleted)
    }

    @Test fun wholeSeriesOptionUsesTheTaskFlag() {
        val whole = repeat.copy(checkWholeSeries = true, isCompleted = true)
        assertFalse(whole.checksPerDay())
        assertTrue(whole.completedOn(nov15))
        assertTrue(whole.forDay(nov15).isCompleted)
    }

    @Test fun cancelledChildDoesNotCancelOtherDaysOrItsParent() {
        val parent = repeat.copy(id = "shift", completedDates = emptyList())
        val child = repeat.copy(parentId = parent.id, isAbandoned = true,
            completedDates = listOf(abandonedKey(nov14), nov15.toString()))
        assertTrue(child.forDay(nov14).isAbandoned)
        assertFalse(child.forDay(nov14).isCompleted)
        assertFalse(child.forDay(nov15).isAbandoned)
        assertTrue(child.forDay(nov15).isCompleted)
        assertFalse(child.forDay(nov15.plusDays(1)).isAbandoned)
        assertFalse(parent.forDay(nov14).isAbandoned)
        // Re-projecting an already rendered cancelled row must not leak its flag.
        assertFalse(child.forDay(nov14).forDay(nov15).isAbandoned)
    }

    @Test fun explicitDateWinsAndUndatedStatusNeverTargetsWholeRepeat() {
        val child = repeat.copy(parentId = "shift")
        assertEquals(nov14, child.statusDay(nov14, today = nov15))
        assertEquals(nov15, child.statusDay(null, today = nov15))
        assertNull(child.copy(checkWholeSeries = true).statusDay(nov14, today = nov15))
        assertNull(child.copy(repeatRule = null).statusDay(nov14, today = nov15))
    }

    @Test fun explicitWholeSeriesCancellationStillWorks() {
        val whole = repeat.copy(checkWholeSeries = true, isAbandoned = true)
        assertTrue(whole.forDay(nov14).isAbandoned)
        assertTrue(whole.forDay(nov15).isAbandoned)
    }

    @Test fun oneOffTaskIsUnchanged() {
        val once = Task(id = "o", title = "x", isCompleted = true)
        assertFalse(once.checksPerDay())
        assertTrue(once.forDay(nov15).isCompleted)
    }
}
