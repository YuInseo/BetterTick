package com.bettertick.ui.screens.tasks.components

import com.bettertick.data.model.NoteBlockKind
import com.bettertick.data.model.TaskMemo
import com.bettertick.ui.screens.tasks.SalaryPrefs
import com.bettertick.ui.screens.tasks.won
import java.time.LocalDate
import java.time.YearMonth

// Match whole names only, except that the original English salary token may precede Korean text.
// Skip code, link targets and URLs. Braces separate a name from adjoining words.
private val tokenPattern = Regex(
    """```[\s\S]*?(?:```|\z)|`[^`\n]+`|\]\([^\s)]*\)|https?://\S+|""" +
        """(?<![\\$])[$](?:\{([가-힣a-z][가-힣a-z0-9_-]*)\}|(mill?itary-paycheck)(?![a-z0-9-]|_(?!_))|([가-힣a-z](?:[가-힣a-z0-9-]|_(?!_)){0,31})(?![가-힣a-z0-9-]|_(?!_)))""",
    RegexOption.IGNORE_CASE
)

private fun MatchResult.variableName() = (groups[1] ?: groups[2] ?: groups[3])?.value?.lowercase()

internal data class NoteReplacement(val range: IntRange, val value: String)

private val partialName = Regex("""(?<![\\$])[$][가-힣ㄱ-ㅎㅏ-ㅣa-zA-Z0-9_-]{0,32}$""")

internal fun variableQuery(text: String, caret: Int, values: NoteValues): MatchResult? {
    if (caret !in 1..text.length) return null
    val prefix = text.take(caret)
    val match = partialName.find(prefix) ?: return null
    if (prefix.count { it == '`' } % 2 != 0 || values.resolve(match.value).any()) return null
    return match
}

internal data class NoteValues(
    val paycheck: String? = null,
    val custom: Map<String, String> = emptyMap()
) {
    fun resolve(text: String): Sequence<NoteReplacement> {
        if ('$' !in text) return emptySequence()
        return tokenPattern.findAll(text).mapNotNull { match ->
            val name = match.variableName() ?: return@mapNotNull null
            val value = if (name in reservedNames) paycheck else custom[name]
            value?.let { NoteReplacement(match.range, it) }
        }
    }

    fun render(text: String): String {
        val matches = resolve(text).iterator()
        if (!matches.hasNext()) return text
        return buildString {
            var from = 0
            for ((range, value) in matches) {
                append(text, from, range.first)
                append(value)
                from = range.last + 1
            }
            append(text, from, text.length)
        }
    }
}

internal fun noteValues(
    day: LocalDate?, entries: List<NoteVariable> = NoteVariables.current.entries, text: String? = null
): NoteValues {
    val date = day ?: LocalDate.now()
    // Avoid reading the spending and leave ledgers on every keystroke in unrelated notes.
    val requested = text?.let { tokenPattern.findAll(it).mapNotNull { match -> match.variableName() }.toSet() }
    val pay = if (requested == null || requested.any { it in reservedNames }) militaryPaycheck(date) else null
    return NoteValues(pay, buildMap {
        for (variable in entries) {
            val names = variable.names
            if (requested != null && names.none { it in requested }) continue
            val value = variable.valueOn(date)
            names.forEach { put(it, value) }
        }
    })
}

internal fun TaskMemo.variableDate(fallback: LocalDate?): LocalDate? =
    if (day.isBlank()) fallback else runCatching { LocalDate.parse(day) }.getOrNull() ?: fallback

internal fun TaskMemo.previewText(date: LocalDate?): String {
    val plain = text.trim()
    if ('$' !in plain || kind == NoteBlockKind.CODE || kind == NoteBlockKind.EMBED) return plain
    return plain.showNoteVariables(variableDate(date))
}

/** Only resolve at display time. Shared notes keep the same token across all occurrences. */
internal fun militaryPaycheck(date: LocalDate?): String {
    val month = date?.let(YearMonth::from) ?: YearMonth.now()
    val pay = SalaryPrefs.rulesIn(month).military
    pay.payIn(month)?.let { return won(it) }
    val configured = SalaryPrefs.rules.values.any { it.military.enabled && it.military.enlist != null }
    return if (configured) "복무 기간 외" else "군 복무 월급 설정 필요"
}

internal fun String.showNoteVariables(date: LocalDate?): String =
    if ('$' in this) noteValues(date, text = this).render(this) else this
