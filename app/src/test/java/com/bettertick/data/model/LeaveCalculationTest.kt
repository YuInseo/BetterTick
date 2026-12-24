package com.bettertick.data.model

import com.bettertick.ui.screens.tasks.LeavePeriod
import com.bettertick.ui.screens.tasks.LeavePrefs
import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import org.junit.Assert.*
import org.junit.Test

class LeaveCalculationTest {
    private fun day(value: String) = LocalDate.parse(value)
    private fun task(title: String, date: String, leave: String? = null): Task {
        val timestamp = Timestamp(Date.from(day(date).atStartOfDay(ZoneId.systemDefault()).toInstant()))
        return Task(title = title, dueDate = timestamp, createdAt = timestamp, updatedAt = timestamp,
            leaves = if (leave == null) emptyMap() else mapOf(date to leave))
    }

    @Test fun serviceYearQuotasAndUsageFollowTheAnniversary() {
        LeavePrefs.updateAutoJihyu(false)
        LeavePrefs.recount(emptyList())
        LeavePrefs.updateWorkStartDate(day("2025-09-10"))
        LeavePrefs.updatePeriod("연차", LeavePeriod.SERVICE_YEAR)
        LeavePrefs.updateQuota("연차", 10)
        LeavePrefs.updateServiceQuota("연차", 1, 12)
        LeavePrefs.updateServiceQuota("연차", 2, 15)
        LeavePrefs.updateYearQuota("연차", 2026, 99)
        LeavePrefs.recount(listOf(
            task("일근", "2025-09-09", "연차"),
            task("일근", "2026-01-01", "연차"),
            task("주간", "2026-09-09", "연차"),
            task("일근", "2026-09-10", "연차")
        ))
        assertEquals(10.0, LeavePrefs.remaining("연차", day("2026-09-09")) ?: Double.NaN, 0.0)
        assertEquals(14.0, LeavePrefs.remaining("연차", day("2026-09-10")) ?: Double.NaN, 0.0)
        assertEquals(0.0, LeavePrefs.used("연차", day("2025-09-09")), 0.0)
        assertNull(LeavePrefs.remaining("연차", day("2025-09-09")))
        LeavePrefs.updateServiceQuota("연차", 2, 0)
        assertEquals(-1.0, LeavePrefs.remaining("연차", day("2026-09-10")) ?: Double.NaN, 0.0)
        LeavePrefs.updateServiceQuota("연차", 2, null)
        assertEquals(9.0, LeavePrefs.remaining("연차", day("2026-09-10")) ?: Double.NaN, 0.0)
        LeavePrefs.updatePeriod("연차", LeavePeriod.YEAR)
        assertEquals(96.0, LeavePrefs.remaining("연차", day("2026-09-10")) ?: Double.NaN, 0.0)
        LeavePrefs.updatePeriod("연차", LeavePeriod.MONTH)
        assertEquals(97.0, LeavePrefs.remaining("연차", day("2026-09-10")) ?: Double.NaN, 0.0)
        LeavePrefs.updatePeriod("연차", LeavePeriod.NONE)
        assertEquals(6.0, LeavePrefs.remaining("연차", day("2026-09-10")) ?: Double.NaN, 0.0)
    }

