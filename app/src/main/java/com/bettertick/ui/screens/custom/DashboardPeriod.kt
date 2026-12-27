package com.bettertick.ui.screens.custom

import com.bettertick.data.model.Task
import com.bettertick.ui.screens.more.WorkplaceRotationPlan
import com.bettertick.ui.screens.more.planWorkplaceRotation
import com.bettertick.ui.screens.more.workplaceForSchedule
import com.bettertick.ui.screens.more.workplaceScheduleEnd
import com.bettertick.ui.screens.tasks.Workplace
import java.time.LocalDate

/** A temporary workplace can interrupt the range even when both endpoints belong to the same job. */
internal fun dashboardPeriodError(workplaces: List<Workplace>, start: LocalDate, end: LocalDate): String? {
    if (end < start) return "종료일은 시작일보다 빠를 수 없어요."
    val workplace = workplaceForSchedule(workplaces, start)
        ?: return "시작일에 해당하는 근무지가 없어요. 근무지의 근무 기간을 확인해 주세요."
    val last = workplaceScheduleEnd(workplace, workplaces, start)
    if (last != null && end > last) {
        return "${workplace.name}의 근무는 ${last}까지 연속으로 등록할 수 있어요. 종료일을 조정해 주세요."
    }
    if (workplaceForSchedule(workplaces, end) != workplace) return "같은 근무지 안에서 종료일을 선택해 주세요."
    return null
}

/** Validate the explicitly selected end before the shared planner can shorten the range. */
internal fun planDashboardPeriod(
    workplaces: List<Workplace>, tasks: List<Task>, start: LocalDate, pattern: List<String>, end: LocalDate
): WorkplaceRotationPlan {
    dashboardPeriodError(workplaces, start, end)?.let { return WorkplaceRotationPlan.Blocked(it) }
    val workplace = checkNotNull(workplaceForSchedule(workplaces, start))
    return planWorkplaceRotation(workplace.id, workplaces, tasks, start, pattern, end)
}
