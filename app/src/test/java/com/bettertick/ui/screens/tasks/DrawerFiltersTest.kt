package com.bettertick.ui.screens.tasks

import com.bettertick.data.model.Task
import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Test

class DrawerFiltersTest {
    private val today = LocalDate.of(2026, 12, 26)
    private fun at(day: LocalDate) = Timestamp(Date.from(day.atStartOfDay(ZoneId.systemDefault()).toInstant()))
    private val late = Task(title = "책 반납", dueDate = at(today.minusDays(1)), createdAt = at(today), updatedAt = at(today))
    private val unscheduled = late.copy(title = "여행 계획", dueDate = null, listId = "private")

    @Test fun overdueOnlyIncludesOpenLateOneOffTasks() {
        val tasks = listOf(late, late.copy(title = "야간"), late.copy(repeatRule = "DAILY"),
            late.copy(dueDate = at(today)), late.copy(dueDate = at(today.plusDays(1))),
            late.copy(isCompleted = true), late.copy(isAbandoned = true), unscheduled)
        assertFilter(SmartList.OVERDUE, tasks, listOf(late))
    }

    @Test fun undatedIncludesOpenTasksAcrossLists() {
        val inbox = unscheduled.copy(listId = "")
        val tasks = listOf(late, unscheduled, inbox, unscheduled.copy(isCompleted = true),
            unscheduled.copy(isAbandoned = true))
        assertFilter(SmartList.UNDATED, tasks, listOf(unscheduled, inbox))
    }

    @Test fun recurringRowsKeepTheAnchorAndEditOnlyTheVisibleDaysNotes() {
        val tomorrow = today.plusDays(1)
        val task = late.copy(repeatRule = "DAILY", completedDates = listOf(tomorrow.toString()))
        val entry = TaskFilter.Tomorrow.entryFor(task, today)
        assertEquals(tomorrow, entry.day)
        assertEquals(at(tomorrow), entry.display.dueDate)
        assertEquals(true, entry.display.isCompleted)
        assertEquals(0, smartListCount(SmartList.TOMORROW, listOf(task), emptyList(), today))
        assertEquals(1, smartListCount(SmartList.TODAY, listOf(task), emptyList(), today))
        val edited = entry.withEditedNotes(entry.display.copy(notes = "읽을 책"))
        assertEquals(task.copy(notes = "읽을 책"), edited)
        assertEquals(task, edited.editorOriginal)
        assertEquals(null, TaskFilter.Inbox.entryFor(task, today).day)
    }

    @Test fun nextSevenDaysSkipsExceptionsAndFinishedDaysAcrossTheYear() {
        val task = late.copy(repeatRule = "DAILY", exceptions = listOf(today.plusDays(1).toString()),
            completedDates = listOf(today.toString(), "x:${today.plusDays(2)}", today.plusDays(3).toString(),
                today.plusDays(4).toString(), today.plusDays(5).toString()))
        assertEquals(false, TaskFilter.Tomorrow.matches(task, emptyList(), today))
        assertEquals(true, TaskFilter.Today.entryFor(task, today).display.isCompleted)
        assertEquals(LocalDate.of(2027, 1, 1), TaskFilter.Next7Days.entryFor(task, today).day)
        assertEquals(1, smartListCount(SmartList.NEXT7, listOf(task), emptyList(), today))
        val finished = task.copy(completedDates = task.completedDates + "2027-01-01")
        assertEquals(0, smartListCount(SmartList.NEXT7, listOf(finished), emptyList(), today))
        assertEquals(today, TaskFilter.Next7Days.entryFor(finished, today).day)
    }

    @Test fun wholeSeriesAndSingleTasksKeepTheirOwnStatus() {
        val task = late.copy(repeatRule = "DAILY", checkWholeSeries = true,
            completedDates = listOf(today.toString()))
        assertEquals(false, TaskFilter.Today.entryFor(task, today).display.isCompleted)
        assertEquals(1, smartListCount(SmartList.TODAY, listOf(task), emptyList(), today))
        assertEquals(late, TaskFilter.Today.entryFor(late, today).display)
        assertEquals(null, TaskFilter.Today.entryFor(late, today).day)
    }

    private fun assertFilter(list: SmartList, tasks: List<Task>, expected: List<Task>) {
        val filter = list.toFilter()
        assertEquals(list.key, filter.key)
        assertEquals(list.label, filter.title)
        assertEquals(expected, tasks.filter { filter.matches(it, emptyList(), today) })
        assertEquals(expected.size, smartListCount(list, tasks, emptyList(), today))
    }
}
