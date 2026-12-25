package com.bettertick.ui.screens.tasks.components

import android.content.SharedPreferences
import com.bettertick.data.model.Task
import com.bettertick.data.model.occursOn
import com.google.firebase.Timestamp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.Date

internal const val QUICK_DATE_PREFS = "quick_date_presets"
internal const val QUICK_DATE_SLOTS = 9
private const val BASE_SLOTS = 6

internal enum class DateActionGroup(val title: String, val key: String) {
    DATE("날짜", "D"), TIME("시간", "T"), REPEAT("반복", "R"), DELAY("미루기", "P")
}

/** The keys match the existing six preset and three optional slot preferences. */
internal enum class DateAction(val label: String, val group: DateActionGroup) {
    TODAY("오늘", DateActionGroup.DATE),
    TOMORROW("내일", DateActionGroup.DATE),
    NEXT_MONDAY("다음 월요일", DateActionGroup.DATE),
    THIS_SATURDAY("이번 토요일", DateActionGroup.DATE),
    THIS_SUNDAY("이번 일요일", DateActionGroup.DATE),
    PICK_DATE("날짜 선택", DateActionGroup.DATE),
    DELETE("날짜 지우기", DateActionGroup.DATE),
    SMART("시간 선택", DateActionGroup.TIME),
    TODAY_MORNING("오늘 오전 9시", DateActionGroup.TIME),
    TODAY_NOON("오늘 오후 1시", DateActionGroup.TIME),
    TODAY_EVENING("오늘 오후 5시", DateActionGroup.TIME),
    TODAY_NIGHT("오늘 오후 8시", DateActionGroup.TIME),
    TOMORROW_MORNING("내일 오전 9시", DateActionGroup.TIME),
    REPEAT("반복 설정", DateActionGroup.REPEAT),
    SKIP("하루만 건너뛰기", DateActionGroup.REPEAT),
    MIN_10("10분 뒤", DateActionGroup.DELAY),
    MIN_30("30분 뒤", DateActionGroup.DELAY),
    HOUR_1("1시간 뒤", DateActionGroup.DELAY),
    HOUR_2("2시간 뒤", DateActionGroup.DELAY),
    HOUR_3("3시간 뒤", DateActionGroup.DELAY),
    DAY_1("1일 뒤", DateActionGroup.DELAY),
    DAY_2("2일 뒤", DateActionGroup.DELAY),
    DAY_3("3일 뒤", DateActionGroup.DELAY),
    WEEK_1("1주 뒤", DateActionGroup.DELAY),
    MONTH_1("1개월 뒤", DateActionGroup.DELAY),
    CUSTOM("직접 정하기", DateActionGroup.DELAY);

    fun target(now: LocalDateTime, due: LocalDateTime?): LocalDateTime? {
        val today = now.toLocalDate()
        val time = due?.toLocalTime() ?: LocalTime.MIDNIGHT
        val base = due ?: now.withSecond(0).withNano(0)
        return when (this) {
            TODAY -> today.atTime(time)
            TOMORROW -> today.plusDays(1).atTime(time)
            NEXT_MONDAY -> today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)).atTime(time)
            THIS_SATURDAY -> today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY)).atTime(time)
            THIS_SUNDAY -> today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).atTime(time)
            TODAY_MORNING -> today.atTime(9, 0)
            TODAY_NOON -> today.atTime(13, 0)
            TODAY_EVENING -> today.atTime(17, 0)
            TODAY_NIGHT -> today.atTime(20, 0)
            TOMORROW_MORNING -> today.plusDays(1).atTime(9, 0)
            MIN_10 -> base.plusMinutes(10)
            MIN_30 -> base.plusMinutes(30)
            HOUR_1 -> base.plusHours(1)
            HOUR_2 -> base.plusHours(2)
            HOUR_3 -> base.plusHours(3)
            DAY_1 -> base.plusDays(1)
            DAY_2 -> base.plusDays(2)
            DAY_3 -> base.plusDays(3)
            WEEK_1 -> base.plusWeeks(1)
            MONTH_1 -> base.plusMonths(1)
            else -> null
        }
    }
}

