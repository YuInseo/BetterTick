package com.bettertick.ui.screens.more

import com.bettertick.data.model.HALF_DAY_LEAVE_TYPES
import com.bettertick.data.model.formatLeaveDays
import com.bettertick.ui.screens.tasks.LeaveHistoryPeriod
import com.bettertick.ui.screens.tasks.LeaveLedger
import com.bettertick.ui.screens.tasks.LeavePrefs
import com.bettertick.ui.screens.tasks.Workplace
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.abs

internal data class LeaveReport(
    val day: LocalDate?,
    val balances: List<LeaveBalance>,
    val history: List<LeaveHistoryPeriod>
)

internal data class LeaveBalance(
    val type: String, val period: String, val total: Double?, val used: Double,
    val carried: Double, val remaining: Double?, val portions: Map<String, Double>
)

internal fun leaveName(type: String) = if (type == "연차") "연가" else type

internal fun LeaveBalance.remainingText(): String = when {
    remaining == null -> "미설정"
    remaining < 0 -> "${formatLeaveDays(-remaining)}일 초과"
    else -> "${formatLeaveDays(remaining)}일 남음"
}

/** Only leave amounts and dates. Never include the employer, task text or notes. */
internal fun LeaveReport.copyText(today: LocalDate): String = buildString {
    if (day != null) appendLine("${YearMonth.from(day)} 휴가 잔여 · 등록된 예정일 포함")
    balances.forEach { row ->
        append("${leaveName(row.type)} (${row.period}) · ")
        row.total?.let { append("총 ${formatLeaveDays(it)}일 · ") }
        appendLine("사용 ${formatLeaveDays(row.used)}일 · ${row.remainingText()}")
    }
    appendLine("전체 사용 내역")
    val entries = history.flatMap { it.entries }.sortedBy { it.day }
    if (entries.isEmpty()) appendLine("기록 없음")
    for (entry in entries) {
        append("${entry.day} · ${leaveName(entry.type)} ${formatLeaveDays(entry.days)}일")
        if (entry.day > today) append(" (예정)")
        appendLine()
    }
}.trimEnd()

internal fun leaveReferenceDate(workplace: Workplace, today: LocalDate): LocalDate? =
    rosterReferenceDay(workplace, LeavePrefs.workplaces, today)
        .takeIf { workplace.covers(it) && LeavePrefs.workplaceOn(it)?.id == workplace.id }

/** A change of employer in the middle of a month must not expose the other employer's allowance. */
internal fun leaveReport(
    workplace: Workplace, reference: LocalDate, month: YearMonth, ledger: LeaveLedger,
    history: List<LeaveHistoryPeriod> = LeavePrefs.history(workplace.id, ledger)
): LeaveReport {
    val preferred = month.atDay(reference.dayOfMonth.coerceAtMost(month.lengthOfMonth()))
    val day = (1..month.lengthOfMonth()).asSequence().map(month::atDay)
        .filter { workplace.covers(it) && LeavePrefs.workplaceOn(it)?.id == workplace.id }
        .minByOrNull { abs(ChronoUnit.DAYS.between(preferred, it)) }
        ?: return LeaveReport(null, emptyList(), history)

    val balances = listOf("병가", "연차", "지휴", "특휴").map { type ->
        val used = LeavePrefs.used(type, day, ledger.usage)
        val left = LeavePrefs.remaining(type, day, ledger = ledger.usage, earnedTotals = ledger.earned)
        val period = LeavePrefs.periodKey(type, day)
        val portions = history.firstOrNull {
            it.type == type && LeavePrefs.periodKey(type, it.firstDay) == period
        }?.entries.orEmpty().filter { it.type in HALF_DAY_LEAVE_TYPES }
            .groupBy { it.type }.mapValues { (_, parts) -> parts.sumOf { it.days } }
        LeaveBalance(type, LeavePrefs.periodName(type, day), left?.plus(used), used,
            LeavePrefs.carriedIn(type, day, ledger.usage, ledger.earned), left, portions)
    }
    return LeaveReport(day, balances, history)
}
