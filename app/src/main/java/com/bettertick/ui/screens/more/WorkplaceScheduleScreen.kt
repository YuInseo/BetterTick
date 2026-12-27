package com.bettertick.ui.screens.more

import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.bettertick.data.model.ShiftDetection
import com.bettertick.data.model.Task
import com.bettertick.data.model.shiftKindName
import com.bettertick.ui.screens.calendar.OptionCard
import com.bettertick.ui.screens.calendar.OptionNavRow
import com.bettertick.ui.screens.calendar.OptionPage
import com.bettertick.ui.screens.tasks.Workplace
import com.bettertick.ui.screens.tasks.components.ShiftRotationDialog
import com.bettertick.ui.screens.tasks.components.shiftColor
import com.bettertick.ui.theme.GroupedBackground
import com.bettertick.ui.theme.GroupedCard
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.readableOn
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A new lookup must never leave the previous employer's shortcut tappable. */
@Composable
internal fun rememberUpcomingRoster(
    workplace: Workplace, workplaces: List<Workplace>, today: LocalDate, tasks: List<Task>
): UpcomingRoster {
    val lookupKey = remember(workplace, workplaces, today, tasks) { Any() }
    var upcoming by remember(lookupKey) { mutableStateOf(UpcomingRoster()) }
    LaunchedEffect(lookupKey) {
        upcoming = withContext(Dispatchers.Default) { upcomingRoster(workplace, workplaces, today, tasks) }
    }
    return upcoming
}