private val defaults = listOf(DateAction.TODAY, DateAction.TOMORROW, DateAction.NEXT_MONDAY,
    DateAction.PICK_DATE, DateAction.SKIP, DateAction.DELETE)

internal fun SharedPreferences.dateSlot(index: Int): DateAction? {
    fun action(name: String?, group: DateActionGroup) =
        DateAction.entries.find { it.name == name && it.group == group }
    if (index >= BASE_SLOTS) {
        val key = "custom_${index - BASE_SLOTS}"
        val group = DateActionGroup.entries.find { it.key == getString("${key}_kind", null) } ?: return null
        return action(getString("${key}_value", null), group)
    }
    val prefix = "slot_${index}_"
    // The previous editor stored a value on every tab, including inactive defaults.
    val explicit = getString(prefix + "action", null)
    return DateAction.entries.find { it.name == explicit }
        ?: action(getString(prefix + "postpone", null), DateActionGroup.DELAY)
        ?: action(getString(prefix + "time", null), DateActionGroup.TIME)?.takeUnless { it == DateAction.SMART }
        ?: action(getString(prefix + "repeat", null), DateActionGroup.REPEAT)
        ?: action(getString(prefix + "deadline", null), DateActionGroup.DATE)
        ?: defaults[index]
}

internal fun SharedPreferences.saveDateSlot(index: Int, action: DateAction?) {
    if (index < BASE_SLOTS) {
        edit().putString("slot_${index}_action", (action ?: defaults[index]).name).apply()
    } else {
        val key = "custom_${index - BASE_SLOTS}"
        edit().putString("${key}_kind", action?.group?.key).putString("${key}_value", action?.name).apply()
    }
}

internal fun Task.quickDay(occurrence: LocalDate?, today: LocalDate): LocalDate? {
    val start = dueDate?.toDate()?.toInstant()?.atZone(ZoneId.systemDefault())?.toLocalDate()
    if (repeatRule.isNullOrBlank()) return start
    if (occurrence != null) return occurrence.takeIf(::occursOn)
    return today.takeIf(::occursOn) ?: start?.takeIf { it >= today && occursOn(it) }
}

internal fun dateActions(slots: List<DateAction?>, repeating: Boolean, dated: Boolean): List<DateAction> {
    // Keep a manual picker available even after every slot has been reassigned.
    val actions = slots + DateAction.PICK_DATE + if (repeating) DateAction.SKIP else DateAction.DELETE
    return actions.filterNotNull().distinct().filter { action ->
        when (action) {
            DateAction.SKIP -> repeating && dated
            DateAction.DELETE -> !repeating && dated
            DateAction.SMART, DateAction.REPEAT, DateAction.TODAY_MORNING, DateAction.TODAY_NOON,
            DateAction.TODAY_EVENING, DateAction.TODAY_NIGHT, DateAction.TOMORROW_MORNING,
            DateAction.MIN_10, DateAction.MIN_30, DateAction.HOUR_1, DateAction.HOUR_2, DateAction.HOUR_3 -> !repeating
            else -> true
        }
    }
}

internal fun Task.withQuickDate(
    target: LocalDateTime?,
    duration: Int = durationMinutes,
    alarms: List<Int> = reminders,
    rule: String? = repeatRule,
    end: String? = repeatEnd
): Task {
    require(repeatRule.isNullOrBlank())
    return copy(
        dueDate = target?.let { Timestamp(Date.from(it.atZone(ZoneId.systemDefault()).toInstant())) },
        durationMinutes = duration,
        reminders = if (target == null) emptyList() else alarms,
        repeatRule = rule.takeIf { target != null },
        repeatEnd = end.takeIf { target != null && !rule.isNullOrBlank() }
    ).also { it.editorOriginal = this }
}
