package com.bettertick.ui.screens.more

import com.bettertick.data.model.Task
import com.bettertick.data.model.abandonedOn
import com.bettertick.data.model.buildShiftTasks
import com.bettertick.data.model.isShiftTask
import com.bettertick.data.model.occursOn
import com.bettertick.data.model.shiftKind

import com.bettertick.data.model.shiftKindName
import com.bettertick.ui.screens.tasks.Workplace
import com.bettertick.util.DateUtils.toLocalDate
import java.time.LocalDate
import java.time.YearMonth

internal val workplaceRotationKinds = setOf("주", "야", "비", "휴", "일근", "당직")

/** Unlike leave accounting, never attribute dates before the first workplace started. */
internal fun workplaceForSchedule(workplaces: List<Workplace>, day: LocalDate): Workplace? =
    workplaces.filter { it.covers(day) }.maxByOrNull { it.start ?: LocalDate.MIN }

internal fun workplaceScheduleEnd(workplace: Workplace, workplaces: List<Workplace>, start: LocalDate): LocalDate? =
    listOfNotNull(workplace.end, workplaces.asSequence().filter { it.id != workplace.id }
        .mapNotNull { it.start }.filter { it.isAfter(start) }.minOrNull()?.minusDays(1)).minOrNull()

internal data class WorkplaceScheduleDay(val date: LocalDate, val shifts: List<Task>)

internal fun workplaceScheduleDays(
    workplace: Workplace, workplaces: List<Workplace>, month: YearMonth, tasks: List<Task>
): List<WorkplaceScheduleDay> {
    val shifts = tasks.filter { it.parentId.isBlank() && it.isShiftTask() }
    return (1..month.lengthOfMonth()).mapNotNull { day ->
        val date = month.atDay(day)
        if (workplaceForSchedule(workplaces, date)?.id != workplace.id) return@mapNotNull null
        val onDate = shifts.filter { it.occursOn(date) && !it.abandonedOn(date) }
            .sortedBy { it.dueDate?.toDate()?.time }
        if (onDate.isEmpty()) null else WorkplaceScheduleDay(date, onDate)
    }
}

internal sealed interface WorkplaceRotationPlan {
    data class Ready(val tasks: List<Task>) : WorkplaceRotationPlan
    data class Blocked(val message: String) : WorkplaceRotationPlan
}

internal fun planWorkplaceRotation(
    id: String, workplaces: List<Workplace>, tasks: List<Task>,
    start: LocalDate, pattern: List<String>, requestedEnd: LocalDate?
): WorkplaceRotationPlan {
    val workplace = workplaceForSchedule(workplaces, start)
    if (workplace == null || workplace.id != id) return WorkplaceRotationPlan.Blocked("이 회사의 근무 기간 안에서 시작일을 골라주세요.")
    val end = listOfNotNull(requestedEnd, workplaceScheduleEnd(workplace, workplaces, start)).minOrNull()
    if (end?.isBefore(start) == true) return WorkplaceRotationPlan.Blocked("종료일은 시작일보다 빠를 수 없어요.")
    val kinds = pattern.map(::shiftKind)
    if (kinds.size !in 1..31 || kinds.none { it in workplaceRotationKinds } ||
        kinds.any { it.isNotBlank() && it !in workplaceRotationKinds }) {
        return WorkplaceRotationPlan.Blocked("주·야·비·휴 같은 근무 종류를 한 칸 이상 선택해주세요.")
    }
    val existing = tasks.filter { it.parentId.isBlank() && it.isShiftTask() && !it.isAbandoned }
    // Never edit, end, or delete another series just because its title looks like a shift.
    // An open or count-limited series is treated conservatively; it may still reach this range.
    if (existing.any { task ->
        val first = task.dueDate?.toLocalDate() ?: return@any false
        if (task.repeatRule.isNullOrBlank() || end?.isBefore(first) == true) return@any false
        val last = task.repeatEnd?.takeIf { it.startsWith("DATE:") }
            ?.removePrefix("DATE:")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        last?.isBefore(start) != true
    }) return WorkplaceRotationPlan.Blocked("겹칠 수 있는 반복 근무가 있어요. 기존 일정은 그대로 뒀어요. 종료 이후 날짜를 골라주세요.")

    val names = kinds.map { if (it.isBlank()) "" else shiftKindName(it) }
    val manual = existing.filter { it.repeatRule.isNullOrBlank() && it.dueDate != null }
        .groupBy { it.dueDate!!.toLocalDate() }
    // New series come only from the selected date and pattern, never a title-matched task.
    val created = buildShiftTasks(start, names, start, end, emptyMap(), emptyMap()).mapIndexed { index, task ->
        task.copy(
            sortOrder = System.currentTimeMillis() + index,
            exceptions = manual.keys.filter(task::occursOn).sorted().map(LocalDate::toString)
        )
    }
    return if (created.isEmpty()) WorkplaceRotationPlan.Blocked("선택한 기간에 등록할 근무가 없어요.")
    else WorkplaceRotationPlan.Ready(created)
}
