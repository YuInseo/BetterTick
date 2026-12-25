package com.bettertick.ui.screens.tasks.components

import com.bettertick.data.model.NoteBlockKind
import com.bettertick.data.model.TaskMemo
import com.bettertick.ui.screens.tasks.SalaryPrefs
import com.bettertick.ui.screens.tasks.won
import java.time.LocalDate
import java.time.YearMonth

internal const val MILITARY_PAYCHECK = "\$military-paycheck"

// Accept the original "millitary" spelling too. Leave code, URLs and escaped tokens literal.
private val paycheckPattern = Regex(
    """```[\s\S]*?(?:```|\z)|`[^`\n]+`|\]\([^\s)]*\)|https?://\S+|(?<![\\$])[$]mill?itary-paycheck(?![a-z0-9-]|_(?!_))""",
    RegexOption.IGNORE_CASE
)

internal fun paycheckTokens(text: String): Sequence<IntRange> =
    if ('$' !in text) emptySequence() else paycheckPattern.findAll(text)
        .filter { text[it.range.first] == '$' }.map { it.range }

internal fun TaskMemo.paycheckDate(fallback: LocalDate?): LocalDate? =
    if (day.isBlank()) fallback else runCatching { LocalDate.parse(day) }.getOrNull() ?: fallback

internal fun TaskMemo.previewText(date: LocalDate?): String {
    val plain = text.trim()
    if ('$' !in plain || kind == NoteBlockKind.CODE || kind == NoteBlockKind.EMBED) return plain
    return plain.showPaycheck(paycheckDate(date))
}

/** Only resolve at display time. Shared notes keep the same token across all occurrences. */
internal fun militaryPaycheck(date: LocalDate?): String {
    val month = date?.let(YearMonth::from) ?: YearMonth.now()
    val pay = SalaryPrefs.rulesIn(month).military
    pay.payIn(month)?.let { return won(it) }
    val configured = SalaryPrefs.rules.values.any { it.military.enabled && it.military.enlist != null }
    return if (configured) "복무 기간 외" else "군 복무 월급 설정 필요"
}

internal fun String.showPaycheck(date: LocalDate?): String {
    val tokens = paycheckTokens(this).iterator()
    if (!tokens.hasNext()) return this
    val value = militaryPaycheck(date)
    return buildString {
        var from = 0
        for (range in tokens) {
            append(this@showPaycheck, from, range.first)
            append(value)
            from = range.last + 1
        }
        append(this@showPaycheck, from, this@showPaycheck.length)
    }
}
