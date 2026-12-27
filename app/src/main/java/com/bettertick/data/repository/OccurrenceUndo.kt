package com.bettertick.data.repository

import com.bettertick.data.model.Task
import java.time.LocalDate

internal data class OccurrenceChange(val original: Task, val copy: Task? = null)

internal class OccurrenceUndo(
    val path: String,
    val date: LocalDate,
    val destination: LocalDate?,
    val changes: List<OccurrenceChange>,
    val saved: com.google.android.gms.tasks.Task<Void>,
    val startedAt: Long = System.currentTimeMillis()
) {
    val message get() = if (destination == null) "${date.monthValue}월 ${date.dayOfMonth}일만 건너뜀"
        else "${date.monthValue}월 ${date.dayOfMonth}일 일정만 이동함"

    fun canRestore(current: Map<String, Task?>): Boolean =
        canRestoreOccurrence(date, changes, current)
}

/** Source-only edits to other fields or days are safe: the restore only writes this date. */
internal fun canRestoreOccurrence(
    date: LocalDate, changes: List<OccurrenceChange>, current: Map<String, Task?>
): Boolean {
    val key = date.toString()
    return changes.isNotEmpty() && changes.all { (before, copy) ->
        val source = current[before.id]
        source != null && key in source.exceptions &&
            source.dueDate == before.dueDate && source.repeatRule == before.repeatRule &&
            source.repeatEnd == before.repeatEnd && source.parentId == before.parentId &&
            (copy == null || (current[copy.id] == copy &&
                (key !in before.leaves || key !in source.leaves)))
    }
}
