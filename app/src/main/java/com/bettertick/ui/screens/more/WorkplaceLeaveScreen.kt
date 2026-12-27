package com.bettertick.ui.screens.more

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bettertick.data.model.Task
import com.bettertick.data.model.formatLeaveDays
import com.bettertick.ui.screens.calendar.OptionCard
import com.bettertick.ui.screens.calendar.OptionPage
import com.bettertick.ui.screens.tasks.LeaveHistoryPeriod
import com.bettertick.ui.screens.tasks.LeavePrefs
import com.bettertick.ui.screens.tasks.Workplace
import com.bettertick.ui.screens.tasks.components.leaveColor
import com.bettertick.ui.theme.GroupedBackground
import com.bettertick.ui.theme.GroupedCard
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.labelFill
import com.bettertick.ui.theme.plannerError
import com.bettertick.ui.theme.readableOn
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val leaveDate = DateTimeFormatter.ofPattern("yyyy.MM.dd (E)", Locale.KOREAN)

/** Rebuild once per unfiltered task list or rule change, not on each month tap. */
@Composable
internal fun rememberLeaveReport(
    workplace: Workplace, tasks: List<Task>, today: LocalDate, month: YearMonth, reference: LocalDate
): LeaveReport? {
    val rules = remember(LeavePrefs.workplaces, LeavePrefs.autoJihyu, LeavePrefs.shiftWeights,
        LeavePrefs.redOverrides, LeavePrefs.includeSunday, LeavePrefs.includeSaturday) { Any() }
    val source = remember(workplace.id, tasks, today, rules) { Any() }
    return key(source) {
        var data by remember {
            mutableStateOf<Pair<com.bettertick.ui.screens.tasks.LeaveLedger, List<LeaveHistoryPeriod>>?>(null)
        }
        LaunchedEffect(Unit) {
            data = withContext(Dispatchers.Default) {
                val snapshot = Snapshot.takeSnapshot()
                try {
                    snapshot.enter {
                        val ledger = LeavePrefs.readLedger(tasks, today)
                        ledger to LeavePrefs.history(workplace.id, ledger)
                    }
                } finally {
                    snapshot.dispose()
                }
            }
        }
        data?.let { (ledger, history) ->
            remember(month, reference, ledger, history) { leaveReport(workplace, reference, month, ledger, history) }
        }
    }
}

