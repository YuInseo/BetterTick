package com.bettertick.data.model

import com.bettertick.ui.screens.tasks.LeavePeriod
import com.bettertick.ui.screens.tasks.LeavePrefs
import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkplaceLeaveTest {
    private fun day(value: String) = LocalDate.parse(value)
    private fun sickDay(date: String): Task {
        val ts = Timestamp(Date.from(day(date).atStartOfDay(ZoneId.systemDefault()).toInstant()))
        return Task(title = "주간", dueDate = ts, createdAt = ts, updatedAt = ts, leaves = mapOf(date to "병가"))
    }

    private fun withWorkplace(block: () -> Unit) {
        val oldId = LeavePrefs.editingId
        val workplace = LeavePrefs.addWorkplace("이월 테스트", day("2032-02-29"), day("2038-12-31"))
        try {
            LeavePrefs.selectEditing(workplace.id)
            LeavePrefs.recount(emptyList())
            block()
        } finally {
            LeavePrefs.deleteWorkplace(workplace.id)
            LeavePrefs.selectEditing(oldId)
            LeavePrefs.recount(emptyList())
        }
    }

    @Test fun onlyPositiveUnusedDaysRollForwardStartingWithTheChosenPeriod() = withWorkplace {
        val dec = day("2033-12-31")
        val jan = day("2034-01-01")
        val half = sickDay("2033-03-01").copy(id = "half", leaves = mapOf("2033-03-01" to "후병가"))
        LeavePrefs.updateQuota("병가", 5)
        LeavePrefs.updateQuota("연차", 15)
        LeavePrefs.recount(listOf(half))
        assertEquals(false, LeavePrefs.carryEnabled("병가", dec))
        assertEquals(5.0, LeavePrefs.remaining("병가", jan))
        LeavePrefs.updateCarry("병가", dec, true)
        assertEquals(4.5, LeavePrefs.remaining("병가", dec))
        assertEquals(9.5, LeavePrefs.remaining("전병가", jan))
        assertEquals(14.5, LeavePrefs.remaining("병가", jan.plusYears(1)))
        assertEquals(15.0, LeavePrefs.remaining("연차", jan))
        assertEquals(10.0, LeavePrefs.previewRemaining(jan, half, half.copy(leaves = emptyMap()))["병가"])
        LeavePrefs.updateCarry("병가", jan, false)
        assertEquals(9.5, LeavePrefs.remaining("병가", jan))
        assertEquals(5.0, LeavePrefs.remaining("병가", jan.plusYears(1)))
        LeavePrefs.updateCarry("병가", jan, true)
        assertEquals(14.5, LeavePrefs.remaining("병가", jan.plusYears(1)))
        LeavePrefs.updateMonthTotal("병가", dec, 0)
        assertEquals(-0.5, LeavePrefs.remaining("병가", dec))
        assertEquals(5.0, LeavePrefs.remaining("병가", jan))
    }

    @Test fun monthlyCarryUsesManualTotalsExactlyAndDoesNotMixWorkplaces() = withWorkplace {
        val dec = day("2033-12-31")
        val jan = day("2034-01-01")
        LeavePrefs.updateMonthTotal("특휴", dec, 3)
        LeavePrefs.updateCarry("특휴", dec, true)
        assertEquals(3.0, LeavePrefs.remaining("특휴", jan))
        LeavePrefs.updateMonthTotal("특휴", jan, 1)
        assertEquals(1.0, LeavePrefs.remaining("특휴", jan.plusDays(4)))
        assertEquals(1.0, LeavePrefs.remaining("특휴", jan.plusMonths(1)))
        LeavePrefs.updateMonthTotal("특휴", jan, null)
        assertEquals(3.0, LeavePrefs.remaining("특휴", jan.plusMonths(1)))
        val next = LeavePrefs.addWorkplace("다음 회사", jan, null)
        try {
            assertEquals(false, LeavePrefs.carryEnabled("특휴", jan))
            assertNull(LeavePrefs.remaining("특휴", jan))
            LeavePrefs.updateCarry("특휴", jan, true)
            assertNull(LeavePrefs.remaining("특휴", jan.plusMonths(1)))
        } finally { LeavePrefs.deleteWorkplace(next.id) }
    }

    @Test fun serviceYearCarryRespectsLeapDayAnniversariesAndNoReset() = withWorkplace {
        val start = day("2032-02-29")
        LeavePrefs.updatePeriod("연차", LeavePeriod.SERVICE_YEAR)
        LeavePrefs.updateQuota("연차", 15)
        LeavePrefs.updateServiceQuota("연차", 2, 16)
        LeavePrefs.updateCarry("연차", start, true)
        assertEquals(15.0, LeavePrefs.remaining("연차", day("2033-02-27")))
        assertEquals(31.0, LeavePrefs.remaining("연차", day("2033-02-28")))
        assertEquals(61.0, LeavePrefs.remaining("연차", day("2036-02-28")))
        assertEquals(76.0, LeavePrefs.remaining("연차", day("2036-02-29")))
        LeavePrefs.updatePeriod("연차", LeavePeriod.NONE)
        assertNull(LeavePrefs.carryEnabled("연차", start))
        assertEquals(15.0, LeavePrefs.remaining("연차", day("2036-02-29")))
    }

    @Test fun eachDayCountsTowardTheWorkplaceItFallsIn() {
        // Earlier workplaces (e.g. the migrated '내 회사', still 재직 중) end
        // before 2030 for this test, so 2030 is only A and B.
        val before = LeavePrefs.workplaces.toList()
        before.forEach { LeavePrefs.updateWorkplaceDates(it.id, it.start, day("2029-12-31")) }
        val a = LeavePrefs.addWorkplace("A회사", day("2030-01-01"), day("2030-06-30"))
        val b = LeavePrefs.addWorkplace("B회사", day("2030-07-01"), null)
        try {
            assertTrue(a.id != b.id)
            LeavePrefs.selectEditing(a.id)
            LeavePrefs.updatePeriod("병가", LeavePeriod.YEAR)
            LeavePrefs.updateQuota("병가", 5)
            LeavePrefs.selectEditing(b.id)
            LeavePrefs.updatePeriod("병가", LeavePeriod.YEAR)
            LeavePrefs.updateQuota("병가", 10)
            LeavePrefs.recount(listOf(sickDay("2030-03-02"), sickDay("2030-03-03"), sickDay("2030-08-01")))

            assertEquals(a.id, LeavePrefs.workplaceOn(day("2030-03-02"))?.id)
            assertEquals(b.id, LeavePrefs.workplaceOn(day("2030-12-31"))?.id)
            // Same calendar year, but each company keeps its own count and allowance.
            assertEquals(3.0, LeavePrefs.remaining("병가", day("2030-03-02")) ?: Double.NaN, 0.0)
            assertEquals(9.0, LeavePrefs.remaining("병가", day("2030-08-01")) ?: Double.NaN, 0.0)

            val historyA = LeavePrefs.history(a.id)
            assertEquals(1, historyA.size)
            assertEquals("2030년", historyA[0].label)
            assertEquals(2.0, historyA[0].used, 0.0)
            assertEquals(5, historyA[0].allowance)
            assertEquals(listOf(day("2030-03-02"), day("2030-03-03")), historyA[0].days)
            assertEquals(1.0, LeavePrefs.history(b.id).single().used, 0.0)

            // A gap between jobs belongs to no workplace.
            LeavePrefs.updateWorkplaceDates(a.id, day("2030-01-01"), day("2030-05-31"))
            assertNull(LeavePrefs.workplaceOn(day("2030-06-15")))
            assertNull(LeavePrefs.remaining("병가", day("2030-06-15")))
        } finally {
            LeavePrefs.deleteWorkplace(a.id)
            LeavePrefs.deleteWorkplace(b.id)
            before.forEach { LeavePrefs.updateWorkplaceDates(it.id, it.start, it.end) }
            LeavePrefs.selectEditing(LeavePrefs.workplaces.first().id)
            LeavePrefs.recount(emptyList())
        }
    }

    @Test fun typedInMonthTotalReplacesTheRuleForThatMonthOnly() {
        val before = LeavePrefs.workplaces.toList()
        before.forEach { LeavePrefs.updateWorkplaceDates(it.id, it.start, day("2030-12-31")) }
        val c = LeavePrefs.addWorkplace("C회사", day("2031-01-01"), null)
        try {
            LeavePrefs.selectEditing(c.id)
            LeavePrefs.updatePeriod("병가", LeavePeriod.MONTH)
            LeavePrefs.updateQuota("병가", 5)
            LeavePrefs.recount(listOf(sickDay("2031-03-10")))
            assertEquals(4.0, LeavePrefs.remaining("병가", day("2031-03-01")) ?: Double.NaN, 0.0)

            LeavePrefs.updateMonthTotal("병가", day("2031-03-15"), 1)
            assertEquals(1, LeavePrefs.monthTotal("병가", day("2031-03-01")))
            assertEquals(1, LeavePrefs.quota("병가", day("2031-03-01")))
            assertEquals(0.0, LeavePrefs.remaining("병가", day("2031-03-01")) ?: Double.NaN, 0.0)
            // Other months keep the rule.
            assertEquals(5.0, LeavePrefs.remaining("병가", day("2031-04-01")) ?: Double.NaN, 0.0)
            // 0 typed in is still an allowance (→ 1일 초과).
            LeavePrefs.updateMonthTotal("병가", day("2031-03-15"), 0)
            assertEquals(-1.0, LeavePrefs.remaining("병가", day("2031-03-01")) ?: Double.NaN, 0.0)

            LeavePrefs.updateMonthTotal("병가", day("2031-03-15"), null)
            assertNull(LeavePrefs.monthTotal("병가", day("2031-03-01")))
            assertEquals(4.0, LeavePrefs.remaining("병가", day("2031-03-01")) ?: Double.NaN, 0.0)
        } finally {
            LeavePrefs.deleteWorkplace(c.id)
            before.forEach { LeavePrefs.updateWorkplaceDates(it.id, it.start, it.end) }
            LeavePrefs.selectEditing(LeavePrefs.workplaces.first().id)
            LeavePrefs.recount(emptyList())
        }
    }

    @Test fun typedInTotalWorksForYearlyKindsToo() {
        val before = LeavePrefs.workplaces.toList()
        before.forEach { LeavePrefs.updateWorkplaceDates(it.id, it.start, day("2031-12-31")) }
        val d = LeavePrefs.addWorkplace("D회사", day("2032-01-01"), null)
        try {
            LeavePrefs.selectEditing(d.id)
            LeavePrefs.updatePeriod("병가", LeavePeriod.YEAR)
            LeavePrefs.updateQuota("병가", 30)
            LeavePrefs.recount(listOf(sickDay("2032-03-10"), sickDay("2032-08-01")))
            assertEquals(28.0, LeavePrefs.remaining("병가", day("2032-05-01")) ?: Double.NaN, 0.0)
            assertTrue(LeavePrefs.allowsMonthTotal("병가", day("2032-05-01")))

            // Typed in once for the year — every day of 2032 sees it, 2033 doesn't.
            LeavePrefs.updateMonthTotal("병가", day("2032-05-01"), 10)
            assertEquals(10, LeavePrefs.monthTotal("병가", day("2032-11-30")))
            assertEquals(8.0, LeavePrefs.remaining("병가", day("2032-01-15")) ?: Double.NaN, 0.0)
            assertNull(LeavePrefs.monthTotal("병가", day("2033-01-01")))
            assertEquals(30.0, LeavePrefs.remaining("병가", day("2033-01-01")) ?: Double.NaN, 0.0)

            LeavePrefs.updateMonthTotal("병가", day("2032-05-01"), null)
            assertEquals(28.0, LeavePrefs.remaining("병가", day("2032-05-01")) ?: Double.NaN, 0.0)
        } finally {
            LeavePrefs.deleteWorkplace(d.id)
            before.forEach { LeavePrefs.updateWorkplaceDates(it.id, it.start, it.end) }
            LeavePrefs.selectEditing(LeavePrefs.workplaces.first().id)
            LeavePrefs.recount(emptyList())
        }
    }
}
