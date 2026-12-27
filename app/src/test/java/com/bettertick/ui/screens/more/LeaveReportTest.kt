package com.bettertick.ui.screens.more

import com.bettertick.data.model.Task
import com.bettertick.ui.screens.tasks.LeaveHistoryEntry
import com.bettertick.ui.screens.tasks.LeavePeriod
import com.bettertick.ui.screens.tasks.LeavePrefs
import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LeaveReportTest {
    private val start = LocalDate.of(2032, 2, 29)
    private val day = LocalDate.of(2033, 12, 12)

    private fun withWorkplace(block: () -> Unit) {
        val previous = LeavePrefs.editingId
        val workplace = LeavePrefs.addWorkplace("이전 근무지", start, null)
        try {
            LeavePrefs.selectEditing(workplace.id)
            block()
        } finally {
            LeavePrefs.deleteWorkplace(workplace.id)
            LeavePrefs.selectEditing(previous)
        }
    }

    private fun shift(date: LocalDate, title: String, hour: Int = 9) = Task(
        title = title,
        dueDate = Timestamp(Date.from(date.atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant()))
    )

    private fun LeaveReport.balance(type: String) = balances.single { it.type == type }

    @Test fun legacyAndRecurringHalfDaysKeepTheirLabelsWithoutChangingLiveBalances() = withWorkplace {
        LeavePrefs.updateQuota("병가", 12)
        LeavePrefs.updateQuota("연차", 15)
        val workplace = LeavePrefs.editing
        val liveUsage = LeavePrefs.usage.toMap()
        val liveRemaining = LeavePrefs.remaining("병가", day)
        val next = day.plusDays(1)
        val tasks = listOf(
            shift(day, "주간（전병가）"),
            shift(next, "주간 (전반차)"),
            shift(day.minusDays(3), "야간 (병가)", 18).copy(
                repeatRule = "DAILY", durationMinutes = 900,
                leaves = mapOf(day.toString() to "후병가", next.toString() to "후반차")
            ),
            shift(day, "주간 (전병가)").copy(id = "duplicate")
        )
        val ledger = LeavePrefs.readLedger(tasks, day)
        val report = leaveReport(workplace, day, YearMonth.from(day), ledger)
        val sick = report.balance("병가")
        assertEquals(mapOf("전병가" to 0.5, "후병가" to 0.5), sick.portions)
        assertEquals(11.0, sick.remaining)
        assertEquals(mapOf("전반차" to 0.5, "후반차" to 0.5), report.balance("연차").portions)
        assertEquals(14.0, report.balance("연차").remaining)
        assertEquals(listOf(next, day), report.history.map { it.firstDay })
        val history = report.history.single { it.type == "병가" }
        assertEquals(listOf(day), history.days)
        assertEquals(listOf("전병가", "후병가"), history.entries.map { it.type })
        val text = report.copyText(day)
        assertTrue(text.contains("14일 남음"))
        assertTrue(text.contains("$day · 전병가 0.5일\n"))
        assertTrue(text.contains("$next · 후반차 0.5일 (예정)"))
        assertTrue(!text.contains(workplace.name) && !text.contains("야간"))
        assertEquals(1.0, history.used, 0.0)
        assertEquals(LeavePrefs.countUsage(tasks), ledger.usage)
        assertEquals(liveUsage, LeavePrefs.usage)
        assertEquals(liveRemaining, LeavePrefs.remaining("병가", day))
        assertEquals(workplace, LeavePrefs.editing)
    }

    @Test fun dateOverridesBeatTitlesAndTheLongestWholeShiftSupersedesPortions() = withWorkplace {
        LeavePrefs.updateQuota("병가", 5)
        val next = day.plusDays(1)
        val tasks = listOf(
            shift(day, "주간 (전병가)"),
            shift(day, "주간 (병가)"),
            shift(day, "야간 (연차)", 18).copy(durationMinutes = 900, leaves = mapOf(day.toString() to "병가")),
            shift(next, "주간 (병가)").copy(leaves = mapOf(next.toString() to "", "bad-date" to "병가"))
        )
        val ledger = LeavePrefs.readLedger(tasks, day)
        val report = leaveReport(LeavePrefs.editing, day, YearMonth.from(day), ledger)
        assertEquals(listOf(LeaveHistoryEntry(day, "병가", 2.0)), report.history.single().entries)
        assertTrue(report.balance("병가").portions.isEmpty())
        assertEquals(3.0, report.balance("병가").remaining)
        assertEquals(0.0, report.balance("연차").used, 0.0)
    }

    @Test fun leapDayAnniversarySplitsHalfDayBreakdownsInsideTheSameMonth() = withWorkplace {
        LeavePrefs.updatePeriod("연차", LeavePeriod.SERVICE_YEAR)
        LeavePrefs.updateServiceQuota("연차", 1, 12)
        LeavePrefs.updateServiceQuota("연차", 2, 15)
        val anniversary = start.plusYears(1)
        val before = anniversary.minusDays(1)
        val ledger = LeavePrefs.readLedger(listOf(
            shift(before, "주간 (전반차)"), shift(anniversary, "주간 (후반차)")
        ), anniversary)
        val month = YearMonth.from(anniversary)
        val first = leaveReport(LeavePrefs.editing, before, month, ledger).balance("연차")
        val second = leaveReport(LeavePrefs.editing, anniversary, month, ledger).balance("연차")
        assertEquals("1년차", first.period)
        assertEquals(11.5, first.remaining)
        assertEquals(mapOf("전반차" to 0.5), first.portions)
        assertEquals("2년차", second.period)
        assertEquals(14.5, second.remaining)
        assertEquals(mapOf("후반차" to 0.5), second.portions)
    }

    @Test fun monthlyOverridesIncludeCarryAndDistinguishZeroFromAnUnsetQuota() = withWorkplace {
        val january = day.plusMonths(1)
        LeavePrefs.updateMonthTotal("특휴", day, 3)
        LeavePrefs.updateCarry("특휴", day, true)
        val tasks = listOf(shift(day, "주간 (특휴)"), shift(january, "주간 (특휴)"))
        val ledger = LeavePrefs.readLedger(tasks, january)
        fun report(date: LocalDate) = leaveReport(LeavePrefs.editing, day, YearMonth.from(date), ledger)
        assertNull(report(day.minusMonths(1)).balance("특휴").remaining)
        val carried = report(january).balance("특휴")
        assertEquals(2.0, carried.carried, 0.0)
        assertEquals(2.0, carried.total)
        assertEquals(1.0, carried.remaining)
        LeavePrefs.updateMonthTotal("특휴", january, 0)
        val adjusted = report(january)
        assertEquals(0.0, adjusted.balance("특휴").carried, 0.0)
        assertEquals(0.0, adjusted.balance("특휴").total)
        assertEquals(-1.0, adjusted.balance("특휴").remaining)
        assertEquals(listOf(0, 3), adjusted.history.map { it.allowance })
        assertEquals(2.0, report(day).balance("특휴").remaining)
    }

    @Test fun changingJobsMidMonthKeepsOldHistoryAndNeverBorrowsTheNewBalance() = withWorkplace {
        LeavePrefs.updateQuota("병가", 8)
        val old = LeavePrefs.editing
        val firstDay = day.plusDays(1)
        val next = LeavePrefs.addWorkplace("새 근무지", firstDay, null)
        try {
            LeavePrefs.selectEditing(next.id)
            LeavePrefs.updateQuota("병가", 20)
            val ledger = LeavePrefs.readLedger(listOf(
                shift(day, "주간 (병가)"), shift(firstDay, "주간 (후병가)")
            ), firstDay)
            val month = YearMonth.from(day)
            assertEquals(day, leaveReferenceDate(old, day.plusMonths(1)))
            val past = leaveReport(old, firstDay, month, ledger)
            val current = leaveReport(LeavePrefs.editing, day, month, ledger)
            assertEquals(day, past.day)
            assertEquals(7.0, past.balance("병가").remaining)
            assertEquals(listOf(day), past.history.single().days)
            assertEquals(firstDay, current.day)
            assertEquals(19.5, current.balance("병가").remaining)
            assertEquals(listOf(firstDay), current.history.single().days)
            val after = leaveReport(old, day, month.plusMonths(1), ledger)
            assertNull(after.day)
            assertTrue(after.balances.isEmpty())
            assertEquals(past.history, after.history)
        } finally {
            LeavePrefs.deleteWorkplace(next.id)
        }
    }
}