@Composable
internal fun WorkplaceScheduleScreen(
    workplace: Workplace,
    workplaces: List<Workplace>,
    tasks: List<Task>,
    onBack: () -> Unit,
    onRegister: (suspend (List<Task>) -> Unit)?,
    today: LocalDate = LocalDate.now()
) {
    val reference = remember(workplace, workplaces, today) { rosterReferenceDay(workplace, workplaces, today) }
    var monthKey by rememberSaveable(workplace.id, workplace.start, workplace.end) {
        mutableStateOf(YearMonth.from(reference).toString())
    }
    val month = YearMonth.parse(monthKey)
    val rows = remember(workplace, workplaces, month, tasks) {
        workplaceScheduleDays(workplace, workplaces, month, tasks).map { it.toRosterDay() }
    }
    val upcoming = rememberUpcomingRoster(workplace, workplaces, today, tasks)
    var selectedKind by rememberSaveable(workplace.id, workplace.start, workplace.end) { mutableStateOf<String?>(null) }
    var dateKey by rememberSaveable(workplace.id, workplace.start, workplace.end) { mutableStateOf<String?>(null) }
    fun showMonth(target: YearMonth, selected: LocalDate? = null) {
        monthKey = target.toString()
        selectedKind = null
        dateKey = selected?.toString()
    }

    // Never widen a filtered copy if sync removes the selected shift while this screen is open.
    val kind = selectedKind
    val date = dateKey?.let { LocalDate.parse(it) }
    val visible = remember(rows, kind, date) { filterRoster(rows, kind, date) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var choosingStart by rememberSaveable { mutableStateOf(false) }
    var startKey by rememberSaveable { mutableStateOf<String?>(null) }
    var notice by rememberSaveable { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf(false) }
    if (pending) com.bettertick.update.ProtectEditFromUpdate()
    val scope = rememberCoroutineScope()

    // OptionPage draws its own surfaces. The host can still supply black LocalContentColor in dark mode.
    val pageInk = ThemeState.palette.textPrimary.readableOn(GroupedBackground)
    val cardInk = ThemeState.palette.textPrimary.readableOn(GroupedCard)
    val actionInk = ThemeState.accentColor.readableOn(GroupedBackground, 4.65f)
    val arrowColors = IconButtonDefaults.iconButtonColors(
        contentColor = cardInk, disabledContentColor = cardInk.copy(alpha = .38f)
    )
    OptionPage("근무 스케줄", onBack) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(workplace.name, style = MaterialTheme.typography.titleMedium, color = pageInk)
                Text(workplace.rangeLabel, style = MaterialTheme.typography.bodySmall,
                    color = ThemeState.palette.textSecondary.readableOn(GroupedBackground))
            }
            if (month != YearMonth.from(reference)) {
                TextButton(onClick = { showMonth(YearMonth.from(reference)) }) {
                    Text(if (reference == today) "이번 달" else "재직 기간으로", color = actionInk)
                }
            }
        }
        UpcomingRosterCards(upcoming) { target -> showMonth(YearMonth.from(target.date), target.date) }
        OptionCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    colors = arrowColors,
                    enabled = month > (workplace.start?.let { YearMonth.from(it) } ?: YearMonth.of(1900, 1)),
                    onClick = { showMonth(month.minusMonths(1)) }
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "이전 달")
                }
                Text("${month.year}년 ${month.monthValue}월", Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cardInk)
                IconButton(
                    colors = arrowColors,
                    enabled = month < (workplace.end?.let { YearMonth.from(it) } ?: YearMonth.of(2100, 12)),
                    onClick = { showMonth(month.plusMonths(1)) }
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "다음 달")
                }
            }
            if (rows.isNotEmpty()) {
                WorkplaceRosterCalendar(
                    month, rows, today, kind, date,
                    onKind = { selectedKind = it; dateKey = null },
                    onDate = { dateKey = it?.toString() }
                )
            }
        }
        if (onRegister != null) OptionCard {
            if (pending) {
                Text("근무 일정을 저장하고 있어요", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = cardInk)
            } else {
                OptionNavRow("주·야·비·휴 반복 등록", subtitle = "근무 패턴과 종료일을 정해 종일 일정으로 추가") { choosingStart = true }
            }
        }
        if (visible.isEmpty()) OptionCard {
            if (kind != null || date != null) {
                Text("선택한 조건에 맞는 근무가 없어요.", Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = cardInk)
                TextButton(onClick = { dateKey = null; selectedKind = null }, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text("선택 해제", color = ThemeState.accentColor.readableOn(GroupedCard))
                }
            } else {
                Text("이 달에 표시할 근무가 없어요", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = cardInk)
            }
        } else {
            val title = when {
                date != null -> "${date.monthValue}월 ${date.dayOfMonth}일 근무"
                kind != null -> "${shiftKindName(kind)} 일정 · ${visible.size}일"
                else -> "전체 일정 · ${visible.size}일"
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = pageInk)
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(rosterText(month, visible)))
                    if (Build.VERSION.SDK_INT < 33) {
                        Toast.makeText(context, "근무표를 복사했어요.", Toast.LENGTH_SHORT).show()
                    }
                }) { Text(if (kind == null && date == null) "근무표 복사" else "선택 일정 복사", color = actionInk) }
            }
        }
        visible.forEach { row ->
            OptionCard {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(row.date.format(scheduleDateFormat), style = MaterialTheme.typography.labelLarge, color = cardInk)
                    row.shifts.forEach { shift ->
                        Text(shift.label, color = (shiftColor(shift.kind) ?: ThemeState.palette.textPrimary)
                            .readableOn(GroupedCard), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
    if (choosingStart && onRegister != null) {
        val selectedMonthDate = date ?: if (YearMonth.from(reference) == month) reference else month.atDay(1)
        WorkStartPickerDialog(initial = selectedMonthDate.coerceAtLeast(workplace.start ?: LocalDate.MIN).coerceAtMost(workplace.end ?: LocalDate.MAX),
            title = "반복 시작일", onDismiss = { choosingStart = false }, onPick = { date ->
                choosingStart = false
                if (workplaceForSchedule(workplaces, date)?.id == workplace.id) startKey = date.toString()
                else notice = "이 회사의 근무 기간 안에서 시작일을 골라주세요."
            })
    }
    if (onRegister != null) startKey?.let { key ->
        val startDate = LocalDate.parse(key)
        ShiftRotationDialog(
            detection = ShiftDetection(startDate, emptyList(), emptyList()),
            workplaceEnd = workplaceScheduleEnd(workplace, workplaces, startDate),
            existingDays = remember(tasks) { manualShiftDays(tasks) },
            onDismiss = { startKey = null },
            onApply = { start, pattern, end ->
                when (val plan = planWorkplaceRotation(workplace.id, workplaces, tasks, start, pattern, end)) {
                    is WorkplaceRotationPlan.Blocked -> notice = plan.message
                    is WorkplaceRotationPlan.Ready -> {
                        startKey = null
                        pending = true
                        scope.launch {
                            try {
                                onRegister(plan.tasks)
                                showMonth(YearMonth.from(start))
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UpcomingRosterCards(
    upcoming: UpcomingRoster, embeddedOn: Color? = null, onDay: (RosterDay) -> Unit
) {
    val cards = listOfNotNull(
        upcoming.work?.let { "다음 근무" to it },
        upcoming.rest?.let { "다음 비번·휴무" to it }
    )
    if (cards.isEmpty()) return
    val surface = embeddedOn ?: GroupedCard
    val primary = ThemeState.palette.textPrimary.readableOn(surface)
    val secondary = ThemeState.palette.textSecondary.readableOn(surface)
    if (embeddedOn != null) {
        androidx.compose.material3.HorizontalDivider(
            Modifier.padding(horizontal = 16.dp), color = secondary.copy(alpha = .16f)
        )
    }
    FlowRow(
        Modifier.fillMaxWidth(),
        maxItemsInEachRow = if (LocalDensity.current.fontScale > 1.25f) 1 else 2,
        horizontalArrangement = Arrangement.spacedBy(if (embeddedOn == null) 10.dp else 0.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        cards.forEach { (title, day) ->
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(surface)
                    .testTag(if (day == upcoming.work) "work-next-duty" else "work-next-rest")
                    .clickable(role = Role.Button, onClickLabel = if (embeddedOn != null) "근무와 휴가 편집" else "해당 날짜 보기") { onDay(day) }
                    .padding(horizontal = if (embeddedOn == null) 12.dp else 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = secondary)
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp), tint = secondary)
                }
                Text(
                    buildAnnotatedString {
                        append(day.date.format(upcomingDateFormat))
                        day.kinds.forEachIndexed { index, kind ->
                            append(if (index == 0) " · " else "·")
                            val ink = (shiftColor(kind) ?: primary).readableOn(surface)
                            withStyle(SpanStyle(color = ink)) { append(shiftKindName(kind)) }
                        }
                    },
                    style = MaterialTheme.typography.titleSmall, color = primary
                )
            }
        }
    }
}

private val upcomingDateFormat = DateTimeFormatter.ofPattern("M/d (E)", Locale.KOREAN)
private val scheduleDateFormat = DateTimeFormatter.ofPattern("M월 d일 EEEE", Locale.KOREAN)
