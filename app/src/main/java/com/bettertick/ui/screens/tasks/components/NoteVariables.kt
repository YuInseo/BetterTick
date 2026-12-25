package com.bettertick.ui.screens.tasks.components

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bettertick.ui.screens.tasks.LeavePrefs
import com.bettertick.ui.screens.tasks.MoneyPrefs
import com.bettertick.ui.screens.tasks.SalaryPrefs
import com.bettertick.ui.screens.tasks.won
import com.google.gson.Gson
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

internal const val MILITARY_PAYCHECK = "\$military-paycheck"
internal const val LEGACY_PAYCHECK = "\$millitary-paycheck"
internal val reservedNames = setOf(MILITARY_PAYCHECK.drop(1), LEGACY_PAYCHECK.drop(1))

private val displayDate = DateTimeFormatter.ofPattern("yyyy년 M월 d일", Locale.KOREAN)
private val displayWeekday = DateTimeFormatter.ofPattern("EEEE", Locale.KOREAN)

internal enum class NoteSource(val label: String) {
    DATE("일정 날짜"), WEEKDAY("일정 요일"), TODAY("오늘 날짜"),
    ARMY_PAY("군 월급"), RANK("계급"), SALARY("월급 실수령액"), PAYDAY("월급날"),
    SPENDING("월 지출"), LEAVE("남은 연차"), TEXT("직접 입력")
}

internal data class NoteVariable(
    val name: String = "",
    val source: NoteSource = NoteSource.DATE,
    val value: String = "",
    val aliases: Set<String> = emptySet()
) {
    val names get() = aliases + name.lowercase()
    fun valueOn(day: LocalDate): String {
        val month = YearMonth.from(day)
        return when (source) {
            NoteSource.TEXT -> value
            NoteSource.DATE -> day.format(displayDate)
            NoteSource.WEEKDAY -> day.format(displayWeekday)
            NoteSource.TODAY -> LocalDate.now().format(displayDate)
            NoteSource.ARMY_PAY -> militaryPaycheck(day)
            NoteSource.RANK -> SalaryPrefs.rulesIn(month).military.let { pay ->
                if (!pay.enabled || pay.enlist == null) "군 복무 월급 설정 필요"
                else pay.rankIn(month)?.name ?: "복무 기간 외"
            }
            NoteSource.SALARY -> SalaryPrefs.rulesIn(month).let {
                if (it.isEmpty) "월급 설정 필요" else won(it.total(month))
            }
            NoteSource.PAYDAY -> SalaryPrefs.workplaceFor(month)?.let { SalaryPrefs.rules[it.id] }
                ?.payDate(month)?.format(displayDate) ?: "월급 설정 필요"
            NoteSource.SPENDING -> won(MoneyPrefs.book.expenseIn(month))
            NoteSource.LEAVE -> LeavePrefs.remainingLabel("연차", day) ?: "연차 설정 필요"
        }
    }
}

private val namePattern = Regex("[가-힣a-zA-Z][가-힣a-zA-Z0-9_-]{0,31}")

internal fun variableNameError(name: String, others: List<NoteVariable>): String? = when {
    !namePattern.matches(name) || "__" in name -> "한글이나 영문으로 시작하고 숫자, -, _를 쓸 수 있어요. 최대 32자예요."
    name.lowercase() in reservedNames -> "군 월급에 쓰는 이름이에요."
    others.any { name.lowercase() in it.names } -> "이미 사용하는 이름이에요."
    else -> null
}

/** Values stay on this device under the signed-in account. Task sync only sees the token. */
internal class NoteVariableStore(
    private val prefs: SharedPreferences? = null,
    private val key: String = "local"
) {
    private val gson = Gson()
    var entries by mutableStateOf(runCatching {
        prefs?.getString(key, null)?.let { gson.fromJson(it, Array<NoteVariable>::class.java).toList() }
    }.getOrNull().orEmpty())
        private set

    fun save(original: NoteVariable?, next: NoteVariable) {
        require(next.source != NoteSource.TEXT || next.value.isNotBlank())
        require(variableNameError(next.name, entries.filterNot { it == original }) == null)
        val aliases = original?.names.orEmpty() - next.name.lowercase()
        val saved = next.copy(aliases = aliases)
        update(if (original == null) entries + saved else entries.map { if (it == original) saved else it })
    }

    fun delete(entry: NoteVariable) = update(entries - entry)

    private fun update(values: List<NoteVariable>) {
        entries = values
        prefs?.edit()?.putString(key, gson.toJson(values))?.apply()
    }
}

internal object NoteVariables {
    private var owner: String? = null
    var current by mutableStateOf(NoteVariableStore())
        private set

    fun bind(context: Context, uid: String?) {
        if (owner == uid) return
        owner = uid
        current = if (uid == null) NoteVariableStore() else
            NoteVariableStore(context.getSharedPreferences("note_variables", Context.MODE_PRIVATE), uid)
    }
}