    @Test fun nightLeavePreviewAndSavedBalanceUseTwoDays() {
        val date = day("2035-12-17")
        val previousEditing = LeavePrefs.editingId
        val workplace = LeavePrefs.addWorkplace("test", date.minusDays(2), date.plusDays(2))
        try {
            LeavePrefs.selectEditing(workplace.id)
            LeavePrefs.updateQuota("연차", 15)
            LeavePrefs.updateQuota("병가", 24)
            val start = Timestamp(Date.from(date.atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant()))
            val night = task("야간", date.toString()).copy(id = "night", dueDate = start, durationMinutes = 900)
            val annual = night.withLeaveToggled(date, "연차")
            LeavePrefs.recount(listOf(night))
            assertEquals(13.0, LeavePrefs.previewRemaining(date, night, annual)["연차"] ?: Double.NaN, 0.0)
            assertEquals(14.0, LeavePrefs.previewRemaining(date, night, annual.copy(durationMinutes = 240))["연차"] ?: Double.NaN, 0.0)
            assertEquals(15.0, LeavePrefs.remaining("연차", date) ?: Double.NaN, 0.0)

            LeavePrefs.recount(listOf(annual))
            assertEquals(13.0, LeavePrefs.remaining("연차", date) ?: Double.NaN, 0.0)
            assertEquals(2.0, LeavePrefs.history(workplace.id).single().used, 0.0)
            assertEquals(15.0, LeavePrefs.previewRemaining(date, annual, night)["연차"] ?: Double.NaN, 0.0)
            val switched = LeavePrefs.previewRemaining(date, annual, annual.withLeaveToggled(date, "병가"))
            assertEquals(15.0, switched["연차"] ?: Double.NaN, 0.0)
            assertEquals(22.0, switched["병가"] ?: Double.NaN, 0.0)

            val duplicate = annual.copy(id = "duplicate")
            LeavePrefs.recount(listOf(annual, duplicate))
            assertEquals(13.0, LeavePrefs.previewRemaining(date, annual, night)["연차"] ?: Double.NaN, 0.0)
        } finally {
            LeavePrefs.recount(emptyList())
            LeavePrefs.selectEditing(previousEditing)
            LeavePrefs.deleteWorkplace(workplace.id)
        }
    }

    @Test fun halfSickLeaveUsesFourHoursFromTheSameAllowance() {
        val date = day("2036-12-17")
        val next = date.plusDays(1)
        val previousEditing = LeavePrefs.editingId
        val workplace = LeavePrefs.addWorkplace("half leave test", date.minusDays(2), next.plusDays(2))
        try {
            LeavePrefs.selectEditing(workplace.id)
            LeavePrefs.updateQuota("병가", 10)
            val morning = task("주간", date.toString()).copy(id = "day")
            val start = Timestamp(Date.from(next.atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant()))
            val night = task("야간", next.toString()).copy(id = "night", dueDate = start, durationMinutes = 900)
            val firstHalf = morning.withLeaveToggled(date, "전병가")
            val secondHalf = night.withLeaveToggled(next, "후병가")
            assertEquals("전병가", firstHalf.leaveOn(date))
            assertEquals("후병가", secondHalf.leaveOn(next))
            assertEquals("전병가", morning.copy(title = "주간 (전병가)").leaveOn(date))

            LeavePrefs.recount(listOf(morning, night))
            val preview = LeavePrefs.previewRemaining(date, morning, firstHalf)
            for (type in listOf("병가", "전병가", "후병가")) {
                assertEquals(9.5, preview[type] ?: Double.NaN, 0.0)
            }
            val switched = firstHalf.withLeaveToggled(date, "후병가")
            assertEquals("후병가", switched.leaveOn(date))
            assertEquals(9.5, LeavePrefs.previewRemaining(date, morning, switched)["병가"] ?: Double.NaN, 0.0)

            LeavePrefs.recount(listOf(firstHalf, firstHalf.copy(id = "duplicate"), secondHalf))
            assertEquals(1.0, LeavePrefs.used("병가", next), 0.0)
            assertEquals(9.0, LeavePrefs.remaining("후병가", next) ?: Double.NaN, 0.0)
            assertEquals(1.0, LeavePrefs.history(workplace.id).single().used, 0.0)

            val cleared = secondHalf.withLeaveToggled(next, "후병가")
            assertNull(cleared.leaveOn(next))
            assertEquals(9.5, LeavePrefs.previewRemaining(next, secondHalf, cleared)["병가"] ?: Double.NaN, 0.0)

            LeavePrefs.recount(listOf(firstHalf, night.withLeaveToggled(next, "병가")))
            assertEquals(2.5, LeavePrefs.used("병가", next), 0.0)
            assertEquals("7.5일 남음", LeavePrefs.remainingLabel("전병가", next))
        } finally {
            LeavePrefs.recount(emptyList())
            LeavePrefs.selectEditing(previousEditing)
            LeavePrefs.deleteWorkplace(workplace.id)
        }
    }

