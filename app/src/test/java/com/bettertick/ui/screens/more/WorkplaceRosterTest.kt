package com.bettertick.ui.screens.more

import com.bettertick.data.model.Task
import com.bettertick.ui.screens.tasks.Workplace
import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkplaceRosterTest {
    private val day = LocalDate.of(2026, 12, 31)
    private val month = YearMonth.from(day)
    private val workplace = Workplace("wp", "달빛 출판사", day.minusDays(2))

    private fun shift(name: String, date: LocalDate, hour: Int = 0) = Task(
        title = name,
        dueDate = Timestamp(Date.from(date.atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant()))
    )

    private fun roster(vararg tasks: Task) = workplaceScheduleDays(
        workplace, listOf(workplace), month, tasks.toList()
    ).map { it.toRosterDay() }

    @Test fun countDatesOnceAndOnlyKeepMatchingEntriesOnMixedDays() {
        val days = roster(
            shift("주간", day, 9), shift("주", day, 14), shift("휴무", day),
            shift("야간", day.minusDays(1)).copy(dayShifts = mapOf(day.minusDays(1).toString() to "주간")),
            shift("휴무", day.minusDays(3)), shift("주간", day.plusDays(1))
        )
        assertEquals(mapOf("주" to 2, "휴" to 1), rosterDayCounts(days))
        assertEquals(listOf("휴", "주"), days.last().kinds)
        assertEquals(listOf(1, 2), filterRoster(days, "주", null).map { it.shifts.size })
        assertEquals(listOf("휴무"), filterRoster(days, "휴", null).single().shifts.map { it.label })
        assertEquals(days.last(), filterRoster(days, null, day).single())
        assertTrue(filterRoster(days, "야", null).isEmpty())
    }

    @Test fun olderWorkplacesOpenAtTheLastCoveredDateEvenWithoutAnEnd() {
        val next = Workplace("next", "다른 회사", day.plusDays(1))
        val workplaces = listOf(workplace, next)
        assertEquals(day, rosterReferenceDay(workplace, workplaces, day.plusYears(2)))
        assertEquals(day.plusDays(1), rosterReferenceDay(next, workplaces, day.minusDays(1)))
        assertEquals(day.minusDays(1), rosterReferenceDay(workplace, workplaces, day.minusDays(1)))
    }

    @Test fun shortcutHonorsEmploymentBoundariesAndOrdersByClockInsteadOfSeriesStart() {
        val next = Workplace("next", "다른 회사", day.plusDays(1))
        val tasks = listOf(
            shift("야간", day.minusDays(2), 18).copy(repeatRule = "DAILY"), shift("주간", day, 9),
            shift("산책", day), shift("비번", day).copy(parentId = "parent"), shift("휴무", day.plusDays(1))
        )
        assertEquals("오늘 주간·야간", currentRosterSummary(workplace, listOf(workplace, next), day, tasks))
        assertEquals("오늘 주간·야간  /  내일 휴무·야간",
            currentRosterSummary(workplace, listOf(workplace), day, tasks))
        assertEquals(listOf("주", "야"), roster(*tasks.toTypedArray()).last().kinds)
    }

    @Test fun upcomingCrossesNewYearAndStopsAtTheNextEmployer() {
        val tasks = listOf(
            shift("당직", day).copy(repeatRule = "DAILY", repeatEnd = "COUNT:3",
                exceptions = listOf(day.plusDays(1).toString())),
            shift("휴무", day.plusDays(3))
        )
        val result = upcomingRoster(workplace, listOf(workplace), day, tasks)
        assertEquals(LocalDate.of(2027, 1, 2), result.work?.date)
        assertEquals(listOf("당직"), result.work?.kinds)
        assertEquals(LocalDate.of(2027, 1, 3), result.rest?.date)
        val next = Workplace("next", "다음 회사", day.plusDays(3))
        assertEquals(result.copy(rest = null), upcomingRoster(workplace, listOf(workplace, next), day, tasks))
        assertEquals(result.copy(work = null), upcomingRoster(next, listOf(workplace, next), day, tasks))
    }

    @Test fun upcomingWorkWinsAMixedDayAndUsesTheEffectiveKindsAndHours() {
        val tomorrow = day.plusDays(1)
        val result = upcomingRoster(workplace, listOf(workplace), day, listOf(
            shift("휴무", tomorrow),
            shift("비", tomorrow, 18).copy(dayShifts = mapOf(tomorrow.toString() to "야간"), durationMinutes = 900),
            shift("일근", tomorrow, 9),
            shift("주간", day.plusDays(3)).copy(dayShifts = mapOf(day.plusDays(3).toString() to "비번"))
        ))
        assertEquals(tomorrow, result.work?.date)
        assertEquals(listOf("일근", "야"), result.work?.kinds)
        assertEquals("18:00–09:00 (다음 날)", result.work?.shifts?.last()?.hours)
        assertEquals(day.plusDays(3), result.rest?.date)
        assertEquals(listOf("비"), result.rest?.kinds)
    }

    @Test fun fullLeaveIsNeitherAWorkReminderNorAnImplicitRestButHalfDaysStillNeedWork() {
        val halfDay = day.plusDays(3)
        val result = upcomingRoster(workplace, listOf(workplace), day, listOf(
            shift("야간 (병가)", day.plusDays(1)),
            shift("당직", day.plusDays(2)).copy(leaves = mapOf(day.plusDays(2).toString() to "연차")),
            shift("주간 (전병가)", halfDay, 9),
            shift("야간", halfDay, 18).copy(leaves = mapOf(halfDay.toString() to "후반차"))
        ))
        assertEquals(halfDay, result.work?.date)
        assertEquals(listOf("주", "야"), result.work?.kinds)
        assertNull(result.rest)
    }

    @Test fun shortcutAndEditorUseDatedLeaveEvenWhenSeriesHasAnOldSuffix() {
        val series = shift("주간 (병가)", day).copy(repeatRule = "DAILY",
            leaves = mapOf(day.plusDays(1).toString() to "연차"))
        val next = upcomingRoster(workplace, listOf(workplace), day, listOf(series))
        assertEquals(day.plusDays(2), next.work?.date)
    }

    @Test fun upcomingSkipsChildrenCancellationsExpiredSeriesAndUnscheduledDates() {
        val tomorrow = day.plusDays(1)
        val tasks = listOf(
            shift("야간", tomorrow).copy(parentId = "parent"),
            shift("주간", tomorrow).copy(isAbandoned = true),
            shift("휴무", tomorrow).copy(repeatRule = "DAILY", repeatEnd = "DATE:$tomorrow",
                completedDates = listOf("x:$tomorrow")),
            shift("당직", day.minusYears(1)).copy(repeatRule = "DAILY", repeatEnd = "DATE:$day"),
            shift("비번", day.minusYears(1)).copy(repeatRule = "CUSTOM|ByDueDate|4|Day||", repeatEnd = "COUNT:2"),
            shift("운동", day.plusDays(2))
        )
        assertEquals(UpcomingRoster(), upcomingRoster(workplace, listOf(workplace), day, tasks))
    }

    @Test fun upcomingIncludesDayNinetyAndExcludesTodayAndDayNinetyOne() {
        val tasks = listOf(shift("주", day), shift("휴", day), shift("일근", day.plusDays(90)),
            shift("비번", day.plusDays(91)))
        val result = upcomingRoster(workplace, listOf(workplace), day, tasks)
        assertEquals(day.plusDays(90), result.work?.date)
        assertNull(result.rest)
        val ended = workplace.copy(end = day.plusDays(89))
        assertEquals(UpcomingRoster(), upcomingRoster(ended, listOf(ended), day, tasks))
    }

    @Test fun clipboardContainsOnlyVisibleDatesKindsAndTimes() {
        val days = roster(
            shift("야간 (병가)", day, 18).copy(id = "synthetic-private-id", durationMinutes = 900, notes = "비공개",
                leaves = mapOf(day.toString() to "병가"), dayShifts = mapOf(day.toString() to "알 수 없는 값")),
            shift("휴무", day.minusDays(1)), shift("회의", day, 16)
        )
        assertEquals("2026년 12월 근무표\n12/31(목)  야간 · 18:00–09:00 (다음 날)",
            rosterText(month, filterRoster(days, "야", null)))
    }

    @Test fun midnightIsAllDayAndLongDutiesShowTheRealDayOffset() {
        val labels = roster(shift("비번", day), shift("당직", day, 8).copy(durationMinutes = 48 * 60),
            shift("야간", day, 16).copy(durationMinutes = 8 * 60)).single().shifts.map { it.label }
        assertEquals(listOf("비번", "당직 · 08:00–08:00 (2일 뒤)", "야간 · 16:00–00:00 (다음 날)"), labels)
    }

    @Test fun skipAndCancellationNeverReappearInTheCopiedMonth() {
        val days = roster(shift("주", day.minusDays(2)).copy(repeatRule = "DAILY",
            exceptions = listOf(day.minusDays(1).toString()), completedDates = listOf("x:$day")))
        assertEquals("2026년 12월 근무표\n12/29(화)  주간", rosterText(month, days))
    }
}
