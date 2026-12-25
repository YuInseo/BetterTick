package com.bettertick.ui.screens.calendar.components

import com.bettertick.data.model.formatLeaveDays
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.res.painterResource
import com.bettertick.R
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import com.bettertick.ui.screens.tasks.components.leaveColor
import com.bettertick.ui.theme.DividerColor
import com.bettertick.ui.theme.GroupedBackground
import com.bettertick.ui.theme.GroupedCard
import com.bettertick.ui.theme.plannerError
import com.bettertick.ui.theme.plannerSecondary
import com.bettertick.ui.theme.readableOn
import com.bettertick.ui.theme.labelFill
import com.bettertick.ui.theme.TextPrimary
import com.bettertick.ui.theme.TextTertiary
import com.bettertick.ui.theme.ThemeState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettertick.data.model.Task
import com.bettertick.ui.screens.tasks.LeavePeriod
import com.bettertick.ui.screens.tasks.LeavePrefs
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.delay

/** Shares the shift chips' allowances and usage; never stores a second balance. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaveBalanceMenu(tasks: List<Task>, onSettings: (String) -> Unit, modifier: Modifier = Modifier) {
    val palette = ThemeState.palette
    val secondary = palette.plannerSecondary
    val accent = ThemeState.accentColor.readableOn(GroupedCard)
    var expanded by rememberSaveable { mutableStateOf(false) }
    var today by remember { mutableStateOf(LocalDate.now()) }
    var monthKey by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    // Refresh across midnight and when a sleeping app resumes, without a background job.
    LaunchedEffect(Unit) {
        while (true) {
            today = LocalDate.now()
            delay(30_000)
        }
    }
    LaunchedEffect(tasks, today) { LeavePrefs.recount(tasks) }
    val types = listOf("병가", "연차", "지휴", "특휴")
    fun label(type: String) = if (type == "연차") "연가" else type

    val largeText = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.35f
    val caption = MaterialTheme.typography.bodySmall.copy(
        lineBreak = androidx.compose.ui.text.style.LineBreak.Heading, lineHeight = 17.sp
    )
    val scheduleLabel = "스케줄 보기"
    Box(modifier) {
        TooltipBox(
            positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
            tooltip = { PlainTooltip { Text(scheduleLabel) } },
            state = rememberTooltipState()
        ) {
            Surface(
                onClick = {
                    monthKey = YearMonth.from(today).toString()
                    expanded = true
                },
                modifier = Modifier.size(48.dp),
                shape = if (ThemeState.styleSkin.isCozy) RoundedCornerShape(18.dp) else CircleShape,
                color = palette.surface,
                border = BorderStroke(1.dp, accent.copy(alpha = .2f)),
                shadowElevation = 2.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painterResource(R.drawable.ic_schedule_summary), contentDescription = scheduleLabel,
                        tint = accent.readableOn(palette.surface), modifier = Modifier.size(25.dp)
                    )
                }
            }
        }
    }

    // 월별 총 일수 직접 입력: (type, a day in that month).
    // 기간별 총 일수 직접 입력: (type, a day in that period, period name for the title).
    var editMonthTotal by remember { mutableStateOf<Triple<String, LocalDate, String>?>(null) }

    if (expanded) {
        val month = YearMonth.parse(monthKey)
        val day = month.atDay(today.dayOfMonth.coerceAtMost(month.lengthOfMonth()))
        // Same look as the settings pages: page-colored sheet, rounded cards.
        ModalBottomSheet(
            onDismissRequest = { expanded = false },
            // Opens over half the screen; scroll (or drag up) for the rest.
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false),
            containerColor = GroupedBackground,
            dragHandle = { BottomSheetDefaults.DragHandle(color = TextTertiary.copy(alpha = 0.5f)) }
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "남은 휴가",
                    fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TextPrimary,
                    modifier = Modifier.padding(start = 4.dp)
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { monthKey = month.minusMonths(1).toString() }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "이전 달", tint = secondary)
                    }
                    Text(
                        "${month.year}년 ${month.monthValue}월",
                        fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { monthKey = month.plusMonths(1).toString() }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "다음 달", tint = secondary)
                    }
                }
                types.forEach { type ->
                    val labelFill = palette.labelFill(leaveColor(type))
                    val cycle = LeavePrefs.periodOn(type, day)
                    val period = when (cycle) {
                        null -> "근무지 없음"
                        LeavePeriod.MONTH -> "${month.monthValue}월"
                        LeavePeriod.YEAR -> "${month.year}년"
                        LeavePeriod.SERVICE_YEAR -> LeavePrefs.periodName(type, day)
                        LeavePeriod.NONE -> "전체 기간"
                    }
                    val left = LeavePrefs.remaining(type, day)
                    val used = LeavePrefs.used(type, day)
                    val carried = LeavePrefs.carriedIn(type, day)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(GroupedCard)
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    expanded = false
                                    LeavePrefs.workplaceOn(day)?.let { LeavePrefs.selectEditing(it.id) }
                                    onSettings(type)
                                }
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(label(type), style = MaterialTheme.typography.titleSmall,
                                    color = leaveColor(type).readableOn(labelFill),
                                    modifier = Modifier.background(labelFill, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp))
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    if (cycle == null) period
                                    else if (cycle == LeavePeriod.SERVICE_YEAR && !LeavePrefs.allowsMonthTotal(type, day)) period
                                    else if (left == null) "지급 일수 미설정 · 눌러서 설정"
                                    else "$period · 총 ${formatLeaveDays(left + used)}일 · 사용 ${formatLeaveDays(used)}일",
                                    style = caption, color = secondary
                                )
                                if (carried > 0) {
                                    Text("이월 ${formatLeaveDays(carried)}일 포함", color = accent, fontSize = 12.sp)
                                }
                            }
                            Text(
                                when {
                                    left == null -> "설정"
                                    left < 0 -> "${formatLeaveDays(-left)}일 초과"
                                    else -> "${formatLeaveDays(left)}일"
                                },
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    left == null -> accent
                                    left < 0 -> palette.plannerError
                                    else -> TextPrimary
                                }
                            )
                        }
                        if (LeavePrefs.allowsMonthTotal(type, day)) {
                            val manual = LeavePrefs.monthTotal(type, day)
                            Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(0.5.dp).background(DividerColor))
                            LeavePrefs.carryEnabled(type, day)?.let { enabled ->
                                val target = when (cycle) {
                                    LeavePeriod.YEAR -> "다음 해"
                                    LeavePeriod.SERVICE_YEAR -> "다음 근속 연도"
                                    else -> "다음 달"
                                }
                                val title = if (largeText) "${target}로 이월" else "남은 휴가를 ${target}로 이월"
                                Row(
                                    Modifier.fillMaxWidth().testTag("carry-$type")
                                        .semantics { contentDescription = "${label(type)} $title" }
                                        .toggleable(enabled, role = Role.Switch) { LeavePrefs.updateCarry(type, day, it) }
                                        .padding(horizontal = 18.dp).heightIn(min = 48.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(title, Modifier.weight(1f).padding(end = 8.dp), style = caption, fontSize = 13.sp,
                                        color = if (enabled) accent else TextPrimary)
                                    Switch(checked = enabled, onCheckedChange = null, colors = SwitchDefaults.colors(
                                        checkedTrackColor = accent,
                                        checkedThumbColor = GroupedCard,
                                        uncheckedTrackColor = palette.surfaceVariant,
                                        uncheckedThumbColor = secondary,
                                        uncheckedBorderColor = secondary.copy(alpha = .55f)
                                    ))
                                }
                            }
                            if (largeText && manual != null) {
                                Text("총 ${manual}일 직접 입력", Modifier.padding(horizontal = 18.dp),
                                    style = caption, color = secondary)
                            }
                            Row(
                                Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (largeText && manual != null) Spacer(Modifier.weight(1f))
                                else Text(
                                    when {
                                        manual != null -> "$period 총 ${manual}일 직접 입력함"
                                        largeText -> "자동 계산"
                                        else -> "$period 총 일수 자동 계산"
                                    },
                                    style = caption, color = secondary, modifier = Modifier.weight(1f)
                                )
                                if (manual != null) {
                                    TextButton(onClick = { LeavePrefs.updateMonthTotal(type, day, null) }) {
                                        Text("자동으로", color = secondary, fontSize = 13.sp)
                                    }
                                }
                                TextButton(onClick = { editMonthTotal = Triple(type, day, period) }) {
                                    Text(if (manual != null) "수정" else "직접 입력", color = accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
                if (LeavePrefs.autoJihyu) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(GroupedCard)
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "지휴 자동 계산 · ${LeavePrefs.periodOn("지휴", day)?.label ?: "근무지 없음"}",
                            fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary
                        )
                        Text(
                            "공휴일${if (LeavePrefs.includeSaturday) "·토요일" else ""}${if (LeavePrefs.includeSunday) "·일요일" else ""} 근무 기준 · 예정 근무 포함 · 휴가 사용일 제외",
                            fontSize = 12.sp, color = secondary
                        )
                        val manualJihyu = LeavePrefs.monthTotal("지휴", day)
                        Text(
                            if (manualJihyu != null) "직접 입력 ${manualJihyu}일 사용 중 · 자동 계산이면 ${LeavePrefs.earnedIn(day)}일"
                            else "자동 ${LeavePrefs.earnedIn(day)}일 + 추가 ${LeavePrefs.quota("지휴", day) - LeavePrefs.earnedIn(day)}일",
                            fontSize = 13.sp, color = secondary
                        )
                        // Which red days made up the 자동 days, so the number can be checked.
                        LeavePrefs.earnedDaysIn(day).forEach { (d, kind) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${d.monthValue}월 ${d.dayOfMonth}일 (${"월화수목금토일"[d.dayOfWeek.value - 1]}) " +
                                        "${LeavePrefs.redDayName(d) ?: "빨간날"} ${com.bettertick.data.model.shiftKindName(kind)}",
                                    fontSize = 13.sp, color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "+${LeavePrefs.weightOf(kind)}일" + if (d.isAfter(LocalDate.now())) " · 예정" else "",
                                    fontSize = 12.sp, color = leaveColor("지휴").readableOn(GroupedCard)
                                )
                            }
                        }
                    }
                }
                Text(
                    "이월을 켜면 선택한 기간부터 남은 일수가 다음 기간에 더해져요. 초과 사용한 일수는 넘어가지 않아요.",
                    fontSize = 12.sp, color = secondary,
                    modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                )
            }
        }
    }

    editMonthTotal?.let { (type, d, periodName) ->
        var text by remember(type, d) { mutableStateOf(LeavePrefs.monthTotal(type, d)?.toString() ?: "") }
        val value = text.toIntOrNull()
        AlertDialog(
            onDismissRequest = { editMonthTotal = null },
            containerColor = GroupedCard,
            title = { Text("$periodName 총 ${label(type)}", color = TextPrimary) },
            text = {
                Column {
                    Text("입력한 일수를 이월분까지 포함한 이 기간의 총 일수로 사용해요.", fontSize = 13.sp, color = secondary)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = text,
                        onValueChange = { v -> text = v.filter { it.isDigit() }.take(3) },
                        singleLine = true,
                        suffix = { Text("일") },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = value != null, onClick = {
                    LeavePrefs.updateMonthTotal(type, d, value)
                    editMonthTotal = null
                }) { Text("저장", color = if (value != null) accent else TextTertiary) }
            },
            dismissButton = { TextButton(onClick = { editMonthTotal = null }) { Text("취소", color = secondary) } }
        )
    }
}
