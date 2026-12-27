package com.bettertick.ui.screens.more

import com.bettertick.data.model.LEAVE_TYPES
import com.bettertick.data.model.Task
import com.bettertick.data.model.WORK_SHIFT_KINDS
import com.bettertick.data.model.abandonedOn
import com.bettertick.data.model.buildShiftTasks
import com.bettertick.data.model.isShiftTask
import com.bettertick.data.model.recordedLeaveOn
import com.bettertick.data.model.occursOn
import com.bettertick.data.model.shiftKind
import com.bettertick.data.model.shiftKindName
import com.bettertick.data.model.shiftLabelOn
import com.bettertick.ui.screens.tasks.Workplace
import com.bettertick.util.DateUtils.toLocalDate
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

internal val workplaceRotationKinds = setOf("주", "야", "비", "휴", "일근", "당직")
private val restShiftKinds = setOf("비", "휴")

/** Unlike leave accounting, never attribute dates before the first workplace started. */
internal fun workplaceForSchedule(workplaces: List<Workplace>, day: LocalDate): Workplace? =
    workplaces.filter { it.covers(day) }.maxByOrNull { it.start ?: LocalDate.MIN }

internal fun workplaceScheduleEnd(workplace: Workplace, workplaces: List<Workplace>, start: LocalDate): LocalDate? =
    listOfNotNull(workplace.end, workplaces.asSequence().filter { it.id != workplace.id }
        .mapNotNull { it.start }.filter { it.isAfter(start) }.minOrNull()?.minusDays(1)).minOrNull()

/** A previous employer may have no explicit end even after the next job has started. */
internal fun rosterReferenceDay(workplace: Workplace, workplaces: List<Workplace>, today: LocalDate): LocalDate {
    val first = workplace.start ?: LocalDate.MIN
    val reference = today.coerceAtLeast(first).coerceAtMost(workplace.end ?: LocalDate.MAX)
    if (workplaceForSchedule(workplaces, reference)?.id == workplace.id) return reference
    // Look at employment boundaries, not every day since the user's first job.
    return workplaces.asSequence().mapNotNull { it.start }
        .filter { it > first && it <= reference }
        .map { it.minusDays(1) }
        .filter { workplaceForSchedule(workplaces, it)?.id == workplace.id }
        .maxOrNull() ?: reference
}

internal data class WorkplaceScheduleDay(val date: LocalDate, val shifts: List<Task>)

private fun shiftsOn(shifts: List<Task>, date: LocalDate): List<Task> =
    shifts.filter { it.occursOn(date) && !it.abandonedOn(date) }
        .sortedBy { it.dueDate?.toDate()?.toInstant()?.atZone(ZoneId.systemDefault())?.toLocalTime() }

internal data class UpcomingRoster(val work: RosterDay? = null, val rest: RosterDay? = null)

/** Search only this employer's dates, from tomorrow through the next 90 days. */
internal fun upcomingRoster(
    workplace: Workplace, workplaces: List<Workplace>, today: LocalDate, tasks: List<Task>
): UpcomingRoster {
    val dates = (1L..90L).map(today::plusDays).filter { workplaceForSchedule(workplaces, it)?.id == workplace.id }
    if (dates.isEmpty()) return UpcomingRoster()

    // Index one-offs once. Only live series need recurrence checks on every candidate date.
    val oneOffs = mutableMapOf<LocalDate, MutableList<Task>>()
    val recurring = mutableListOf<Task>()
    for (task in tasks) {
        if (task.parentId.isNotBlank()) continue
        val first = task.dueDate?.toLocalDate() ?: continue
        if (first > dates.last()) continue
        if (task.repeatRule.isNullOrBlank()) {
            if (first >= dates.first() && task.isShiftTask()) oneOffs.getOrPut(first) { mutableListOf() }.add(task)
        } else if (task.isShiftTask()) {
            if (task.repeatUntil()?.isBefore(dates.first()) == true) continue
            // A COUNT check scans the series from its origin. If even the earliest
            // non-skipped match exceeds the cap, avoid repeating that scan for 90 days.
            if (task.repeatEnd?.startsWith("COUNT:") == true) {
                val uncapped = task.copy(repeatEnd = null)
                val next = dates.firstOrNull(uncapped::occursOn) ?: continue
                if (!task.occursOn(next)) continue
            }
            recurring.add(task)
        }
    }

    var work: RosterDay? = null
    var rest: RosterDay? = null
    for (date in dates) {
        val candidates = oneOffs[date]?.let { recurring + it } ?: recurring
        if (candidates.isEmpty()) continue
        val shifts = shiftsOn(candidates, date)
        val working = shifts.filter { it.rosterKind(date) in WORK_SHIFT_KINDS && it.recordedLeaveOn(date) !in LEAVE_TYPES }
        if (working.isNotEmpty()) {
            if (work == null) work = WorkplaceScheduleDay(date, working).toRosterDay()
        } else if (rest == null) {
            // A blank day or a leave record alone is not a scheduled day off.
            val off = shifts.filter { it.rosterKind(date) in restShiftKinds }
            if (off.isNotEmpty()) rest = WorkplaceScheduleDay(date, off).toRosterDay()
        }
        if (work != null && rest != null) break
    }
    return UpcomingRoster(work, rest)
}

private fun Task.repeatUntil(): LocalDate? = repeatEnd?.takeIf { it.startsWith("DATE:") }
    ?.removePrefix("DATE:")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

