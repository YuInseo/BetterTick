package com.bettertick.ui.screens.more

import com.bettertick.data.model.formatLeaveDays
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.filled.Add
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import com.bettertick.ui.components.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettertick.ui.screens.calendar.OptionCard
import com.bettertick.ui.screens.calendar.OptionNavRow
import com.bettertick.ui.screens.calendar.OptionPage
import com.bettertick.ui.screens.calendar.OptionSwitchRow
import com.bettertick.ui.screens.calendar.zoneCityName
import com.bettertick.ui.screens.calendar.zoneOffsetLabel
import com.bettertick.ui.screens.tasks.SmartList
import com.bettertick.ui.screens.tasks.SmartListPrefs
import com.bettertick.ui.screens.tasks.SmartVisibility
import com.bettertick.ui.screens.tasks.SwipeAction
import com.bettertick.ui.screens.tasks.LeavePeriod
import com.bettertick.ui.screens.tasks.LeavePrefs
import com.bettertick.ui.screens.tasks.TaskListPrefs
import com.bettertick.ui.theme.AppPrefs
import com.bettertick.ui.theme.DefaultDueDate
import com.bettertick.ui.theme.GroupedBackground
import com.bettertick.ui.theme.GroupedCard
import com.bettertick.ui.theme.controlOn
import com.bettertick.ui.theme.readableOn
import com.bettertick.ui.theme.TextPrimary
import com.bettertick.ui.theme.TextSecondary
import com.bettertick.ui.theme.TextTertiary
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.TimeFormat
import java.time.DayOfWeek
import java.time.ZoneId

/** Row showing a value that opens a dropdown of choices. */
@Composable
fun <T> OptionChoiceRow(
    title: String,
    subtitle: String? = null,
    value: T,
    options: List<T>,
    label: (T) -> String,
    onPick: (T) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { open = true }
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val stacked = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f || label(value).length > 13
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp, color = TextPrimary)
                if (stacked) Text(label(value), fontSize = 14.sp, color = TextSecondary.readableOn(GroupedCard))
                if (subtitle != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(subtitle, fontSize = 12.sp, color = TextTertiary.readableOn(GroupedCard), lineHeight = 17.sp)
                }
            }
            if (!stacked) Text(label(value), fontSize = 14.sp, color = TextSecondary.readableOn(GroupedCard))
            Icon(Icons.Default.KeyboardArrowDown, null, tint = TextTertiary.controlOn(GroupedCard), modifier = Modifier.size(20.dp))
        }
        Box(Modifier.align(Alignment.TopEnd)) {
            DropdownMenu(
                expanded = open,
                onDismissRequest = { open = false },
                modifier = Modifier.background(GroupedCard)
            ) {
                options.forEach { o ->
                    val sel = o == value
                    DropdownMenuItem(
                        text = { Text(label(o), color = if (sel) ThemeState.accentColor.readableOn(GroupedCard) else TextPrimary) },
                        trailingIcon = { if (sel) Icon(Icons.Default.Check, null, tint = ThemeState.accentColor.controlOn(GroupedCard)) },
                        onClick = { onPick(o); open = false }
                    )
                }
            }
        }
    }
}

// ── 설정 > 스마트 목록 ─────────────────────────────────────────────────────

@Composable
fun SmartListSettingsScreen(onBack: () -> Unit) {
    OptionPage(title = "스마트 목록", onBack = onBack) {
        OptionCard {
            SmartList.entries.forEach { s ->
                OptionChoiceRow(
                    title = s.label,
                    value = SmartListPrefs.visibility[s] ?: SmartVisibility.SHOW,
                    options = SmartVisibility.entries,
                    label = { it.label },
                    onPick = { SmartListPrefs.update(s, it) }
                )
            }
        }
        Text(
            "왼쪽 메뉴에 표시할 스마트 목록을 고릅니다. '비어 있지 않으면 표시'는 할일이 있을 때만 보입니다.",
            fontSize = 13.sp, color = TextTertiary, lineHeight = 18.sp,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
    }
}

// ── 설정 > 날짜 & 시간 ────────────────────────────────────────────────────

@Composable
fun DateTimeSettingsScreen(onBack: () -> Unit, onOpenTimeZone: () -> Unit) {
    val context = LocalContext.current
    val zone = remember { ZoneId.systemDefault().id }
    OptionPage(title = "날짜 & 시간", onBack = onBack) {
        OptionCard {
            OptionChoiceRow(
                title = "주 시작 요일",
                value = AppPrefs.weekStart,
                options = listOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.SATURDAY),
                label = {
                    when (it) {
                        DayOfWeek.MONDAY -> "월요일"
                        DayOfWeek.SATURDAY -> "토요일"
                        else -> "일요일"
                    }
                },
                onPick = AppPrefs::updateWeekStart
            )
            OptionChoiceRow(
                title = "시간 형식",
                value = AppPrefs.timeFormat,
                options = TimeFormat.entries,
                label = { it.label },
                onPick = AppPrefs::updateTimeFormat
            )
        }
        OptionCard {
            OptionNavRow("시간대", value = "${zoneCityName(zone)}, ${zoneOffsetLabel(zone)}", onClick = onOpenTimeZone)
        }
        OptionCard {
            OptionChoiceRow(
                title = "기본 알림",
                subtitle = "시간이 있는 새 할일에 자동으로 설정됩니다.",
                value = AppPrefs.defaultReminder,
                options = listOf(-1, 0, 5, 15, 30, 60, 1440),
                label = ::reminderOffsetLabel,
                onPick = AppPrefs::updateDefaultReminder
            )
            OptionSwitchRow(
                title = "종일 할일 알림",
                subtitle = "날짜만 있는 새 할일도 당일에 알려줍니다.",
                checked = AppPrefs.allDayReminder,
                onCheckedChange = AppPrefs::updateAllDayReminder
            )
            OptionChoiceRow(
                title = "종일 할일 알림 시간",
                value = AppPrefs.allDayReminderMinutes,
                options = (5..22).flatMap { listOf(it * 60, it * 60 + 30) },
                label = { m -> AppPrefs.formatTime(java.time.LocalTime.of(m / 60, m % 60)) },
                onPick = { m ->
                    AppPrefs.updateAllDayReminderMinutes(m)
                    // Re-arm existing all-day reminders at the new time.
                    if (com.bettertick.widget.WidgetServiceLocator.isInitialized) runCatching {
                        com.bettertick.reminder.ReminderScheduler.syncAll(
                            context, com.bettertick.widget.WidgetServiceLocator.tasksCache.value
                        )
                    }
                }
            )
        }
    }
}

