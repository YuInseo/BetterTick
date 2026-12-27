package com.bettertick.ui.screens.custom

import com.bettertick.data.model.SELECTABLE_LEAVE_TYPES
import com.bettertick.data.model.SHIFT_KINDS
import com.bettertick.data.model.Task
import com.bettertick.data.model.WORK_SHIFT_KINDS
import com.bettertick.data.model.abandonedOn
import com.bettertick.data.model.isShiftTask
import com.bettertick.data.model.leaveOn
import com.bettertick.data.model.normalizeShiftLabel
import com.bettertick.data.model.occursOn
import com.bettertick.data.model.shiftKind
import com.bettertick.data.model.shiftKindName
import com.bettertick.data.model.shiftKindOn
import com.bettertick.ui.screens.calendar.CalendarPrefs
import com.bettertick.util.DateUtils.toTimestamp
import java.time.LocalDate

/** Keep original task objects for editing, including completed historical occurrences. */
internal fun dashboardShifts(tasks: List<Task>, day: LocalDate): List<Task> =
    CalendarPrefs.shiftsFirst(day, tasks.filter {
        it.parentId.isBlank() && it.dueDate != null && it.occursOn(day) && !it.abandonedOn(day) && it.isShiftTask()
    })

// A repeating title's suffix is not a dated entry in the leave ledger.
internal fun Task.dashboardLeave(day: LocalDate): String? =
    if (repeatRule.isNullOrBlank()) leaveOn(day) else leaves[day.toString()]?.takeIf { it.isNotBlank() }

/** A new day is all-day. Edits keep the original times, exceptions, children and other days. */
internal fun dashboardShiftDraft(original: Task?, day: LocalDate, kind: String, leave: String?): Task {
    require(kind in SHIFT_KINDS || kind == "당직") { "근무 종류를 선택해 주세요." }
    require(leave == null || (leave in SELECTABLE_LEAVE_TYPES && kind in WORK_SHIFT_KINDS)) {
        "근무일에만 휴가를 지정할 수 있어요."
    }
    val key = day.toString()
    if (original == null) return Task(
        title = shiftKindName(kind), dueDate = day.toTimestamp(), durationMinutes = 0,
        leaves = if (leave == null) emptyMap() else mapOf(key to leave),
        sortOrder = System.currentTimeMillis()
    )
    require(dashboardShifts(listOf(original), day).isNotEmpty()) { "이 날짜의 근무가 변경됐어요. 다시 열어 주세요." }
    val repeating = !original.repeatRule.isNullOrBlank()
    val changedKind = shiftKind(original.shiftKindOn(day)) != kind
    val changedLeave = original.dashboardLeave(day) != leave
    if (!changedKind && !changedLeave) return original
    var title = original.title
    var overrides = original.dayShifts
    var leaves = original.leaves
    if (changedKind) {
        if (!repeating) {
            // A one-off has a physical title in lists and search. Preserve unrelated parentheses.
            title = shiftKindName(kind) + title.trim().removePrefix(normalizeShiftLabel(title))
        }
        overrides = if (!repeating || kind == shiftKind(original.title)) overrides - key
            else overrides + (key to kind)
    }
    if (changedLeave) {
        // A blank date override masks a shared legacy suffix. A simple one-off suffix can be retired.
        val legacy = original.copy(leaves = emptyMap()).leaveOn(day)
        val plainSuffix = legacy != null && title.trim().removePrefix(normalizeShiftLabel(title))
            .trim().replace('（', '(').replace('）', ')') == "($legacy)"
        if (!repeating && plainSuffix) title = normalizeShiftLabel(title)
        leaves = when {
            leave != null -> leaves + (key to leave)
            legacy != null && (repeating || !plainSuffix) -> leaves + (key to "")
            else -> leaves - key
        }
    }
    return original.copy(title = title, dayShifts = overrides, leaves = leaves)
}

/** Only pair adjacent, default full-width blocks. Both keep their own id and edit menu.
 * A custom layout, including a folded block or an explicit colour, stays independent. */
internal fun List<DashBlock>.isRosterPair(block: DashBlock): Boolean {
    val index = indexOfFirst { it.id == block.id }
    if (index < 0) return false
    val start = if (block.type == DashBlockType.MINI_CALENDAR) index - 1 else index
    fun standard(at: Int, type: String) = getOrNull(at)?.let {
        it.type == type && !it.half && !it.collapsed && it.title.isBlank() && it.color.isBlank()
    } == true
    return standard(start, DashBlockType.WEEK_SHIFTS) && standard(start + 1, DashBlockType.MINI_CALENDAR)
}
