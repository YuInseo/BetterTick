package com.bettertick.ui.screens.custom

import com.bettertick.data.model.Task
import com.bettertick.data.model.leaveEntries
import com.bettertick.data.model.shiftKindOn
import com.bettertick.data.repository.dashboardShiftFields
import com.bettertick.ui.screens.calendar.CalendarPrefs
import com.bettertick.ui.screens.tasks.LeavePrefs
import com.bettertick.util.DateUtils.toLocalDate
import com.bettertick.util.DateUtils.toTimestamp
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class DashboardShiftsTest {
    private val day = LocalDate.of(2031, 7, 12)
    private val key = day.toString()
    private val first = day.minusDays(9)
    private val series = Task(id = "series", title = "야간", dueDate = first.toTimestamp(), repeatRule = "DAILY",
        notes = "공통", dayShifts = mapOf(first.toString() to "휴"), leaves = mapOf(day.minusDays(2).toString() to "지휴"))

    @Test fun oldBlockIsAvailableForNewTabsWithoutChangingTheStoredKey() {
        assertEquals("이번 주 근무", DashBlockType.label("week_shifts"))
        assertEquals(1, DashBlockType.sections.sumOf { it.second.count { id -> id == "week_shifts" } })
        val worker = CustomTabTemplates.single { it.name == "근무자용" }
        assertEquals(listOf("today", "week_shifts", "mini_calendar", "money"), worker.blocks.map { it.first })
    }

    @Test fun pagingAcrossShortMonthsAndYearsKeepsTheEditedDate() {
        val last = LocalDate.of(2032, 1, 31)
        val focused = RosterPosition.focus(last)
        val next = focused.page(weekly = false, step = 1)
        assertEquals(LocalDate.of(2032, 2, 29), next.anchor)
        assertEquals(focused, next.page(weekly = false, step = -1))
        assertEquals(last, next.picked)
        assertEquals(LocalDate.of(2031, 12, 27), focused.page(weekly = true, step = -5).anchor)
        assertNull(RosterPosition(day).page(weekly = false, step = -1).picked)
    }

    @Test fun onlyAdjacentUncustomizedWeekAndMonthShareTheViewSwitch() {
        val week = DashBlock(id = "w", type = DashBlockType.WEEK_SHIFTS)
        val month = DashBlock(id = "m", type = DashBlockType.MINI_CALENDAR)
        val other = DashBlock(id = "t", type = DashBlockType.TODAY)
        val template = listOf(other, week, month)
        assertTrue(template.isRosterPair(week))
        assertTrue(template.isRosterPair(month))
        assertFalse(template.isRosterPair(other))
        for (blocks in listOf(
            listOf(week), listOf(month), listOf(month, week), listOf(week, other, month),
            listOf(week.copy(collapsed = true), month), listOf(week, month.copy(half = true)),
            listOf(week.copy(title = "주간표"), month), listOf(week, month.copy(color = "pink"))
        )) assertFalse(blocks.any { blocks.isRosterPair(it) })
    }

    @Test fun registerOneDayAndEditOrClearEveryLeaveType() {
        val task = dashboardShiftDraft(null, day, "주", null).copy(id = "once")
        assertEquals(day, task.dueDate?.toLocalDate())
        assertEquals(0, task.durationMinutes)
        assertNull(task.repeatRule)
        for (label in listOf("전병가", "후병가", "전반차", "후반차", "병가", "연차", "지휴", "특휴")) {
            val next = dashboardShiftDraft(task, day, "주", label)
            assertEquals(listOf(day to label), next.leaveEntries())
            assertEquals(label, next.dashboardLeave(day))
            assertEquals(task, dashboardShiftDraft(next, day, "주", null))
        }
        assertThrows(IllegalArgumentException::class.java) { dashboardShiftDraft(task, day, "휴", "병가") }
        assertThrows(IllegalArgumentException::class.java) { dashboardShiftDraft(task, day, "비", "전반차") }
    }

    @Test fun switchingOneDateNeverRestartsOrRenamesTheSeries() {
        val edited = dashboardShiftDraft(series, day, "주", "전반차")
        assertEquals(series.copy(dayShifts = series.dayShifts + (key to "주"),
            leaves = series.leaves + (key to "전반차")), edited)
        assertEquals("야", edited.shiftKindOn(day.plusDays(1)))
        assertEquals("주", edited.shiftKindOn(day))
        assertEquals(series, dashboardShiftDraft(edited, day, "야", null))
        val rested = dashboardShiftDraft(edited, day, "비", null)
        assertNull(rested.dashboardLeave(day))
        assertEquals(series.leaves, rested.leaves)
        assertEquals("비", rested.shiftKindOn(day))
        assertSame(edited, dashboardShiftDraft(edited, day, "주", "전반차"))
        assertEquals(setOf("dayShifts.$key", "leaves.$key"), dashboardShiftFields(series, edited, day).keys)
    }

    @Test fun legacyTitlesAreReconciledOnlyOnTheAffectedDay() {
        val saved = series.copy(title = "야간（후병가）", repeatRule = null, dueDate = day.toTimestamp())
        assertEquals("후병가", saved.dashboardLeave(day))
        val updated = dashboardShiftDraft(saved, day, "주", "전병가")
        assertEquals("주간", updated.title)
        assertEquals("전병가", updated.dashboardLeave(day))
        assertEquals(setOf("title", "leaves.$key"), dashboardShiftFields(saved, updated, day).keys)
        val recurring = saved.copy(repeatRule = "DAILY")
        assertNull(recurring.dashboardLeave(day))
        val cleared = dashboardShiftDraft(dashboardShiftDraft(recurring, day, "야", "전반차"), day, "야", null)
        assertEquals(saved.title, cleared.title)
        assertEquals("", cleared.leaves[key])
        assertEquals(recurring.leaveEntries(), cleared.leaveEntries())
    }

    @Test fun ignoreChildrenCancelledOrSkippedDaysWithoutLosingCompletedHistory() {
        val past = series.copy(completedDates = listOf(key))
        val rows = listOf(series.copy(id = "none", dueDate = null), series.copy(id = "child", parentId = "a"),
            series.copy(id = "cancelled", completedDates = listOf("x:$key")), series.copy(id = "skip", exceptions = listOf(key)),
            series.copy(id = "ordinary", title = "아침"), past)
        assertEquals(listOf(past), dashboardShifts(rows, day))
        assertEquals(0.5, LeavePrefs.readLedger(listOf(dashboardShiftDraft(past, day, "주", "후병가")), day)
            .entries.single { it.day == day }.days, 0.0)
    }

    @Test fun rotationBeatsEarlierPlansManualOrderAndOverflowButOtherOrderStaysIntact() {
        val plans = listOf("낮잠", "독서", "산책", "야간").mapIndexed { index, name ->
            Task(id = "t$index", title = name, parentId = if (index == 3) "t0" else "")
        }
        val saved = CalendarPrefs.dayOrders[day]
        try {
            CalendarPrefs.updateDayOrder(day, plans.reversed().map { it.id } + series.id)
            for (code in listOf("주", "야", "비", "휴")) {
                val duty = series.copy(dayShifts = mapOf(key to code))
                val result = CalendarPrefs.applyDayOrder(day, plans + duty)
                assertEquals(listOf(duty) + plans.reversed(), result)
                assertEquals(duty, result.take(3).first())
            }
            val extra = series.copy(id = "extra", title = "당직")
            assertEquals(listOf(series, extra) + plans, CalendarPrefs.shiftsFirst(day, plans + extra + series))
        } finally {
            CalendarPrefs.updateDayOrder(day, saved)
        }
    }
}