/** Viewing another workplace or month never changes the active rule editor. */
@Composable
internal fun WorkplaceLeaveScreen(
    workplace: Workplace, tasks: List<Task>, today: LocalDate, onBack: () -> Unit, anchor: LocalDate = today
) {
    val reference = leaveReferenceDate(workplace, anchor)
    val initial = YearMonth.from(reference ?: today)
    var monthKey by rememberSaveable(workplace.id, workplace.start, workplace.end) {
        mutableStateOf<String?>(null)
    }
    val month = monthKey?.let { YearMonth.parse(it) } ?: initial
    val report = rememberLeaveReport(workplace, tasks, today, month, reference ?: anchor)
    var expanded by rememberSaveable(workplace.id) { mutableStateOf<String?>(null) }
    val palette = ThemeState.palette
    val pageInk = palette.textPrimary.readableOn(GroupedBackground)
    val hint = palette.textSecondary.readableOn(GroupedBackground)
    val cardInk = palette.textPrimary.readableOn(GroupedCard)
    val arrows = IconButtonDefaults.iconButtonColors(
        contentColor = cardInk, disabledContentColor = cardInk.copy(alpha = .38f)
    )
    OptionPage(title = "휴가 잔여·사용 내역", onBack = onBack) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(workplace.name, style = MaterialTheme.typography.titleMedium, color = pageInk)
                Text(workplace.rangeLabel, style = MaterialTheme.typography.bodySmall, color = hint)
            }
            if (month != initial) {
                TextButton(onClick = { monthKey = null }) {
                    Text(if (reference == today) "이번 달" else "기준 월로",
                        color = ThemeState.accentColor.readableOn(GroupedBackground))
                }
            }
        }
        OptionCard {
            if (reference != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { monthKey = month.minusMonths(1).toString() }, colors = arrows,
                        enabled = month > YearMonth.from(workplace.start ?: LocalDate.MIN)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "이전 달")
                    }
                    Text("${month.year}년 ${month.monthValue}월", Modifier.weight(1f), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cardInk)
                    IconButton(
                        onClick = { monthKey = month.plusMonths(1).toString() }, colors = arrows,
                        enabled = month < YearMonth.from(workplace.end ?: LocalDate.MAX)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "다음 달")
                    }
                }
            }
            when {
                report == null -> Text("휴가 기록을 불러오고 있어요.", Modifier.padding(16.dp), color = cardInk)
                report.day == null -> Text("이 기간에 해당하는 근무지의 휴가 잔여 일수가 없어요.",
                    Modifier.padding(16.dp), color = cardInk)
                else -> report.balances.forEach { balance ->
                    LeaveDivider()
                    LeaveBalanceRow(balance)
                }
            }
        }
        if (report != null) {
            val context = LocalContext.current
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { SettingsSectionLabel("전체 사용 내역") }
                TextButton(onClick = {
                    val clip = ClipData.newPlainText("휴가 내역", report.copyText(today))
                    clip.description.extras = PersistableBundle().apply {
                        putBoolean("android.content.extra.IS_SENSITIVE", true)
                    }
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
                    if (Build.VERSION.SDK_INT < 33) {
                        Toast.makeText(context, "휴가 내역을 복사했어요.", Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text("휴가 내역 복사", color = ThemeState.accentColor.readableOn(GroupedBackground))
                }
            }
            if (report.history.isEmpty()) {
                Text("이 근무지에 기록된 휴가가 없어요.", Modifier.padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.bodyMedium, color = hint)
            } else {
                OptionCard {
                    report.history.forEachIndexed { index, period ->
                        if (index > 0) LeaveDivider()
                        val key = "${period.type}|${period.label}"
                        LeaveHistoryRow(period, index, expanded == key, today) {
                            expanded = if (expanded == key) null else key
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaveDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = ThemeState.palette.divider)
}

@Composable
private fun LeaveBadge(type: String) {
    val tint = leaveColor(type)
    val fill = ThemeState.palette.labelFill(tint)
    Text(leaveName(type), Modifier.background(fill, RoundedCornerShape(8.dp))
        .padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelLarge,
        color = tint.readableOn(fill), fontWeight = FontWeight.SemiBold)
}

@Composable
private fun LeaveBalanceRow(balance: LeaveBalance) {
    val palette = ThemeState.palette
    val secondary = palette.textSecondary.readableOn(GroupedCard)
    val left = balance.remaining
    val largeText = LocalDensity.current.fontScale > 1.3f
    val remaining: @Composable () -> Unit = {
        Text(
            balance.remainingText(),
            modifier = Modifier.testTag("leave-left-${balance.type}"),
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
            color = when {
                left == null -> secondary
                left < 0 -> palette.plannerError.readableOn(GroupedCard)
                else -> palette.textPrimary.readableOn(GroupedCard)
            }
        )
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LeaveBadge(balance.type)
            Text(balance.period, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = secondary)
            if (!largeText) remaining()
        }
        if (largeText) remaining()
        val total = balance.total?.let { "총 ${formatLeaveDays(it)}일 · " }.orEmpty()
        Text("${total}사용 ${formatLeaveDays(balance.used)}일", Modifier.testTag("leave-summary-${balance.type}"),
            style = MaterialTheme.typography.bodyMedium, color = secondary)
        if (balance.carried > 0) {
            Text("이월 ${formatLeaveDays(balance.carried)}일 포함", style = MaterialTheme.typography.bodySmall,
                color = ThemeState.accentColor.readableOn(GroupedCard))
        }
        if (balance.portions.isNotEmpty()) {
            Text(balance.portions.entries.joinToString(" · ") { (type, days) -> "$type ${formatLeaveDays(days)}일" },
                Modifier.testTag("leave-portions-${balance.type}"),
                style = MaterialTheme.typography.bodySmall, color = secondary)
        }
    }
}

@Composable
private fun LeaveHistoryRow(period: LeaveHistoryPeriod, index: Int, open: Boolean, today: LocalDate, toggle: () -> Unit) {
    val palette = ThemeState.palette
    val secondary = palette.textSecondary.readableOn(GroupedCard)
    Row(Modifier.fillMaxWidth().testTag("leave-history-$index")
        .semantics { stateDescription = if (open) "펼쳐짐" else "접힘" }
        .clickable(role = Role.Button, onClickLabel = if (open) "사용일 접기" else "사용일 펼치기", onClick = toggle)
        .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LeaveBadge(period.type)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(period.label, style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary.readableOn(GroupedCard))
            val total = period.total
            val allowance = total?.let { "총 ${formatLeaveDays(it)}일 중 " }.orEmpty()
            Text("$allowance${formatLeaveDays(period.used)}일 사용", style = MaterialTheme.typography.bodySmall,
                color = if (total != null && period.used > total) palette.plannerError.readableOn(GroupedCard) else secondary)
        }
        Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null,
            modifier = Modifier.size(22.dp), tint = secondary)
    }
    if (open) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val lines = period.entries.map {
                "${it.day.format(leaveDate)} · ${leaveName(it.type)} ${formatLeaveDays(it.days)}일" +
                    if (it.day > today) " (예정)" else ""
            }.ifEmpty { period.days.map { it.format(leaveDate) } }
            lines.forEachIndexed { dayIndex, line ->
                Text(line, Modifier.testTag("leave-date-$index-$dayIndex"),
                    style = MaterialTheme.typography.bodyMedium, color = secondary)
            }
        }
    }
}
