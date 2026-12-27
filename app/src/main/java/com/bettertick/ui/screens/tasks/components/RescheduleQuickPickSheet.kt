package com.bettertick.ui.screens.tasks.components

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bettertick.data.model.Task
import com.bettertick.data.model.isSubtask
import com.bettertick.data.model.occursOn
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.labelFill
import com.bettertick.ui.theme.readableOn
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val shortDate = DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREAN)
private val shortTime = DateTimeFormatter.ofPattern("a h:mm", Locale.KOREAN)

/** Both the agenda and the task list keep the exact day that was swiped. */
@Composable
internal fun RescheduleQuickPickSheet(
    task: Task,
    occurrence: LocalDate?,
    onDismiss: () -> Unit,
    onUpdateTask: (Task) -> Unit,
    onSkipOccurrence: (Task, LocalDate) -> Unit,
    onMoveOccurrence: (Task, LocalDate, LocalDate) -> Unit
) {
    val prefs = LocalContext.current.getSharedPreferences(QUICK_DATE_PREFS, Context.MODE_PRIVATE)
    val now = remember(task.id, occurrence) { LocalDateTime.now() }
    val day = task.quickDay(occurrence, now.toLocalDate())
    val repeating = !task.repeatRule.isNullOrBlank()
    val time = task.dueDate?.toDate()?.toInstant()?.atZone(ZoneId.systemDefault())?.toLocalTime()
        ?.takeUnless { it == LocalTime.MIDNIGHT }
    val due = day?.atTime(time ?: LocalTime.MIDNIGHT)
    var pickedDay by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var pendingMove by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var picker by rememberSaveable { mutableStateOf<DateAction?>(null) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    val slots = remember(settings, editing) { List(QUICK_DATE_SLOTS) { prefs.dateSlot(it) } }
    fun update(next: Task) {
        if (next != task) onUpdateTask(next)
        onDismiss()
    }
    fun move(target: LocalDateTime) {
        if (repeating) {
            val destination = target.toLocalDate()
            if (day != null && destination != day) {
                if (task.occursOn(destination)) {
                    pendingMove = destination
                    return
                }
                onMoveOccurrence(task, day, destination)
            }
            onDismiss()
        } else update(task.withQuickDate(target))
    }
    val selected = picker
    val pending = pendingMove
    when {
        pending != null && day != null -> QuickDateCard({ pendingMove = null }) {
            val surface = ThemeState.palette.surface
            Text("같은 일정이 이미 있어요", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Text("${day.format(shortDate)} 일정을 옮기면 ${pending.format(shortDate)}에 ‘${task.title}’ 일정이 두 개가 돼요.")
            Row(Modifier.align(Alignment.End)) {
                TextButton(onClick = { pendingMove = null }) {
                    Text("취소", color = ThemeState.palette.textSecondary.readableOn(surface))
                }
                TextButton(onClick = {
                    onMoveOccurrence(task, day, pending)
                    onDismiss()
                }) {
                    Text("이날만 옮기기", color = ThemeState.accentColor.readableOn(surface))
                }
            }
        }
        settings -> QuickDateSettingsDialog(slots, editing, onEdit = { editing = it }, onAssign = { slot, action ->
            prefs.saveDateSlot(slot, action)
            editing = null
        }, onDismiss = { settings = false })
        selected != null && repeating && day != null -> DateOnlyCalendarDialog(
            initialDate = pickedDay ?: day,
            onDismiss = { pickedDay = null; picker = null },
            onConfirm = {
                pickedDay = it
                move(it.atTime(time ?: LocalTime.MIDNIGHT))
            }
        )
        selected != null && !repeating -> {
            var alarms by remember { mutableStateOf(task.reminders) }
            TaskDatePickerSheet(
                initialDate = day ?: now.toLocalDate(), initialTime = time,
                initialDurationMinutes = task.durationMinutes,
                initialReminders = task.reminders, onRemindersChosen = { alarms = it },
                openTimePicker = selected == DateAction.SMART,
                openRepeatPicker = selected == DateAction.REPEAT,
                onDismiss = { picker = null },
                onDelete = { update(task.withQuickDate(null)) },
                onConfirm = { date, at, duration, repeat, end ->
                    update(task.withQuickDate(date.atTime(at ?: LocalTime.MIDNIGHT), duration,
                        alarms, repeat.toRule(), end.toPersisted()))
                }
            )
        }
        else -> QuickDateCard(onDismiss) {
            val p = ThemeState.palette
            val secondary = p.textSecondary.readableOn(p.surface)
            val accent = ThemeState.accentColor.readableOn(p.surface)
            val hint = when {
                task.isSubtask -> "하위 할 일은 상위 할 일의 날짜를 따라가요."
                repeating && day == null -> "달력에서 옮길 날짜를 선택한 뒤 다시 시도해 주세요."
                else -> null
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(task.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(listOfNotNull(day?.format(shortDate) ?: "날짜 없음", time?.format(shortTime)).joinToString(" · "),
                        color = secondary, style = MaterialTheme.typography.bodyMedium)
                }
                if (hint == null) IconButton(onClick = { settings = true }) {
                    Icon(Icons.Outlined.Tune, "빠른 날짜 설정", tint = accent)
                }
            }
            Spacer(Modifier.height(14.dp))
            if (hint != null) {
                Text(hint, color = secondary)
            } else {
                if (repeating) {
                    Text("날짜 변경 · 이날만", color = accent, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                }
                val actions = dateActions(slots, repeating, day != null)
                val choose: (DateAction) -> Unit = { action ->
                    when (action) {
                        DateAction.DELETE -> update(task.withQuickDate(null))
                        DateAction.SKIP -> if (day != null) {
                            onSkipOccurrence(task, day)
                            onDismiss()
                        }
                        else -> {
                            val target = action.target(now, due)
                            if (target == null) picker = action else move(target)
                        }
                    }
                }
                val large = LocalDensity.current.fontScale > 1.25f
                val tiles = if (large) emptyList() else actions.take(3).takeWhile {
                    it.target(now, due) != null && it.label.length <= 6
                }
                if (tiles.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        tiles.forEach { action ->
                            val fill = p.labelFill(accent)
                            val target = requireNotNull(action.target(now, due))
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(fill)
                                    .dateAction({ choose(action) }, { settings = true }).padding(vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(action.label, style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold, color = accent.readableOn(fill))
                                Text(if (target.toLocalTime() != (time ?: LocalTime.MIDNIGHT)) target.format(shortTime)
                                    else "${target.monthValue}월 ${target.dayOfMonth}일",
                                    style = MaterialTheme.typography.bodySmall, color = secondary.readableOn(fill))
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                actions.drop(tiles.size).forEach { action ->
                    val target = action.target(now, due)
                    DateActionRow(action, detail = target?.let {
                        if (it.toLocalTime() != (time ?: LocalTime.MIDNIGHT))
                            "${it.format(shortDate)} · ${it.format(shortTime)}" else it.format(shortDate)
                    }, onLongClick = { settings = true }) { choose(action) }
                }
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                Text(if (hint == null) "취소" else "닫기", color = secondary)
            }
        }
    }
}

@Composable
private fun QuickDateCard(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val p = ThemeState.palette
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false
    )) {
        Box(Modifier.safeDrawingPadding().padding(16.dp)) {
            Surface(Modifier.widthIn(max = 392.dp).fillMaxWidth(), shape = RoundedCornerShape(24.dp),
                color = p.surface, contentColor = p.textPrimary) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, top = 20.dp,
                    end = 20.dp, bottom = 8.dp), content = content)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.dateAction(onClick: () -> Unit, onLongClick: (() -> Unit)? = null) =
    combinedClickable(role = Role.Button, onLongClick = onLongClick, onClick = onClick)

@Composable
private fun DateActionRow(
    action: DateAction?,
    detail: String? = null,
    active: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val p = ThemeState.palette
    val accent = ThemeState.accentColor.readableOn(p.surface)
    val icon = when (action) {
        null -> Icons.Outlined.Add
        DateAction.DELETE -> Icons.Outlined.EventBusy
        DateAction.SKIP -> Icons.Outlined.SkipNext
        DateAction.PICK_DATE, DateAction.CUSTOM -> Icons.Outlined.EditCalendar
        DateAction.REPEAT -> Icons.Outlined.Repeat
        else -> when (action.group) {
            DateActionGroup.TIME -> Icons.Outlined.Schedule
            DateActionGroup.DELAY -> Icons.Outlined.MoreTime
            else -> Icons.Outlined.Today
        }
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(12.dp))
        .dateAction(onClick, onLongClick).padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(action?.label ?: "바로가기 추가", color = if (active) accent else p.textPrimary)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall,
                color = p.textSecondary.readableOn(p.surface))
        }
        if (active) Icon(Icons.Outlined.Check, "선택됨", tint = accent)
    }
}

/** Pick one action per button, with up to three additional shortcuts. */
@Composable
private fun QuickDateSettingsDialog(
    slots: List<DateAction?>,
    editing: Int?,
    onEdit: (Int?) -> Unit,
    onAssign: (Int, DateAction?) -> Unit,
    onDismiss: () -> Unit
) {
    val back = { if (editing == null) onDismiss() else onEdit(null) }
    key(editing) {
        QuickDateCard(back) {
            val p = ThemeState.palette
            val accent = ThemeState.accentColor.readableOn(p.surface)
            val secondary = p.textSecondary.readableOn(p.surface)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (editing == null) "빠른 날짜 설정" else "동작 선택", Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                IconButton(onClick = back) { Icon(Icons.Outlined.Close, "닫기", tint = secondary) }
            }
            if (editing == null) {
                Text("버튼을 눌러 동작을 바꿔요. 일정에 맞는 버튼만 표시돼요.",
                    color = secondary, style = MaterialTheme.typography.bodyMedium)
                slots.forEachIndexed { index, action ->
                    if (index == 6) HorizontalDivider(Modifier.padding(vertical = 8.dp), color = secondary.copy(alpha = .18f))
                    DateActionRow(action) { onEdit(index) }
                }
            } else {
                TextButton(onClick = { onAssign(editing, null) }) {
                    Text(if (editing < 6) "기본값으로 되돌리기" else "바로가기 지우기", color = accent)
                }
                DateActionGroup.entries.forEach { group ->
                    Text(group.title, Modifier.padding(vertical = 8.dp), color = secondary,
                        style = MaterialTheme.typography.labelLarge)
                    DateAction.entries.filter { it.group == group }.forEach { action ->
                        DateActionRow(action, active = slots[editing] == action) { onAssign(editing, action) }
                    }
                }
            }
        }
    }
}
