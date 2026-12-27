package com.bettertick.ui.screens.more

import com.bettertick.data.model.Task
import com.bettertick.data.model.occursOn
import com.bettertick.data.model.shiftKindOn
import com.bettertick.ui.screens.tasks.Workplace
import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Date
import org.junit.Assert.*
import org.junit.Test

class WorkplaceScheduleTest {
    private val start = LocalDate.of(2026, 12, 20)
    private val first = Workplace("a", "달빛 출판사", start)
    private val second = Workplace("b", "다음 회사", start.plusDays(9))
    private val workplaces = listOf(first, second)

    private fun shift(title: String, day: LocalDate) = Task(title = title,
        dueDate = Timestamp(Date.from(day.atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant())))

    @Test fun savedRotationStopsBeforeTheNextCompanyAndPreservesManualDays() {
        val manual = shift("야간", start.plusDays(1)).copy(durationMinutes = 900,
            notes = "기존 메모", reminders = listOf(10), leaves = mapOf(start.plusDays(1).toString() to "병가"))
        val ordinary = shift("약속", start.plusDays(2))
        val generated = (planWorkplaceRotation(first.id, workplaces, listOf(manual, ordinary),
            start, listOf("주", "야", "비", "휴"), null) as WorkplaceRotationPlan.Ready).tasks
        assertEquals(listOf("주간", "야간", "비번", "휴무"), generated.map { it.title })
        assertTrue(generated.all { it.repeatEnd == "DATE:${start.plusDays(8)}" && it.id.isEmpty() })
        assertFalse(generated.any { it.occursOn(second.start!!) })
        assertFalse(generated.any { it.occursOn(start.plusDays(1)) })
        assertTrue(generated.any { it.occursOn(start.plusDays(2)) })
        val night = generated.first { it.title == "야간" }
        assertEquals(Task().durationMinutes, night.durationMinutes)
        assertEquals(start.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant(), night.dueDate!!.toDate().toInstant())
        assertTrue(night.notes.isEmpty() && night.reminders.isEmpty() && night.leaves.isEmpty())
        assertTrue(planWorkplaceRotation(first.id, workplaces, generated, start,
            listOf("주", "야", "비", "휴"), null) is WorkplaceRotationPlan.Blocked)
        assertTrue(planWorkplaceRotation(second.id, workplaces, emptyList(), start,
            listOf("주"), null) is WorkplaceRotationPlan.Blocked)
    }

    @Test fun monthShowsOnlyTheChosenWorkplaceAndHonorsShiftOverridesAndSkips() {
        val moved = shift("야간", start).copy(repeatRule = "CUSTOM|ByDueDate|4|Day||",
            exceptions = listOf(start.plusDays(4).toString()), dayShifts = mapOf(start.toString() to "주"))
        val fixtures = listOf(moved, shift("운동", start.plusDays(1)),
            shift("비번", start.minusDays(1)), shift("휴무", second.start!!), shift("비번", start.plusDays(2)).copy(isAbandoned = true))
        val month = YearMonth.from(start)
        val rows = workplaceScheduleDays(first, workplaces, month, fixtures)
        assertEquals(listOf(start, start.plusDays(8)), rows.map { it.date })
        assertEquals("주", rows.first().shifts.single().shiftKindOn(start))
        assertEquals(listOf(second.start), workplaceScheduleDays(second, workplaces, month, fixtures).map { it.date })
    }
}
