package com.bettertick.ui.screens.custom

import com.bettertick.data.model.Task
import com.bettertick.data.model.occursOn
import com.bettertick.ui.screens.more.WorkplaceRotationPlan
import com.bettertick.ui.screens.tasks.Workplace
import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardPeriodTest {
    private val start = LocalDate.of(2027, 12, 31)
    private val workplace = Workplace("a", "첫 회사", start)
    private val jobs = listOf(workplace)
    private val pattern = listOf("주", "야", "비", "휴")

    private fun shift(day: LocalDate) = Task(
        id = "existing", title = "야간",
        dueDate = Timestamp(Date.from(day.atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant()))
    )

    @Test fun singleDayIsInclusiveAndDoesNotGenerateTheRestOfTheCycle() {
        val single = listOf(workplace.copy(end = start))
        assertNull(dashboardPeriodError(single, start, start))
        val plan = planDashboardPeriod(single, emptyList(), start, pattern, start) as WorkplaceRotationPlan.Ready
        val shift = plan.tasks.single()
        assertEquals("주간", shift.title)
        assertTrue(shift.occursOn(start))
        assertFalse(shift.occursOn(start.plusDays(1)))
    }

    @Test fun invalidOrderUncoveredDatesAndEmploymentGapsAreRejected() {
        val after = Workplace("b", "두 번째 회사", start.plusDays(4))
        val gap = listOf(workplace.copy(end = start), after)
        assertNotNull(dashboardPeriodError(jobs, start.plusDays(1), start))
        assertNotNull(dashboardPeriodError(emptyList(), start, start))
        assertNotNull(dashboardPeriodError(jobs, start.minusDays(1), start))
        assertNotNull(dashboardPeriodError(gap, start.plusDays(1), start.plusDays(2)))
        assertTrue(dashboardPeriodError(gap, start, start.plusDays(1))!!.contains(start.toString()))
        assertTrue(planDashboardPeriod(gap, emptyList(), start, pattern, after.start!!) is WorkplaceRotationPlan.Blocked)
    }

    @Test fun aTemporaryJobBetweenMatchingEndpointsBlocksTheWholeRangeInsteadOfClipping() {
        val last = start.plusDays(3)
        val temporary = Workplace("temp", "파견", last.plusDays(1), last.plusDays(2))
        val workplaces = listOf(temporary, workplace)
        val end = last.plusDays(3)
        assertNull(dashboardPeriodError(workplaces, start, last))
        assertNull(dashboardPeriodError(workplaces, temporary.start!!, temporary.end!!))
        assertNull(dashboardPeriodError(workplaces, end, end.plusDays(1)))
        for (invalidEnd in listOf(last.plusDays(1), end)) {
            val error = requireNotNull(dashboardPeriodError(workplaces, start, invalidEnd))
            assertTrue(error.contains(last.toString()))
            val plan = planDashboardPeriod(workplaces, emptyList(), start, pattern, invalidEnd)
            assertEquals(WorkplaceRotationPlan.Blocked(error), plan)
        }
    }

    @Test fun yearChangeAndLeapDayKeepTheExactEndAndPreserveManualShifts() {
        val leapDay = LocalDate.of(2028, 2, 29)
        val manual = shift(start.plusDays(1)).copy(
            notes = "직접 입력", leaves = mapOf(start.plusDays(1).toString() to "전병가")
        )
        val plan = planDashboardPeriod(jobs, listOf(manual), start, pattern, leapDay) as WorkplaceRotationPlan.Ready
        assertTrue(plan.tasks.all { it.id.isEmpty() && it.repeatEnd == "DATE:$leapDay" && it.leaves.isEmpty() })
        assertTrue(plan.tasks.none { it.occursOn(start.plusDays(1)) })
        assertEquals("비번", plan.tasks.single { it.occursOn(start.plusDays(2)) }.title)
        assertEquals("주간", plan.tasks.single { it.occursOn(leapDay) }.title)
        assertTrue(plan.tasks.none { it.occursOn(leapDay.plusDays(1)) })
        assertEquals("전병가", manual.leaves[start.plusDays(1).toString()])
    }

    @Test fun conflictsOnTheLastDayAndEmptyPatternsUseExistingRotationSafeguards() {
        val end = start.plusDays(2)
        val active = shift(end).copy(repeatRule = "DAILY")
        fun plan(tasks: List<Task>, kinds: List<String> = pattern) =
            planDashboardPeriod(jobs, tasks, start, kinds, end)
        assertTrue(plan(listOf(active)) is WorkplaceRotationPlan.Blocked)
        assertTrue(plan(listOf(active.copy(exceptions = listOf(end.toString())))) is WorkplaceRotationPlan.Ready)
        assertTrue(plan(emptyList(), listOf("")) is WorkplaceRotationPlan.Blocked)
        assertTrue(planDashboardPeriod(jobs, listOf(shift(start)), start, pattern, start) is WorkplaceRotationPlan.Blocked)
    }
}
