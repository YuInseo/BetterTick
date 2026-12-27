package com.bettertick.ui.screens.calendar

import com.bettertick.data.model.Task
import com.bettertick.data.model.showOnSchedule
import com.bettertick.ui.screens.custom.dashboardShifts
import com.bettertick.util.DateUtils.toTimestamp
import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import org.junit.Assert.*
import org.junit.Test

class RotationVisibilityTest {
    private val day = LocalDate.of(2039, 6, 6)
    private val shift = Task(id = "rotation", title = "주간", repeatRule = "DAILY",
        dueDate = day.toTimestamp(), notes = "- [ ] 준비")

    @Test fun datedRootRotationsAreOptInButWorkRecordsAndOtherTasksStayAvailable() {
        for (title in listOf("주", "야", "비", "휴", "주간", "야간 (병가)", "비번", "휴무")) {
            val task = shift.copy(title = title)
            assertFalse(task.showOnSchedule(day, false))
            assertTrue(task.showOnSchedule(day, true))
            assertSame(task, dashboardShifts(listOf(task), day).single())
            assertTrue(task.copy(parentId = "p").showOnSchedule(day, false))
            assertTrue(task.copy(dueDate = null).showOnSchedule(day, false))
        }
        for (title in listOf("일근", "당직", "야간 산책", "휴가 신청", "주간 회의")) {
            assertTrue(shift.copy(title = title).showOnSchedule(day, false))
        }
    }

    @Test fun mixedSeriesAndItsChecklistUseTheEffectiveDayEvenWhenSharing() {
        val next = day.plusDays(1)
        val mixed = shift.copy(dayShifts = mapOf(day.toString() to "일근", next.toString() to "야간"))
        val check = mixed.checkItemEntries().single()
        val visible = includingCheckItemParents(listOf(mixed)) { row, date -> row.showOnSchedule(date, false) }
        for (row in listOf(mixed, check)) {
            assertTrue(visible(row, day))
            assertFalse(visible(row, next))
        }
        assertFalse(mixed.copy(title = "당직").showOnSchedule(next, false))
        val dates = listOf(day, next)
        val text = buildCalendarShareText("일정", dates, listOf(mixed), false)
        assertTrue(text.contains("일근"))
        assertFalse(text.contains("야간"))
        assertFalse(text.contains("주간"))
        assertTrue(buildCalendarShareText("일정", dates, listOf(mixed), true).contains("야간"))
    }

    @Test fun weeklyReportRespectsOvernightVisibilityAndKeepsOrdinaryDuty() {
        val night = shift.copy(title = "야간", repeatRule = null, durationMinutes = 900,
            dueDate = Timestamp(Date.from(day.minusDays(1).atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant())))
        val tasks = listOf(night, night.copy(title = "당직", id = "duty"))
        assertEquals(540L, calculateWeeklyPlan(tasks, day, WeeklyPlanFilter(showRotation = false)).minutes)
        assertEquals(1080L, calculateWeeklyPlan(tasks, day, WeeklyPlanFilter(showRotation = true)).minutes)
    }
}