private fun reminderOffsetLabel(m: Int): String = when {
    m < 0 -> "없음"
    m == 0 -> "정시"
    m % 1440 == 0 -> "${m / 1440}일 전"
    m % 60 == 0 -> "${m / 60}시간 전"
    else -> "${m}분 전"
}

// ── 설정 > 사운드 & 알림 ──────────────────────────────────────────────────

@Composable
fun SoundSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var ringtoneName by remember { mutableStateOf(ringtoneTitle(context, AppPrefs.reminderRingtone)) }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result ->
        @Suppress("DEPRECATION")
        val uri: Uri? = result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        if (result.data != null) {
            AppPrefs.updateReminderRingtone(uri?.toString())
            ringtoneName = ringtoneTitle(context, uri?.toString())
        }
    }
    OptionPage(title = "사운드 & 알림", onBack = onBack) {
        OptionCard {
            OptionNavRow("알림 권한", value = "시스템 설정") {
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(intent) }
            }
            OptionNavRow("알림 벨소리", value = ringtoneName) {
                val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                    putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                    putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "알림 벨소리")
                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                    AppPrefs.reminderRingtone?.let { putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it)) }
                }
                runCatching { picker.launch(intent) }
            }
        }
        OptionCard {
            OptionSwitchRow(
                title = "완료 효과음",
                subtitle = "할일을 완료하면 짧은 소리를 냅니다.",
                checked = AppPrefs.completionSound,
                onCheckedChange = AppPrefs::updateCompletionSound
            )
            OptionSwitchRow(
                title = "완료 시 진동",
                checked = AppPrefs.completionVibrate,
                onCheckedChange = AppPrefs::updateCompletionVibrate
            )
        }
        OptionCard {
            OptionSwitchRow(
                title = "매일 알림",
                subtitle = "매일 정해진 시간에 오늘의 할일을 알려줍니다.",
                checked = AppPrefs.dailySummary,
                onCheckedChange = {
                    AppPrefs.updateDailySummary(it)
                    com.bettertick.reminder.ReminderScheduler.scheduleDailySummary(context)
                }
            )
            if (AppPrefs.dailySummary) {
                OptionChoiceRow(
                    title = "알림 시간",
                    value = AppPrefs.dailySummaryMinutes,
                    options = (5..22).map { it * 60 },
                    label = { m -> AppPrefs.formatTime(java.time.LocalTime.of(m / 60, m % 60)) },
                    onPick = {
                        AppPrefs.updateDailySummaryMinutes(it)
                        com.bettertick.reminder.ReminderScheduler.scheduleDailySummary(context)
                    }
                )
            }
        }
    }
}

private fun ringtoneTitle(context: android.content.Context, uri: String?): String {
    if (uri == null) return "기본 알림음"
    if (uri.isEmpty()) return "무음"
    return runCatching { RingtoneManager.getRingtone(context, Uri.parse(uri))?.getTitle(context) }
        .getOrNull() ?: "사용자 지정"
}

// ── 설정 > 일반 ──────────────────────────────────────────────────────────

enum class SettingsCategory(val route: String, val title: String) {
    WORKPLACES("settings_workplaces", "근무지"),
    LEAVE("settings_leave", "휴가 설정"),
    PAY("salary_settings", "월급 · 가계부"),
    SHIFTS("settings_shifts", "근무 블록 색상"),
    COLORS("settings_colors", "내 색상"),
    SWIPES("settings_swipes", "스와이프 동작"),
    VARIABLES("settings_variables", "메모 변수");
    val availableInPlanner: Boolean get() = this != LEAVE && this != SHIFTS
}

