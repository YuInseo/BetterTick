package com.bettertick.ui.screens.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bettertick.data.model.ShiftDetection
import com.bettertick.data.model.Task
import com.bettertick.data.model.shiftKindName
import com.bettertick.data.model.shiftKindOn
import com.bettertick.ui.screens.calendar.OptionCard
import com.bettertick.ui.screens.calendar.OptionNavRow
import com.bettertick.ui.screens.calendar.OptionPage
import com.bettertick.ui.screens.tasks.Workplace
import com.bettertick.ui.screens.tasks.components.ShiftRotationDialog
import com.bettertick.ui.screens.tasks.components.shiftColor
import com.bettertick.ui.theme.GroupedCard
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.readableOn
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun WorkplaceScheduleScreen(
    workplace: Workplace,
    workplaces: List<Workplace>,
    tasks: List<Task>,
    onBack: () -> Unit,
    onRegister: (suspend (List<Task>) -> Unit)?,
    today: LocalDate = LocalDate.now()
) {
    val reference = today.coerceAtLeast(workplace.start ?: LocalDate.MIN).coerceAtMost(workplace.end ?: LocalDate.MAX)
    var monthKey by rememberSaveable(workplace.id) { mutableStateOf(YearMonth.from(reference).toString()) }
    val month = YearMonth.parse(monthKey)
    val rows = remember(workplace, workplaces, month, tasks) { workplaceScheduleDays(workplace, workplaces, month, tasks) }
    var choosingStart by rememberSaveable { mutableStateOf(false) }
    var startKey by rememberSaveable { mutableStateOf<String?>(null) }
    var notice by rememberSaveable { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    OptionPage("근무 스케줄", onBack) {
        Text(workplace.name, style = MaterialTheme.typography.titleMedium)
        Text("재직 기간에 해당하는 달력의 근무 일정이에요.", style = MaterialTheme.typography.bodySmall,
            color = ThemeState.palette.textSecondary.readableOn(ThemeState.palette.background))
        OptionCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { monthKey = month.minusMonths(1).toString() }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "이전 달")
                }
                Text("${month.year}년 ${month.monthValue}월", Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleSmall)
                IconButton(onClick = { monthKey = month.plusMonths(1).toString() }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "다음 달")
                }
            }
        }
        if (onRegister != null) OptionCard {
            if (pending) {
                Text("근무 일정을 저장하고 있어요", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
            } else {
                OptionNavRow("주·야·비·휴 반복 등록", subtitle = "시작일과 순서를 정해 시간 없는 일정으로 추가") { choosingStart = true }
            }
        }
        if (rows.isEmpty()) OptionCard {
            Text("이 달에 표시할 근무가 없어요", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
        }
        rows.forEach { row ->
            OptionCard {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(row.date.format(scheduleDateFormat), style = MaterialTheme.typography.labelLarge)
                    row.shifts.forEach { task ->
                        val kind = task.shiftKindOn(row.date)
                        val time = task.dueDate?.toDate()?.toInstant()?.atZone(ZoneId.systemDefault())?.toLocalTime()
                        val hours = time?.takeUnless { it == LocalTime.MIDNIGHT }?.let {
                            val end = it.plusMinutes(task.durationMinutes.toLong())
                            "${it.format(scheduleTimeFormat)}–${end.format(scheduleTimeFormat)}" +
                                if (task.durationMinutes >= 1440 || end.isBefore(it)) " (다음 날)" else ""
                        }
                        Text(listOfNotNull(shiftKindName(kind), hours).joinToString(" · "),
                            color = (shiftColor(kind) ?: ThemeState.palette.textPrimary).readableOn(GroupedCard),
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
    if (choosingStart && onRegister != null) {
        val selectedMonthDate = month.atDay(today.dayOfMonth.coerceAtMost(month.lengthOfMonth()))
        WorkStartPickerDialog(initial = selectedMonthDate.coerceAtLeast(workplace.start ?: LocalDate.MIN).coerceAtMost(workplace.end ?: LocalDate.MAX),
            title = "반복 시작일", onDismiss = { choosingStart = false }, onPick = { date ->
                choosingStart = false
                if (workplaceForSchedule(workplaces, date)?.id == workplace.id) startKey = date.toString()
                else notice = "이 회사의 근무 기간 안에서 시작일을 골라주세요."
            })
    }
    if (onRegister != null) startKey?.let { key ->
        ShiftRotationDialog(
            detection = ShiftDetection(LocalDate.parse(key), emptyList(), emptyList()),
            onDismiss = { startKey = null },
            onApply = { start, pattern, end ->
                startKey = null
                when (val plan = planWorkplaceRotation(workplace.id, workplaces, tasks, start, pattern, end)) {
                    is WorkplaceRotationPlan.Blocked -> notice = plan.message
                    is WorkplaceRotationPlan.Ready -> {
                        pending = true
                        scope.launch {
                            try {
                                onRegister(plan.tasks)
                                monthKey = YearMonth.from(start).toString()
                                notice = "근무 스케줄을 달력에 등록했어요."
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                notice = "근무 스케줄을 등록하지 못했어요. 연결 상태를 확인하고 다시 시도해주세요."
                            } finally {
                                pending = false
                            }
                        }
                    }
                }
            }
        )
    }
    notice?.let { message ->
        AlertDialog(onDismissRequest = { notice = null }, title = { Text("근무 스케줄") }, text = { Text(message) },
            confirmButton = { TextButton(onClick = { notice = null }) { Text("확인") } })
    }
}

private val scheduleDateFormat = DateTimeFormatter.ofPattern("M월 d일 EEEE", Locale.KOREAN)
private val scheduleTimeFormat = DateTimeFormatter.ofPattern("HH:mm")
