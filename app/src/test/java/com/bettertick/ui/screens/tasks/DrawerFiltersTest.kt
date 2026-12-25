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

    private fun assertFilter(list: SmartList, tasks: List<Task>, expected: List<Task>) {
        val filter = list.toFilter()
        assertEquals(list.key, filter.key)
        assertEquals(list.label, filter.title)
        assertEquals(expected, tasks.filter { filter.matches(it, emptyList(), today) })
        assertEquals(expected.size, smartListCount(list, tasks, emptyList(), today))
    }
}
