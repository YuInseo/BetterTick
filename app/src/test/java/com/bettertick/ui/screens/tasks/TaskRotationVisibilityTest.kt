package com.bettertick.ui.screens.tasks

import com.bettertick.data.model.Task
import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskRotationVisibilityTest {
    private val today = LocalDate.of(2042, 12, 30)
    private fun at(day: LocalDate) = Timestamp(Date.from(day.atStartOfDay(ZoneId.systemDefault()).toInstant()))
    private val duty = Task(id = "demo", title = "주간", dueDate = at(today.minusDays(10)),
        repeatRule = "DAILY", createdAt = at(today), updatedAt = at(today))

    @Test fun dateRowsAndBadgesUseTheSameVisibleOccurrenceAcrossYearEnd() {
        val later = today.plusDays(3)
        val mixed = duty.copy(dayShifts = mapOf(
            today.plusDays(1).toString() to "일근",
            today.plusDays(2).toString() to "당직",
            later.toString() to "일근"
        ), completedDates = listOf(today.plusDays(1).toString()), exceptions = listOf(today.plusDays(2).toString()))
        fun count(list: SmartList, show: Boolean = false) =
            smartListCount(list, listOf(mixed), emptyList(), today, show)

        assertNull(TaskFilter.Today.entryFor(mixed, today, false))
        assertEquals(0, count(SmartList.TODAY))
        assertEquals(1, count(SmartList.TODAY, true))
        assertTrue(requireNotNull(TaskFilter.Tomorrow.entryFor(mixed, today, false)).display.isCompleted)
        assertEquals(0, count(SmartList.TOMORROW))
        assertEquals(1, count(SmartList.NEXT7))
        val entry = requireNotNull(TaskFilter.Next7Days.entryFor(mixed, today, false))
        assertEquals(later, entry.day)
        assertEquals(at(later), entry.display.dueDate)
        assertSame(mixed, entry.source)
        assertEquals(mixed.dueDate, entry.withEditedNotes(entry.display.copy(notes = "연습")).dueDate)
        assertEquals("예정\n☐ 일근", buildTaskListShareText("예정", listOf(TaskGroup("a", "", listOf(entry.display)))))
        assertEquals(today, TaskFilter.Next7Days.entryFor(mixed, today, true)?.day)
    }

    @Test fun allHiddenWeekNeverFallsBackToAnEarlierVisibleAnchor() {
        val mixed = duty.copy(title = "일근", dayShifts = (0L..6L).associate { today.plusDays(it).toString() to "야" })
        assertTrue(mixed.showInTaskList(today, false))
        assertNull(TaskFilter.Next7Days.entryFor(mixed, today, false))
        assertEquals(0, smartListCount(SmartList.NEXT7, listOf(mixed), emptyList(), today))
        assertEquals(1, smartListCount(SmartList.NEXT7, listOf(mixed), emptyList(), today, true))
    }

    @Test fun listAndTagRowsUseTheDisplayedAnchorAndPreserveIndependentTasks() {
        val anchor = today.minusDays(10)
        val hidden = duty.copy(title = "당직", dayShifts = mapOf(anchor.toString() to "비번"))
        assertFalse(hidden.showInTaskList(today, false))
        assertTrue(hidden.showInTaskList(today, true))
        for (filter in listOf(TaskFilter.ByList("demo", "연습"), TaskFilter.ByTag("t", "연습"), TaskFilter.Inbox)) {
            assertNull(filter.entryFor(hidden, today, false))
            assertSame(hidden, filter.entryFor(hidden, today, true)?.source)
        }
        val child = duty.copy(parentId = "parent")
        val undated = duty.copy(dueDate = null, repeatRule = null)
        val ordinary = duty.copy(title = "야간 산책")
        assertEquals(3, smartListCount(SmartList.INBOX, listOf(duty, child, undated, ordinary), emptyList(), today))
        assertEquals(1, smartListCount(SmartList.UNDATED, listOf(undated), emptyList(), today))
    }

    @Test fun oneOffTasksAndArchivesRespectTheSameSwitch() {
        val oneOff = duty.copy(repeatRule = null, dueDate = at(today), title = "휴무")
        val done = oneOff.copy(isCompleted = true, completedAt = at(today))
        val cancelled = oneOff.copy(isAbandoned = true, abandonedAt = at(today))
        val all = listOf(oneOff, done, cancelled)
        for (list in listOf(SmartList.TODAY, SmartList.COMPLETED, SmartList.WONT_DO)) {
            assertEquals(0, smartListCount(list, all, emptyList(), today))
            assertEquals(1, smartListCount(list, all, emptyList(), today, true))
        }
    }
}