    @Test fun halfAnnualLeaveUsesFourHoursFromAnnualAllowance() {
        val date = day("2037-12-17")
        val next = date.plusDays(1)
        val previousEditing = LeavePrefs.editingId
        val workplace = LeavePrefs.addWorkplace("half leave test", date.minusDays(2), next.plusDays(2))
        try {
            LeavePrefs.selectEditing(workplace.id)
            LeavePrefs.updateQuota("연차", 10)
            LeavePrefs.updateQuota("병가", 12)
            assertEquals(listOf("연차", "전반차", "후반차"), SELECTABLE_LEAVE_TYPES.takeLast(3))
            val morning = task("주간", date.toString()).copy(id = "day")
            val start = Timestamp(Date.from(next.atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant()))
            val night = task("야간", next.toString()).copy(id = "night", dueDate = start, durationMinutes = 900)
            val firstHalf = morning.withLeaveToggled(date, "전반차")
            val secondHalf = night.withLeaveToggled(next, "후반차")
            assertEquals("전반차", firstHalf.leaveOn(date))
            assertEquals("후반차", secondHalf.leaveOn(next))
            assertEquals("전반차", morning.copy(title = "주간 (전반차)").leaveOn(date))

            LeavePrefs.recount(listOf(morning, night))
            val preview = LeavePrefs.previewRemaining(date, morning, firstHalf)
            for (type in listOf("연차", "전반차", "후반차")) {
                assertEquals(9.5, preview[type] ?: Double.NaN, 0.0)
            }
            val switched = firstHalf.withLeaveToggled(date, "후반차")
            assertEquals("후반차", switched.leaveOn(date))
            assertEquals(9.5, LeavePrefs.previewRemaining(date, morning, switched)["연차"] ?: Double.NaN, 0.0)

            LeavePrefs.recount(listOf(firstHalf, firstHalf.copy(id = "duplicate"), secondHalf))
            assertEquals(1.0, LeavePrefs.used("연차", next), 0.0)
            assertEquals(0.0, LeavePrefs.used("병가", next), 0.0)
            assertEquals(12.0, LeavePrefs.remaining("병가", next) ?: Double.NaN, 0.0)
            assertEquals(9.0, LeavePrefs.remaining("후반차", next) ?: Double.NaN, 0.0)
            assertEquals(1.0, LeavePrefs.history(workplace.id).single().used, 0.0)

            val cleared = secondHalf.withLeaveToggled(next, "후반차")
            assertNull(cleared.leaveOn(next))
            assertEquals(9.5, LeavePrefs.previewRemaining(next, secondHalf, cleared)["연차"] ?: Double.NaN, 0.0)

            LeavePrefs.recount(listOf(firstHalf, night.withLeaveToggled(next, "연차")))
            assertEquals(2.5, LeavePrefs.used("연차", next), 0.0)
            assertEquals("7.5일 남음", LeavePrefs.remainingLabel("전반차", next))
            val fullNight = night.withLeaveToggled(next, "연차")
            assertEquals(9.0, LeavePrefs.previewRemaining(next, fullNight, secondHalf)["연차"] ?: Double.NaN, 0.0)
        } finally {
            LeavePrefs.recount(emptyList())
            LeavePrefs.selectEditing(previousEditing)
            LeavePrefs.deleteWorkplace(workplace.id)
        }
    }

    @Test fun dayDutyIsAWorkShiftAndEarnsItsOwnWeight() {
        val duty = task("일근", "2026-09-10")
        assertTrue(duty.isShiftTask())
        assertTrue(duty.isWorkShift())
        assertTrue(duty.isWorkOn(day("2026-09-10")))
        assertEquals(listOf(day("2026-09-10") to "일근"),
            redDaysWorked(listOf(duty), day("2026-09-10"), day("2026-09-10")) { true })
        assertTrue(redDaysWorked(listOf(duty.withLeaveToggled(day("2026-09-10"), "병가")),
            day("2026-09-10"), day("2026-09-10")) { true }.isEmpty())
        val switched = task("휴무", "2026-09-10").withDayShift(day("2026-09-10"), "일근")
        assertTrue(switched.isWorkOn(day("2026-09-10")))
        assertEquals("일근", switched.shiftTitleOn(day("2026-09-10")))
    }
}
