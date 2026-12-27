package com.bettertick.ui.screens.calendar

import com.bettertick.data.model.Task
import com.bettertick.data.model.abandonedOn
import com.bettertick.data.model.completedOn
import com.bettertick.data.model.occursOn
import com.bettertick.data.model.showOnSchedule
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

internal data class WeeklyPlanFilter(
    val hiddenLists: Set<String> = emptySet(),
    val tags: Set<String> = emptySet(),
    val showCompleted: Boolean = true,
    val showRotation: Boolean = false
)

internal data class WeeklyPlanList(val id: String, val minutes: Long, val count: Int)
internal data class WeeklyPlan(val start: LocalDate, val lists: List<WeeklyPlanList>) {
    val minutes = lists.sumOf { it.minutes }
    val count = lists.sumOf { it.count }
}

internal fun planWeekStart(date: LocalDate, start: DayOfWeek): LocalDate =
    date.minusDays(((date.dayOfWeek.value - start.value + 7) % 7).toLong())

/** Planned block-minutes, not elapsed focus time. Overlapping blocks count separately. */
internal fun calculateWeeklyPlan(
    tasks: List<Task>, week: LocalDate, filter: WeeklyPlanFilter = WeeklyPlanFilter()
): WeeklyPlan {
    // Match Task.occursOn and calendar rendering: use the device's calendar zone.
    val zone = ZoneId.systemDefault()
    val endDate = week.plusWeeks(1)
    val start = week.atStartOfDay(zone).toInstant()
    val end = endDate.atStartOfDay(zone).toInstant()
    val totals = mutableMapOf<String, WeeklyPlanList>()
    for (task in tasks) {
        if (task.listId in filter.hiddenLists ||
            (filter.tags.isNotEmpty() && task.tagIds.none { it in filter.tags })) continue
        // Reject zero/negative and corrupt multi-year block lengths to bound repeat expansion.
        if (task.durationMinutes !in 1..(366 * 24 * 60)) continue
        val due = task.dueDate?.toDate()?.toInstant()?.atZone(zone) ?: continue
        val time = due.toLocalTime()
        // Daydrift stores all-day tasks at midnight, without a separate flag.
        if (time == LocalTime.MIDNIGHT) continue
        val seconds = task.durationMinutes.toLong() * 60
        val earliest = start.minusSeconds(seconds).atZone(zone).toLocalDate()
        val dueDay = due.toLocalDate()
        val repeated = !task.repeatRule.isNullOrBlank()
        var day = maxOf(dueDay, earliest)
        val limit = if (repeated) endDate else minOf(endDate, dueDay.plusDays(1))
        while (day < limit) {
            if (task.occursOn(day) && task.showOnSchedule(day, filter.showRotation) && !task.abandonedOn(day) &&
                (filter.showCompleted || !task.completedOn(day))) {
                val begins = if (day == dueDay) due.toInstant() else day.atTime(time).atZone(zone).toInstant()
                val finishes = begins.plusSeconds(seconds)
                val overlap = Duration.between(maxOf(begins, start), minOf(finishes, end)).toMinutes()
                if (overlap > 0) {
                    val current = totals[task.listId]
                    totals[task.listId] = WeeklyPlanList(task.listId, overlap + (current?.minutes ?: 0),
                        1 + (current?.count ?: 0))
                }
            }
            day = day.plusDays(1)
        }
    }
    return WeeklyPlan(week, totals.values.sortedWith(compareByDescending<WeeklyPlanList> { it.minutes }.thenBy { it.id }))
}

internal fun planMinutesLabel(minutes: Long): String = when {
    minutes < 60 -> "${minutes}분"
    minutes % 60 == 0L -> "${minutes / 60}시간"
    else -> "${minutes / 60}시간 ${minutes % 60}분"
}