@Composable
internal fun SettingsCategoryScreen(
    category: SettingsCategory,
    onBack: () -> Unit,
    onOpenLeave: (String, java.time.LocalDate) -> Unit = { _, _ -> },
    workplaceTasks: List<com.bettertick.data.model.Task> = emptyList(),
    onRegisterWorkplaceShifts: (suspend (List<com.bettertick.data.model.Task>) -> Unit)? = null
) {
    when (category) {
        SettingsCategory.WORKPLACES -> WorkplacesScreen(onBack, workplaceTasks, onRegisterWorkplaceShifts)
        SettingsCategory.LEAVE -> LeaveOverviewScreen(onBack, onOpenLeave)
        SettingsCategory.PAY -> SalarySettingsScreen(onBack)
        SettingsCategory.VARIABLES -> com.bettertick.ui.screens.tasks.components.NoteVariableSettings(onBack)
        SettingsCategory.SHIFTS -> OptionPage(category.title, onBack) {
            SettingsHint("근무 종류를 눌러 달력, 위젯, 할 일 목록에 표시할 색을 고르세요.")
            OptionCard {
                var open by rememberSaveable { mutableStateOf<String?>(null) }
                LeavePrefs.COLOR_KINDS.forEach { kind ->
                    ShiftColorRow(kind, expanded = open == kind) { open = if (open == kind) null else kind }
                }
            }
        }
        SettingsCategory.COLORS -> OptionPage(category.title, onBack) {
            SettingsHint("목록, 태그, 습관, 달력, 근무 블록과 테마에 함께 쓸 색을 모아두세요.")
            OptionCard { UserColorsManager() }
            SettingsHint("색을 누르면 목록에서 뺄 수 있어요. 이미 적용한 색은 유지돼요.")
        }
        SettingsCategory.SWIPES -> OptionPage(category.title, onBack) {
            SettingsHint("할 일을 밀었을 때 나타나는 버튼을 순서대로 정해요.")
            SettingsSectionLabel("오른쪽으로 밀 때")
            SwipeChoices(TaskListPrefs.swipeRight, TaskListPrefs::updateSwipeRight)
            SettingsSectionLabel("왼쪽으로 밀 때")
            SwipeChoices(TaskListPrefs.swipeLeft, TaskListPrefs::updateSwipeLeft)
        }
    }
}

@Composable
private fun SettingsHint(text: String) {
    Text(text, fontSize = 13.sp, color = TextSecondary.readableOn(GroupedBackground), lineHeight = 19.sp,
        modifier = Modifier.padding(horizontal = 4.dp))
}

@Composable
private fun SwipeChoices(actions: List<SwipeAction>, update: (Int, SwipeAction) -> Unit) {
    OptionCard {
        actions.forEachIndexed { index, action ->
            OptionChoiceRow(
                title = "버튼 ${index + 1}", value = action, options = SwipeAction.entries,
                label = { it.label }, onPick = { update(index, it) }
            )
        }
    }
}

@Composable
private fun LeaveOverviewScreen(onBack: () -> Unit, onOpenLeave: (String, java.time.LocalDate) -> Unit) {
    // Viewing a previous employer's history must not redirect these shortcuts to its rules.
    val workplace = LeavePrefs.currentWorkplace
    if (LeavePrefs.editingId != workplace.id) {
        LaunchedEffect(workplace.id) { LeavePrefs.selectEditing(workplace.id) }
        return
    }
    val day = LeavePrefs.referenceDay()
    OptionPage(SettingsCategory.LEAVE.title, onBack) {
        SettingsSectionLabel(workplace.name)
        OptionCard {
            LeaveKinds.forEach { type ->
                LeaveSummaryRow(type, day) { onOpenLeave(type, day) }
            }
        }
        SettingsHint("휴가별로 지급 주기와 일수, 이월 여부를 정해요.")
        SettingsSectionLabel("달력 표시")
        OptionCard {
            OptionSwitchRow(
                title = "스케줄 보기 버튼",
                subtitle = "달력 왼쪽 아래에서 남은 휴가를 바로 확인해요.",
                checked = LeavePrefs.showScheduleButton,
                onCheckedChange = LeavePrefs::updateShowScheduleButton
            )
        }
    }
}

