package com.bettertick.ui.screens.tasks.components

import com.bettertick.data.model.Task
import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Date
import org.junit.Assert.*
import org.junit.Test

class QuickDateActionsTest {
    private val today = LocalDate.of(2026, 12, 28)
    private val now = today.atTime(10, 20)
    private val scheduled = today.atTime(23, 45)
    private val stamp = Timestamp(Date.from(scheduled.atZone(ZoneId.systemDefault()).toInstant()))
    private val task = Task("walk", title = "산책", dueDate = stamp, reminders = listOf(15, 30),
        tagIds = listOf("work"), createdAt = stamp, updatedAt = stamp)

    @Test fun mondayAndDelaysKeepTaskTimeAndCrossMonths() {
        assertEquals(scheduled.plusWeeks(1), DateAction.NEXT_MONDAY.target(now, scheduled))
        assertEquals(scheduled.plusDays(1), DateAction.TOMORROW.target(now, scheduled))
        assertEquals(scheduled.plusMinutes(30), DateAction.MIN_30.target(now, scheduled))
        assertEquals(today.plusDays(1).atTime(9, 0), DateAction.TOMORROW_MORNING.target(now, scheduled))
        assertEquals(today.atStartOfDay(), DateAction.TODAY.target(now, null))
        assertEquals(now.plusHours(1), DateAction.HOUR_1.target(now, null))
    }

    @Test fun clearAndRescheduleOnlyChangeDateFields() {
        val cleared = task.withQuickDate(null)
        assertSame(task, cleared.editorOriginal)
        assertEquals(task.copy(dueDate = null, reminders = emptyList()), cleared)
        val edited = task.withQuickDate(scheduled.plusDays(1))
        assertSame(task, edited.editorOriginal)
        assertEquals(task.reminders, edited.reminders)
        assertEquals(LocalTime.of(23, 45), edited.dueDate!!.toDate().toInstant().atZone(ZoneId.systemDefault()).toLocalTime())
    }

    @Test fun aRepeatCanOnlyTargetAnActualOccurrence() {
        val series = task.copy(repeatRule = "DAILY", exceptions = listOf("2026-12-29"))
        assertEquals(today, series.quickDay(null, today))
        assertEquals(null, series.quickDay(today.plusDays(1), today))
        assertEquals(today.plusDays(2), series.quickDay(today.plusDays(2), today))
        assertTrue(runCatching { series.withQuickDate(null) }.isFailure)
        val actions = dateActions(listOf(DateAction.MIN_10, DateAction.DELETE, DateAction.TOMORROW), true, true)
        assertEquals(listOf(DateAction.TOMORROW, DateAction.PICK_DATE, DateAction.SKIP), actions)
    }

    @Test fun keepsManualPickerAndHidesInvalidButtons() {
        val slots = listOf(DateAction.SKIP, DateAction.TODAY, DateAction.TODAY, null)
        assertEquals(listOf(DateAction.TODAY, DateAction.PICK_DATE), dateActions(slots, false, false))
        assertEquals(listOf(DateAction.TODAY, DateAction.PICK_DATE, DateAction.DELETE), dateActions(slots, false, true))
    }
}