internal fun currentRosterSummary(
    workplace: Workplace, workplaces: List<Workplace>, today: LocalDate, tasks: List<Task>
): String {
    val shifts = tasks.filter { it.parentId.isBlank() && it.isShiftTask() }
    return listOf(today, today.plusDays(1)).mapNotNull { date ->
        if (workplaceForSchedule(workplaces, date)?.id != workplace.id) return@mapNotNull null
        val kinds = shiftsOn(shifts, date).map { it.rosterKind(date) }.distinct()
        val label = kinds.joinToString("·", transform = ::shiftKindName).ifEmpty { "일정 없음" }
        if (date == today) "오늘 $label" else "내일 $label"
    }.joinToString("  /  ")
}

internal fun workplaceScheduleDays(
    workplace: Workplace, workplaces: List<Workplace>, month: YearMonth, tasks: List<Task>
): List<WorkplaceScheduleDay> {
    val shifts = tasks.filter { it.parentId.isBlank() && it.isShiftTask() }
    return (1..month.lengthOfMonth()).mapNotNull { day ->
        val date = month.atDay(day)
        if (workplaceForSchedule(workplaces, date)?.id != workplace.id) return@mapNotNull null
        val onDate = shiftsOn(shifts, date)
        if (onDate.isEmpty()) null else WorkplaceScheduleDay(date, onDate)
    }
}

internal sealed interface WorkplaceRotationPlan {
    data class Ready(val tasks: List<Task>) : WorkplaceRotationPlan
    data class Blocked(val message: String) : WorkplaceRotationPlan
}

internal fun manualShiftDays(tasks: List<Task>): Set<LocalDate> =
    tasks.asSequence()
        .filter { it.parentId.isBlank() && it.repeatRule.isNullOrBlank() && !it.isAbandoned && it.isShiftTask() }
        .mapNotNull { it.dueDate?.toLocalDate() }
        .toSet()

// A single pass covers the presets and a leap year cycle. If we cannot prove that
// the dates are disjoint within this bound, keep the existing series protected.
private const val MAX_OVERLAP_DAYS = 1461

private fun Task.mayOverlapRotation(
    start: LocalDate, end: LocalDate?, pattern: List<String>, manual: Set<LocalDate>
): Boolean {
    val rule = repeatRule?.takeIf { it.isNotBlank() } ?: return false
    if (parentId.isNotBlank() || (checkWholeSeries && isAbandoned) || !isShiftTask()) return false
    val first = dueDate?.toLocalDate() ?: return false
    val through = listOfNotNull(end, repeatUntil()).minOrNull()
    val from = maxOf(first, start)
    if (through != null && through < from) return false

    // occursOn falls back to a single day for unknown rules. That is not proof
    // that a future or imported recurrence really ends after its first day.
    if (rule.startsWith("CUSTOM|")) {
        val fields = rule.split('|')
        if (fields.getOrNull(1) !in setOf("ByDueDate", "ByCompletionDate", "BySpecificDates") ||
            fields.getOrNull(3)?.uppercase() !in setOf("DAY", "WEEK", "MONTH", "YEAR") ||
            fields.getOrNull(2)?.toIntOrNull() == null) return true
    } else if (rule.substringBefore(':') !in setOf("DAILY", "WEEKDAYS", "WEEKLY", "MONTHLY", "YEARLY")) {
        return true
    }

    val cap = repeatEnd?.takeIf { it.startsWith("COUNT:") }?.removePrefix("COUNT:")?.toIntOrNull()
    if (cap != null && cap <= 0) return false
    if (cap == null && through == null) return true
    // COUNT consumes skipped dates too. Remove the cap and exceptions while
    // counting nominal matches once, avoiding occursOn's repeated prefix scans.
    val nominal = copy(repeatEnd = null, exceptions = emptyList())
    val skipped = exceptions.toSet()
    var day = if (cap == null) from else first
    var count = 0
    repeat(MAX_OVERLAP_DAYS) {
        if (nominal.occursOn(day)) {
            if (day >= from && day !in manual && day.toString() !in skipped && !abandonedOn(day) &&
                shiftLabelOn(start, pattern, day) != null) return true
            if (cap != null && ++count >= cap) return false
        }
        if (day == through) return false
        day = day.plusDays(1)
    }
    return true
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
    val manual = manualShiftDays(tasks)
    // Never edit, end, or delete another series just because its title looks like a shift.
    if (tasks.any { it.mayOverlapRotation(start, end, kinds, manual) }) {
        return WorkplaceRotationPlan.Blocked("겹칠 수 있는 반복 근무가 있어요. 기존 일정은 그대로 뒀어요. 종료 이후 날짜를 골라주세요.")
    }

    val names = kinds.map { if (it.isBlank()) "" else shiftKindName(it) }
    // New series come only from the selected date and pattern, never a title-matched task.
    val created = buildShiftTasks(start, names, start, end, emptyMap(), emptyMap()).mapIndexedNotNull { index, task ->
        val exceptions = manual.filter(task::occursOn).sorted().map(LocalDate::toString)
        if (end != null) {
            val occurrences = ChronoUnit.DAYS.between(task.dueDate!!.toLocalDate(), end) / names.size + 1
            if (exceptions.size.toLong() == occurrences) return@mapIndexedNotNull null
        }
        task.copy(
            sortOrder = System.currentTimeMillis() + index,
            exceptions = exceptions
        )
    }
    return if (created.isEmpty()) WorkplaceRotationPlan.Blocked("선택한 기간에 등록할 근무가 없어요.")
    else WorkplaceRotationPlan.Ready(created)
}