@Composable
fun GeneralSettingsScreen(
    onOpenCategory: (SettingsCategory) -> Unit,
    onBack: () -> Unit,
    onExportTasks: (() -> Unit)? = null,
    /** Gets the picked CSV's text; returns how many tasks were added. */
    onImportTasks: ((String) -> Int)? = null
) {
    val importContext = LocalContext.current
    val importPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null || onImportTasks == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            importContext.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
        }.getOrNull()
        val message = when {
            text == null -> "파일을 읽지 못했습니다"
            else -> onImportTasks(text).let { n ->
                if (n > 0) "할일 ${n}개를 가져왔습니다" else "가져올 새 할일이 없습니다"
            }
        }
        android.widget.Toast.makeText(importContext, message, android.widget.Toast.LENGTH_LONG).show()
    }
    val tabs = listOf(
        "tasks" to "할일", "calendar" to "캘린더", "matrix" to "아이젠하워 매트릭스",
        "focus" to "뽀모도로", "habits" to "습관", "money" to "가계부"
    )
    OptionPage(title = "일반", onBack = onBack) {
        SettingsSectionLabel("앱 기본 설정")
        OptionCard {
            OptionChoiceRow(
                title = "시작 화면",
                value = AppPrefs.startTab,
                options = tabs.map { it.first },
                label = { key -> tabs.firstOrNull { it.first == key }?.second ?: key },
                onPick = AppPrefs::updateStartTab
            )
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("언어", fontSize = 16.sp, color = TextPrimary)
                Text("한국어 (시스템)", fontSize = 14.sp, color = TextSecondary.readableOn(GroupedCard))
            }
        }
        SettingsSectionLabel("할 일")
        OptionCard {
            OptionChoiceRow(
                title = "새 할 일의 기본 날짜",
                value = AppPrefs.defaultDueDate,
                options = DefaultDueDate.entries,
                label = { it.label },
                onPick = AppPrefs::updateDefaultDueDate
            )
            OptionSwitchRow(
                title = "새 할 일을 맨 위에 추가",
                subtitle = "사용자 지정 정렬에 적용돼요.",
                checked = AppPrefs.newTaskOnTop,
                onCheckedChange = AppPrefs::updateNewTaskOnTop
            )
            OptionNavRow(SettingsCategory.SWIPES.title) { onOpenCategory(SettingsCategory.SWIPES) }
        }
        SettingsSectionLabel("메모")
        OptionCard {
            OptionNavRow(SettingsCategory.VARIABLES.title, subtitle = "월급이나 날짜를 메모에 연결해요.") {
                onOpenCategory(SettingsCategory.VARIABLES)
            }
            OptionSwitchRow(
                title = "하위 페이지 유지",
                subtitle = "할 일을 다시 열면 마지막으로 보던 페이지가 열려요.",
                checked = AppPrefs.reopenLastSubPage,
                onCheckedChange = AppPrefs::updateReopenLastSubPage
            )
        }
        if (onExportTasks != null || onImportTasks != null) {
            SettingsSectionLabel("데이터")
            OptionCard {
                if (onExportTasks != null) {
                    OptionNavRow("할 일 내보내기", value = "CSV", onClick = onExportTasks)
                }
                if (onImportTasks != null) {
                    OptionNavRow("할 일 가져오기", value = "CSV") {
                        importPicker.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel"))
                    }
                }
            }
        }
    }
}

// ── 설정 > 내 색상 ────────────────────────────────────────────────

