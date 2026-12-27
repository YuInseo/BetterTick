package com.bettertick.ui.screens.more

import com.bettertick.data.model.Task
import com.bettertick.data.model.shiftKind
import com.bettertick.data.model.shiftKindName
import com.bettertick.data.model.shiftKindOn
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** taskId identifies the shortcut target. Only the label belongs in a copied schedule. */
internal data class RosterShift(val kind: String, val hours: String?, val taskId: String) {
    val label: String get() = listOfNotNull(shiftKindName(kind), hours).joinToString(" · ")
}

internal data class RosterDay(val date: LocalDate, val shifts: List<RosterShift>) {
    val kinds = shifts.map { it.kind }.distinct()
}

internal fun Task.rosterKind(date: LocalDate): String =
    shiftKind(shiftKindOn(date)).takeIf { it in workplaceRotationKinds } ?: shiftKind(title)

internal fun Task.shiftHours(): String? {
    val start = dueDate?.toDate()?.toInstant()?.atZone(ZoneId.systemDefault())?.toLocalTime() ?: return null
    if (start == LocalTime.MIDNIGHT) return null
    val duration = durationMinutes.toLong()
    val startLabel = start.format(clock)
    if (duration <= 0) return startLabel
    val suffix = when (val days = (start.toSecondOfDay() / 60 + duration) / 1440) {
        0L -> ""
        1L -> " (다음 날)"
        else -> " (${days}일 뒤)"
    }
    return "$startLabel–${start.plusMinutes(duration).format(clock)}$suffix"
}

internal fun WorkplaceScheduleDay.toRosterDay() = RosterDay(date, shifts.map { task ->
    RosterShift(task.rosterKind(date), task.shiftHours(), task.id)
})

/** Count distinct dates per kind, including only the kinds present in this workplace/month. */
internal fun rosterDayCounts(days: List<RosterDay>): Map<String, Int> {
    val counts = days.flatMap { it.kinds }.groupingBy { it }.eachCount()
    return workplaceRotationKinds.filter { it in counts }.associateWith { counts.getValue(it) }
}

internal fun filterRoster(days: List<RosterDay>, kind: String?, date: LocalDate?): List<RosterDay> =
    days.mapNotNull { day ->
        if (date != null && date != day.date) return@mapNotNull null
        if (kind == null) return@mapNotNull day
        val matches = day.shifts.filter { it.kind == kind }
        if (matches.isEmpty()) null else day.copy(shifts = matches)
    }

internal fun rosterText(month: YearMonth, days: List<RosterDay>): String = buildString {
    append("${month.year}년 ${month.monthValue}월 근무표")
    days.forEach { day ->
        append("\n${day.date.format(shortDate)}  ")
        append(day.shifts.joinToString(" / ") { it.label })
    }
}

private val clock = DateTimeFormatter.ofPattern("HH:mm", Locale.KOREAN)
private val shortDate = DateTimeFormatter.ofPattern("M/d(E)", Locale.KOREAN)
