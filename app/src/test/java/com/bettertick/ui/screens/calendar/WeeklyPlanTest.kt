package com.bettertick.ui.screens.calendar

import com.bettertick.data.model.Task
import com.google.firebase.Timestamp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date
import org.junit.Assert.*
import org.junit.Test

class WeeklyPlanTest {
    private val week = LocalDate.of(2026, 12, 27)
    private fun block(id: String, at: String, minutes: Int, list: String = "dev") =
        Task(id = id, title = id, listId = list, durationMinutes = minutes,
            dueDate = Timestamp(Date.from(LocalDateTime.parse(at).atZone(ZoneId.systemDefault()).toInstant())))

    @Test fun clipsOvernightBlocksAtBothWeekBoundariesAndRanksLists() {
        val plan = calculateWeeklyPlan(listOf(
            block("prior-night", "2026-12-26T23:30", 120),
            block("dev", "2027-01-01T09:00", 120),
            block("overlap", "2027-01-01T10:00", 60, "study"),
            block("end-night", "2027-01-02T23:30", 120, "study"),
            block("all-day", "2027-01-01T00:00", 1440),
            block("no-length", "2027-01-01T09:00", 0),
            block("outside", "2027-01-03T10:00", 120),
            block("not-dated", "2027-01-01T12:00", 120).copy(dueDate = null),
        ), week)
        assertEquals(listOf(WeeklyPlanList("dev", 210, 2), WeeklyPlanList("study", 90, 2)), plan.lists)
        assertEquals(300L, plan.minutes)
        assertEquals(4, plan.count)
    }

    @Test fun honorsFiltersAndDateSpecificExceptionsAndCancellation() {
        val task = block("repeating", "2026-12-30T14:00", 45).copy(
            tagIds = listOf("work"), repeatRule = "DAILY", exceptions = listOf("2027-01-01"),
            completedDates = listOf("2026-12-30", "x:2027-01-02"))
        val hidden = task.copy(listId = "hidden")
        val untagged = task.copy(tagIds = emptyList())
        val filter = WeeklyPlanFilter(setOf("hidden"), setOf("work"), showCompleted = false)
        assertEquals(45L, calculateWeeklyPlan(listOf(task, hidden, untagged), week, filter).minutes)
        assertEquals(90L, calculateWeeklyPlan(listOf(task), week, filter.copy(showCompleted = true)).minutes)
        assertEquals(0L, calculateWeeklyPlan(listOf(task.copy(repeatEnd = "DATE:2026-12-30")), week, filter).minutes)
    }

    @Test fun weekStartsFollowTheSelectedCalendarPreference() {
        val newYear = LocalDate.of(2027, 1, 1)
        assertEquals(week, planWeekStart(newYear, DayOfWeek.SUNDAY))
        assertEquals(week.plusDays(1), planWeekStart(newYear, DayOfWeek.MONDAY))
        assertEquals("1시간 5분", planMinutesLabel(65))
    }
}