/** 내 색상: add with the color picker, tap one to delete it. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun UserColorsManager() {
    var adding by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<Int?>(null) }
    val circle = androidx.compose.foundation.shape.CircleShape
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier
                .size(36.dp)
                .background(TextTertiary.copy(alpha = 0.18f), circle)
                .clickable { adding = true },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Add, contentDescription = "색 추가", tint = ThemeState.accentColor.controlOn(GroupedCard))
        }
        com.bettertick.ui.theme.UserColors.colors.forEach { argb ->
            Box(
                Modifier
                    .size(36.dp)
                    .background(androidx.compose.ui.graphics.Color(argb), circle)
                    .clickable { removing = argb }
            )
        }
    }
    if (adding) {
        com.bettertick.ui.screens.calendar.CustomColorDialog(
            initial = ThemeState.accentColor,
            onDismiss = { adding = false },
            onConfirm = { com.bettertick.ui.theme.UserColors.add(it); adding = false }
        )
    }
    removing?.let { argb ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { removing = null },
            icon = { Box(Modifier.size(28.dp).background(androidx.compose.ui.graphics.Color(argb), circle)) },
            title = { Text("이 색을 내 색상에서 뺄까요?") },
            text = { Text("${com.bettertick.ui.theme.UserColors.hex(argb)} · 이미 이 색을 쓰는 목록·태그 등은 그대로입니다.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    com.bettertick.ui.theme.UserColors.remove(argb); removing = null
                }) { Text("삭제") }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { removing = null }) { Text("취소") } }
        )
    }
}

// ── 설정 > 회사와 근무 > 근무 블록 색상 ───────────────────────────────────────────

private val ShiftColorChoices: List<Long> = listOf(
    0xFFE5483F, 0xFFF2994A, 0xFFF2C94C, 0xFF8BC34A, 0xFF35B36A, 0xFF26A69A,
    0xFF2D9CDB, 0xFF4772FA, 0xFF5C6BC0, 0xFFAB6CEF, 0xFFE0567A, 0xFF8A94A6
)

/** One shift kind: its name and current color; tapping opens the swatches. */
@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun ShiftColorRow(kind: String, expanded: Boolean, onToggle: () -> Unit) {
    val circle = androidx.compose.foundation.shape.CircleShape
    val current = com.bettertick.ui.screens.tasks.components.shiftColor(kind) ?: ThemeState.accentColor
    val custom = LeavePrefs.shiftColors.containsKey(kind)
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                com.bettertick.data.model.shiftKindName(kind),
                fontSize = 16.sp, color = TextPrimary, modifier = Modifier.weight(1f)
            )
            if (custom) {
                Text("직접 선택", fontSize = 13.sp, color = TextSecondary.readableOn(GroupedCard))
                Spacer(Modifier.width(10.dp))
            }
            Box(Modifier.size(22.dp).background(current, circle))
            Spacer(Modifier.width(8.dp))
            Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                null, tint = TextSecondary.controlOn(GroupedCard), modifier = Modifier.size(20.dp))
        }
        if (expanded) {
            val choices = ShiftColorChoices +
                com.bettertick.ui.theme.UserColors.colors.map { it.toLong() and 0xFFFFFFFFL }.filterNot { it in ShiftColorChoices }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                maxItemsInEachRow = 6,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center
            ) {
                choices.forEach { argb ->
                    val c = Color(argb)
                    val label = com.bettertick.ui.theme.UserColors.hex(argb.toInt())
                    Box(
                        Modifier.size(48.dp).clip(circle)
                            .selectable(selected = c == current, role = Role.RadioButton) {
                                LeavePrefs.updateShiftColor(kind, argb.toInt())
                            }
                            .semantics { contentDescription = label }
                            .padding(7.dp).background(c, circle),
                        contentAlignment = Alignment.Center
                    ) {
                        if (c == current) {
                            Icon(Icons.Default.Check, null, tint = Color.White.readableOn(c), modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
            Text(
                "기본 색으로",
                fontSize = 14.sp,
                color = (if (custom) ThemeState.accentColor else TextTertiary).readableOn(GroupedCard),
                modifier = Modifier
                    .clickable(enabled = custom) { LeavePrefs.updateShiftColor(kind, null) }
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            )
        }
    }
}

// ── 설정 > 회사와 근무 > 휴가 설정 ────────────────────────────────────────────────

private fun daysLabel(type: String, days: Int): String {
    if (days <= 0) return "설정 안 함"
    return when (LeavePrefs.periodOf(type)) {
        LeavePeriod.MONTH -> "월 ${days}일"
        LeavePeriod.YEAR -> "연 ${days}일"
        LeavePeriod.SERVICE_YEAR -> "근속 연차당 ${days}일"
        LeavePeriod.NONE -> "총 ${days}일"
    }
}

@Composable
private fun LeaveSummaryRow(type: String, today: java.time.LocalDate, onClick: () -> Unit) {
    val q = LeavePrefs.quota(type, today)
    val carried = LeavePrefs.carriedIn(type, today)
    val used = LeavePrefs.used(type, today)
    val custom = when (LeavePrefs.periodOf(type)) {
        LeavePeriod.NONE -> false
        LeavePeriod.SERVICE_YEAR -> LeavePrefs.serviceQuota(type, LeavePrefs.serviceYear(today)) != null
        else -> LeavePrefs.yearQuota(type, today.year) != null
    }
    val remaining = LeavePrefs.remainingLabel(type, today)
    val detail = listOfNotNull(
        LeavePrefs.periodName(type, today),
        if (LeavePrefs.isAuto(type)) "자동 계산" else null,
        if (custom) "기간별 설정" else null,
        if (LeavePrefs.carryEnabled(type, today) == true) "이월 사용" else null
    ).joinToString(" · ")
    val total = when {
        carried > 0 -> "총 ${formatLeaveDays(q + carried)}일"
        remaining != null && q == 0 -> "0일"
        else -> daysLabel(type, q)
    }
    val usage = when {
        remaining != null -> "$total · ${formatLeaveDays(used)}일 사용"
        used > 0 -> "${formatLeaveDays(used)}일 사용"
        else -> null
    }
    OptionNavRow(type, value = remaining ?: "일수 설정",
        subtitle = listOfNotNull(detail, usage).joinToString("\n"), onClick = onClick)
}

/** One leave kind: 주기, 기본 일수 and optional 연도별 일수. */
@Composable
fun LeaveTypeSettingsScreen(type: String, selectedDay: java.time.LocalDate? = null, onBack: () -> Unit) {
    // The balance sheet can open a different period from the current one.
    val today = selectedDay ?: LeavePrefs.referenceDay()
    var editBase by remember { mutableStateOf(false) }
    var editYear by remember { mutableStateOf<Int?>(null) }
    var editServiceYear by remember { mutableStateOf<Int?>(null) }
    var pickWorkStart by remember { mutableStateOf(false) }
    var pickRedDay by remember { mutableStateOf(false) }
    var showEarned by remember { mutableStateOf(false) }
    var editWeight by remember { mutableStateOf<String?>(null) }
    val period = LeavePrefs.periodOf(type)
    val base = LeavePrefs.baseQuota(type)
    val auto = LeavePrefs.isAuto(type)
    // In auto mode the user's own number is added on top of what was earned.
    val ownLabel = when {
        auto -> "추가 일수"
        period == LeavePeriod.NONE -> "총 일수"
        else -> "기본 일수"
    }

    OptionPage(title = "$type · ${LeavePrefs.editing.name}", onBack = onBack) {
        if (LeavePrefs.workplaceOn(today)?.id == LeavePrefs.editingId) {
            LeavePrefs.carryEnabled(type, today)?.let { enabled ->
                OptionCard {
                    OptionSwitchRow(
                        title = "남은 휴가 이월",
                        subtitle = "${LeavePrefs.periodName(type, today)}부터 남은 일수만 다음 기간에 더해요.",
                        checked = enabled,
                        onCheckedChange = { LeavePrefs.updateCarry(type, today, it) }
                    )
                }
            }
        }
        if (type == "지휴") {
            OptionCard {
                OptionSwitchRow(
                    title = "빨간날 근무로 자동 계산",
                    subtitle = "한국 달력의 공휴일·대체공휴일에 주간/야간/당직/일근 근무를 하면 그날마다 지휴가 생깁니다 (근무별 일수는 아래에서). 그날 휴가를 쓰면 세지 않습니다.",
                    checked = LeavePrefs.autoJihyu,
                    onCheckedChange = { LeavePrefs.updateAutoJihyu(it) }
                )
                if (auto) {
                    OptionSwitchRow(
                        title = "일요일도 빨간날로",
                        subtitle = "끄면 공휴일 근무만 셉니다.",
                        checked = LeavePrefs.includeSunday,
                        onCheckedChange = { LeavePrefs.updateIncludeSunday(it) }
                    )
                    OptionSwitchRow(
                        title = "토요일도 빨간날로",
                        subtitle = "켜면 토요일 근무도 지휴로 셉니다.",
                        checked = LeavePrefs.includeSaturday,
                        onCheckedChange = { LeavePrefs.updateIncludeSaturday(it) }
                    )
                    LeavePrefs.WEIGHT_KINDS.forEach { kind ->
                        OptionNavRow(
                            "빨간날 ${com.bettertick.data.model.shiftKindName(kind)} 근무",
                            value = "지휴 ${LeavePrefs.weightOf(kind)}일"
                        ) { editWeight = kind }
                    }
                    val earnedNow = LeavePrefs.earnedDaysIn(today)
                    OptionNavRow(
                        "${LeavePrefs.periodName(type, today)} 빨간날 근무",
                        value = "${earnedNow.size}번 · 지휴 ${LeavePrefs.earnedIn(today)}일"
                    ) { showEarned = !showEarned }
                    if (showEarned) {
                        if (earnedNow.isEmpty()) {
                            Text(
                                "아직 빨간날 근무가 없습니다.",
                                fontSize = 13.sp, color = TextTertiary,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                            )
                        }
                        earnedNow.forEach { (d, kind) ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${d.monthValue}월 ${d.dayOfMonth}일 (${koDow(d.dayOfWeek)})",
                                    fontSize = 14.sp, color = TextPrimary, modifier = Modifier.weight(1f)
                                )
                                Text(
                                    listOfNotNull(
                                        LeavePrefs.redDayName(d),
                                        com.bettertick.data.model.shiftKindName(kind) + " +${LeavePrefs.weightOf(kind)}일",
                                        if (d.isAfter(java.time.LocalDate.now())) "예정" else null
                                    ).joinToString(" · "),
                                    fontSize = 13.sp, color = androidx.compose.ui.graphics.Color(0xFFE5483F)
                                )
                            }
                        }
                    }
                    OptionNavRow(
                        "빨간날 직접 지정",
                        value = LeavePrefs.redOverrides.size.takeIf { it > 0 }?.let { "${it}일" }
                    ) { pickRedDay = true }
                }
            }
            if (auto && LeavePrefs.redOverrides.isNotEmpty()) {
                OptionCard {
                    LeavePrefs.redOverrides.entries.sortedBy { it.key }.forEach { (d, red) ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${d.year}년 ${d.monthValue}월 ${d.dayOfMonth}일 (${koDow(d.dayOfWeek)})",
                                fontSize = 14.sp, color = TextPrimary, modifier = Modifier.weight(1f)
                            )
                            Text(
                                if (red) "빨간날로" else "빨간날 아님",
                                fontSize = 13.sp,
                                color = if (red) androidx.compose.ui.graphics.Color(0xFFE5483F) else TextSecondary
                            )
                            androidx.compose.material3.TextButton(onClick = { LeavePrefs.setRedOverride(d, null) }) {
                                Text("되돌리기", color = ThemeState.accentColor, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
        OptionCard {
            OptionChoiceRow(
                title = "주기",
                subtitle = when (period) {
                    LeavePeriod.MONTH -> "매달 1일에 다시 채워집니다."
                    LeavePeriod.YEAR -> "매년 1월 1일에 다시 채워집니다."
                    LeavePeriod.SERVICE_YEAR -> "근무 시작일부터 1년씩 계산하고, 매년 시작일에 다시 채워집니다."
                    LeavePeriod.NONE -> "다시 채워지지 않고 전체 사용 일수로 셉니다."
                },
                value = period,
                options = LeavePeriod.entries,
                label = { it.label },
                onPick = { LeavePrefs.updatePeriod(type, it) }
            )
            OptionNavRow(
                "근무 시작일",
                subtitle = "'${LeavePrefs.editing.name}'의 근무 시작일 · 이 회사의 모든 휴가에 쓰이며, 시작일 기준 주기를 고른 항목에 적용됩니다.",
                value = LeavePrefs.workStartDate?.toString() ?: "설정 안 함"
            ) { pickWorkStart = true }
            if (period == LeavePeriod.SERVICE_YEAR && LeavePrefs.serviceYear(today) > 0) {
                Text(
                    "${LeavePrefs.periodName(type, today)} · ${LeavePrefs.serviceRangeLabel(LeavePrefs.serviceYear(today))}",
                    fontSize = 12.sp, color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }
            OptionNavRow(ownLabel, value = daysLabel(type, base)) { editBase = true }
        }

        val q = LeavePrefs.quota(type, today)
        val carried = LeavePrefs.carriedIn(type, today)
        val used = LeavePrefs.used(type, today)
        Text(
            (if (auto) "빨간날 근무 ${LeavePrefs.earnedIn(today)}일" +
                (if (q - LeavePrefs.earnedIn(today) > 0) " + 추가 ${q - LeavePrefs.earnedIn(today)}일" else "") + " · " else "") +
                (if (carried > 0) "이월 ${formatLeaveDays(carried)}일 · " else "") +
                "${LeavePrefs.periodName(type, today)} ${formatLeaveDays(used)}일 사용" +
                (when {
                    period == LeavePeriod.SERVICE_YEAR && LeavePrefs.workStartDate == null -> " · 근무 시작일을 설정하세요."
                    period == LeavePeriod.SERVICE_YEAR && LeavePrefs.serviceYear(today) == 0 -> " · 시작일 이후부터 계산됩니다."
                    LeavePrefs.remaining(type, today) != null -> " · ${formatLeaveDays(q + carried)}일 중 ${LeavePrefs.remainingLabel(type, today)}"
                    else -> " · 일수를 정하면 남은 일수가 표시됩니다."
                }),
            fontSize = 13.sp, color = TextSecondary,
            modifier = Modifier.padding(horizontal = 20.dp)
        )

        if (period == LeavePeriod.SERVICE_YEAR) {
            Text("근속 연차별 일수", fontSize = 13.sp, color = TextSecondary,
                modifier = Modifier.padding(start = 20.dp, top = 6.dp))
            OptionCard {
                val selectedYear = LeavePrefs.serviceYear(today)
                val now = java.time.LocalDate.now()
                val currentYear = if (LeavePrefs.workplaceOn(now)?.id == LeavePrefs.editingId) LeavePrefs.serviceYear(now) else 0
                val years = (1..maxOf(5, selectedYear + 3, currentYear)).toSet() + LeavePrefs.serviceQuotas[type].orEmpty().keys
                years.sorted().forEach { year ->
                    val value = LeavePrefs.serviceQuota(type, year)
                    OptionNavRow(
                        "${year}년차" + when (year) {
                            currentYear -> " (현재)"
                            selectedYear -> " (선택)"
                            else -> ""
                        },
                        subtitle = LeavePrefs.serviceRangeLabel(year) ?: "근무 시작일을 설정하면 기간이 표시됩니다.",
                        value = value?.let { "${it}일" } ?: if (base > 0) "기본값 · ${base}일" else "미설정"
                    ) { editServiceYear = year }
                }
            }
            Text("1년차·2년차 지급 일수를 따로 정할 수 있어요. 비워 두면 기본 일수를 사용합니다. 0일도 설정할 수 있어요.",
                fontSize = 13.sp, color = TextTertiary, lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 20.dp))
        } else if (period != LeavePeriod.NONE) {
            Text(
                "연도별 일수",
                fontSize = 13.sp, color = TextSecondary,
                modifier = Modifier.padding(start = 20.dp, top = 6.dp)
            )
            OptionCard {
                val set = LeavePrefs.yearQuotas[type].orEmpty().keys
                val years = ((today.year - 1)..(today.year + 3)).toSet() + set
                years.sorted().forEach { y ->
                    val v = LeavePrefs.yearQuota(type, y)
                    OptionNavRow(
                        "${y}년" + if (y == java.time.LocalDate.now().year) " (올해)" else "",
                        value = v?.let { daysLabel(type, it) } ?: "기본값 · ${daysLabel(type, base)}"
                    ) { editYear = y }
                }
            }
            Text(
                "해마다 일수가 다르면 그 해만 따로 입력하세요. 비워 두면 기본 일수를 씁니다." +
                    if (period == LeavePeriod.MONTH) " (매달 주기는 그 해의 달마다 적용됩니다.)" else "",
                fontSize = 13.sp, color = TextTertiary, lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }

    if (pickWorkStart) {
        WorkStartPickerDialog(
            initial = LeavePrefs.workStartDate,
            onDismiss = { pickWorkStart = false },
            onPick = { LeavePrefs.updateWorkStartDate(it); pickWorkStart = false }
        )
    }
    editServiceYear?.let { year ->
        LeaveDaysDialog(
            title = "${year}년차 $type 일수",
            initial = LeavePrefs.serviceQuota(type, year),
            zeroIsAllowance = true,
            clearLabel = "기본값 사용",
            onDismiss = { editServiceYear = null },
            onConfirm = { LeavePrefs.updateServiceQuota(type, year, it); editServiceYear = null }
        )
    }
    if (editBase) {
        LeaveDaysDialog(
            title = "$type $ownLabel",
            initial = base,
            clearLabel = null,
            onDismiss = { editBase = false },
            onConfirm = { LeavePrefs.updateQuota(type, it ?: 0); editBase = false }
        )
    }
    editWeight?.let { kind ->
        LeaveDaysDialog(
            title = "빨간날 ${com.bettertick.data.model.shiftKindName(kind)} 근무 1번에 지휴",
            initial = LeavePrefs.weightOf(kind),
            clearLabel = null,
            onDismiss = { editWeight = null },
            onConfirm = { LeavePrefs.updateWeight(kind, it ?: 0); editWeight = null }
        )
    }
    if (pickRedDay) {
        RedDayPickerDialog(
            onDismiss = { pickRedDay = false },
            onPick = { d ->
                LeavePrefs.setRedOverride(d, !LeavePrefs.isRedDay(d))
                pickRedDay = false
            }
        )
    }
    editYear?.let { y ->
        LeaveDaysDialog(
            title = "${y}년 $type 일수",
            initial = LeavePrefs.yearQuota(type, y),
            clearLabel = "기본값 사용",
            onDismiss = { editYear = null },
            onConfirm = { LeavePrefs.updateYearQuota(type, y, it); editYear = null }
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun WorkStartPickerDialog(
    initial: java.time.LocalDate?,
    onDismiss: () -> Unit,
    onPick: (java.time.LocalDate) -> Unit,
    title: String = "근무 시작일",
    /** Optional third button, e.g. "재직 중" to clear a 퇴사일. */
    clearLabel: String? = null,
    onClear: (() -> Unit)? = null
) {
    com.bettertick.update.ProtectEditFromUpdate()
    val state = androidx.compose.material3.rememberDatePickerState(
        initialSelectedDateMillis = initial?.atStartOfDay(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
    )
    val picked = state.selectedDateMillis?.let {
        java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate()
    }
    androidx.compose.material3.DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            androidx.compose.material3.TextButton(enabled = picked != null, onClick = { picked?.let(onPick) }) {
                Text("설정")
            }
        },
        dismissButton = {
            Row {
                if (clearLabel != null && onClear != null) {
                    androidx.compose.material3.TextButton(onClick = onClear) { Text(clearLabel) }
                }
                androidx.compose.material3.TextButton(onClick = onDismiss) { Text("취소") }
            }
        }
    ) {
        androidx.compose.material3.DatePicker(
            state = state,
            title = { Text(title, modifier = Modifier.padding(start = 24.dp, top = 16.dp)) }
        )
    }
}

private fun koDow(d: DayOfWeek): String = "월화수목금토일"[d.value - 1].toString()

/** Pick a day to flip between 빨간날 and not — for holidays the table misses. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun RedDayPickerDialog(onDismiss: () -> Unit, onPick: (java.time.LocalDate) -> Unit) {
    com.bettertick.update.ProtectEditFromUpdate()
    val state = androidx.compose.material3.rememberDatePickerState()
    val picked = state.selectedDateMillis?.let {
        java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate()
    }
    androidx.compose.material3.DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            androidx.compose.material3.TextButton(
                enabled = picked != null,
                onClick = { picked?.let(onPick) }
            ) {
                Text(
                    when {
                        picked == null -> "날짜 선택"
                        LeavePrefs.isRedDay(picked) -> "빨간날 아님으로"
                        else -> "빨간날로 지정"
                    },
                    color = ThemeState.accentColor
                )
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text("취소", color = TextSecondary) }
        },
        colors = androidx.compose.material3.DatePickerDefaults.colors(containerColor = GroupedCard)
    ) {
        androidx.compose.material3.DatePicker(
            state = state,
            title = {
                Text(
                    "회사 휴일·새로 생긴 공휴일 등을 지정하세요",
                    fontSize = 13.sp, color = TextSecondary,
                    modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)
                )
            }
        )
    }
}

/** Number entry (0–365). [clearLabel] adds a button that answers null. */
@Composable
private fun LeaveDaysDialog(
    title: String,
    initial: Int?,
    clearLabel: String?,
    zeroIsAllowance: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (Int?) -> Unit
) {
    com.bettertick.update.ProtectEditFromUpdate()
    var text by remember { mutableStateOf(initial?.takeIf { zeroIsAllowance || it > 0 }?.toString() ?: "") }
    val value = text.toIntOrNull()
    val valid = text.isEmpty() || (value != null && value in 0..365)
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, color = TextPrimary) },
        text = {
            Column {
                androidx.compose.material3.OutlinedTextField(
                    value = text,
                    onValueChange = { v -> text = v.filter { it.isDigit() }.take(3) },
                    singleLine = true,
                    suffix = { Text("일") },
                    placeholder = { Text(if (zeroIsAllowance) "지급 일수 (0일 가능)" else "0 = 설정 안 함") },
                    isError = !valid,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                    )
                )
                if (clearLabel != null) {
                    Spacer(Modifier.height(4.dp))
                    androidx.compose.material3.TextButton(onClick = { onConfirm(null) }) {
                        Text(clearLabel, color = ThemeState.accentColor)
                    }
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(
                enabled = valid,
                onClick = { onConfirm(value ?: 0) }
            ) { Text("저장", color = ThemeState.accentColor) }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text("취소", color = TextSecondary) }
        },
        containerColor = GroupedCard
    )
}
