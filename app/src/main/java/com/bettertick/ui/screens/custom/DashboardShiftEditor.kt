package com.bettertick.ui.screens.custom

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bettertick.data.model.*
import com.bettertick.data.repository.canRemoveDashboardShift
import com.bettertick.ui.screens.tasks.components.leaveColor
import com.bettertick.ui.screens.tasks.components.shiftColor
import com.bettertick.ui.theme.*
import com.bettertick.util.DateUtils.formatDayOfWeek
import com.bettertick.util.DateUtils.toLocalDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val shiftOptions = (SHIFT_KINDS + "당직").distinct()
private val shiftClock = DateTimeFormatter.ofPattern("HH:mm")

private fun Task.shiftHours(): String? {
    val start = dueDate?.toLocalDateTime()?.toLocalTime() ?: return null
    if (start == LocalTime.MIDNIGHT) return null
    val end = start.plusMinutes(durationMinutes.toLong())
    return if (durationMinutes <= 0) start.format(shiftClock)
    else "${start.format(shiftClock)}–${end.format(shiftClock)}"
}

private fun leaveCaption(type: String?) = when (type) {
    null -> "휴가 없음"
    "연차" -> "연가"
    else -> type
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DashboardShiftEditor(
    day: LocalDate,
    tasks: List<Task>,
    onDismiss: () -> Unit,
    onOpenTask: (Task, LocalDate?) -> Unit,
    onBalances: (LocalDate) -> Unit,
    onSave: suspend (original: Task?, kind: String, leave: String?) -> Unit,
    onRemove: suspend (Task) -> Unit
) {
    // Freeze the selection until dismissal. A sync must not silently replace the task
    // being edited with a different shift (or turn an edit into a new registration).
    val shifts = remember(day) { dashboardShifts(tasks, day) }
    val others = remember(tasks, day) {
        val shiftIds = shifts.mapTo(mutableSetOf()) { it.id }
        tasks.filter { it.id !in shiftIds && it.occursOn(day) && !it.abandonedOn(day) }
            .sortedBy { it.dueDate?.toLocalDateTime()?.toLocalTime() }
    }
    var selectedId by rememberSaveable(day) { mutableStateOf(shifts.firstOrNull()?.id) }
    val original = shifts.find { it.id == selectedId } ?: shifts.firstOrNull()
    val hasChildren = remember(tasks, original?.id) {
        original != null && original.id.isNotBlank() && tasks.any { it.parentId == original.id }
    }
    val removalBlocked = remember(original, hasChildren, day) {
        when {
            original == null -> null
            hasChildren && original.repeatRule.isNullOrBlank() ->
                "연결된 하위 할 일을 보호하기 위해 여기서는 삭제할 수 없어요. 상세 보기에서 확인해 주세요."
            !original.canRemoveDashboardShift(day) ->
                "완료 내역이나 메모 등 연결된 기록을 보호하기 위해 삭제할 수 없어요. 상세 보기에서 확인해 주세요."
            else -> null
        }
    }
    val removalNotice = if (hasChildren)
        "이 날짜의 근무와 휴가만 삭제하고, 연결된 하위 할 일도 이날만 건너뛰어요. 다른 날짜는 유지돼요."
    else "선택한 근무와 해당 휴가 기록이 삭제돼요. 다른 날짜는 유지돼요."
    val hours = original?.shiftHours()
    val originalKind = original?.let { shiftKind(it.shiftKindOn(day)) }
    val originalLeave = original?.dashboardLeave(day)
    var kind by rememberSaveable(day, original?.id, originalKind) { mutableStateOf(originalKind.orEmpty()) }
    var leave by rememberSaveable(day, original?.id, originalLeave) { mutableStateOf(originalLeave) }
    var confirmRemove by remember(day, original) { mutableStateOf(false) }
    var confirmRest by remember(day, original) { mutableStateOf<String?>(null) }
    var busy by remember(day) { mutableStateOf(false) }
    var error by remember(day, original?.id) { mutableStateOf<String?>(null) }
    val canSave = kind in shiftOptions && (kind in WORK_SHIFT_KINDS || leave == null) &&
        (kind != originalKind || leave != originalLeave)

    val scope = rememberCoroutineScope()
    fun submit(failure: String, operation: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                operation()
            } catch (cancelled: CancellationException) {
                busy = false
                throw cancelled
            } catch (cause: Exception) {
                error = when (cause) {
                    is com.google.firebase.firestore.FirebaseFirestoreException -> "저장 상태를 확인할 수 없어요. 네트워크 연결을 확인한 뒤 다시 시도해 주세요."
                    is IllegalArgumentException, is IllegalStateException -> cause.message ?: failure
                    else -> failure
                }
                busy = false
                return@launch
            }
            onDismiss()
        }
    }
    fun open(task: Task) {
        if (busy) return
        onDismiss()
        onOpenTask(task, day.takeUnless { task.repeatRule.isNullOrBlank() })
    }

    val date = "${day.year}년 ${day.monthValue}월 ${day.dayOfMonth}일 (${day.formatDayOfWeek()})"
    val accent = ThemeState.accentColor.readableOn(DarkSurface)
    val secondary = TextSecondary.readableOn(DarkSurface)
    val danger = OverdueRed.readableOn(DarkSurface)
    val typography = MaterialTheme.typography
    ModalBottomSheet(
        onDismissRequest = { if (!busy) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true,
            confirmValueChange = { !busy || it != SheetValue.Hidden }),
        containerColor = DarkSurface, contentColor = TextPrimary
    ) {
        Column(Modifier.fillMaxWidth().weight(1f, fill = false)
            .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(date, modifier = Modifier.weight(1f).semantics { heading() },
                    style = typography.titleLarge, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss, enabled = !busy) { Icon(Icons.Outlined.Close, "닫기") }
            }
            if (shifts.size > 1) {
                Text("수정할 근무 선택", style = typography.labelLarge, color = secondary)
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    shifts.forEachIndexed { index, shift ->
                        val code = shiftKind(shift.shiftKindOn(day))
                        val summary = listOfNotNull("${index + 1}. ${shiftKindName(code)}", shift.shiftHours() ?: "종일",
                            shift.dashboardLeave(day)?.let(::leaveCaption)).joinToString(" · ")
                        ShiftChoice(summary, shiftColor(code) ?: accent, shift.id == original?.id,
                            !busy, Modifier.fillMaxWidth().testTag("work-shift-${shift.id}")) {
                            selectedId = shift.id
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    Text(if (original == null) "근무 등록" else "근무 변경", style = typography.titleMedium)
                    val hint = when {
                        original == null -> "이 날짜에만 종일 일정으로 등록해요."
                        original.repeatRule.isNullOrBlank() -> hours ?: "종일"
                        else -> "반복 중 이 날짜만 변경 · ${hours ?: "종일"}"
                    }
                    Text(if (hours != null) "$hint · 기존 시간 유지" else hint,
                        style = typography.bodySmall, color = secondary)
                }
                if (original != null) TextButton(onClick = { open(original) }, enabled = !busy,
                    modifier = Modifier.testTag("work-detail")) { Text("상세 보기", color = accent) }
            }
            ShiftChoiceGrid(shiftOptions, kind, !busy, isLeave = false) { next ->
                error = null
                if (next == null || next == kind) return@ShiftChoiceGrid
                if (next !in WORK_SHIFT_KINDS && leave != null) confirmRest = next
                else kind = next
            }
            if (kind in WORK_SHIFT_KINDS || leave != null) {
                Text("휴가", style = typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
                Text(if (kind in WORK_SHIFT_KINDS) "전·후병가와 반차는 각각 4시간(0.5일)이에요."
                    else "이 날짜에 ${leaveCaption(leave)} 기록이 있어요.", style = typography.bodySmall,
                    color = secondary, modifier = Modifier.padding(bottom = 8.dp))
                ShiftChoiceGrid(
                    listOf(null) + if (kind in WORK_SHIFT_KINDS) SELECTABLE_LEAVE_TYPES else emptyList(),
                    leave, !busy, isLeave = true
                ) { choice ->
                    error = null
                    leave = choice
                }
            }
            TextButton(onClick = { onDismiss(); onBalances(day) }, enabled = !busy,
                modifier = Modifier.testTag("work-balances")) {
                Text("휴가 잔여·사용 내역", color = accent)
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = accent)
            }
            if (original != null) {
                if (removalBlocked != null) Text(removalBlocked, style = typography.bodySmall, color = secondary)
                else if (hasChildren) Text(removalNotice, style = typography.bodySmall, color = secondary)
                TextButton(onClick = { confirmRemove = true }, enabled = !busy && removalBlocked == null,
                    modifier = Modifier.testTag("work-remove")) {
                    Text("이 날짜의 근무 삭제", color = if (removalBlocked != null) secondary else danger)
                }
            }
            if (others.isNotEmpty()) {
                HorizontalDivider(color = DividerColor)
                Text("다른 일정", style = typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
                others.forEach { task ->
                    Row(Modifier.fillMaxWidth().clickable(enabled = !busy, role = Role.Button) { open(task) }
                        .heightIn(min = 48.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(task.title.ifBlank { "제목 없음" }, Modifier.weight(1f), style = typography.bodyMedium)
                        Text(task.shiftHours() ?: "종일", color = secondary, style = typography.bodySmall)
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = secondary)
                    }
                }
            }
        }
        error?.let {
            Text(it, Modifier.padding(horizontal = 20.dp).semantics { liveRegion = LiveRegionMode.Polite },
                color = danger, style = typography.bodyMedium)
        }
        Button(onClick = {
            val selected = kind
            val chosenLeave = leave
            submit("저장하지 못했어요. 다시 시도해 주세요.") { onSave(original, selected, chosenLeave) }
        }, enabled = canSave && !busy,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp).fillMaxWidth()
                .heightIn(min = 48.dp).testTag("work-save"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ThemeState.accentColor,
                contentColor = ThemeState.onAccentColor.readableOn(ThemeState.accentColor))) {
            Text(if (busy) "처리 중…" else if (original == null) "근무 등록" else "변경 저장")
        }
    }

    if (confirmRemove && original != null && removalBlocked == null) {
        val shift = listOfNotNull(shiftKindName(originalKind.orEmpty()), hours).joinToString(" · ")
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("이 날짜의 근무를 삭제할까요?") },
            text = { Text("$date\n$shift\n\n$removalNotice") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemove = false
                    submit("삭제하지 못했어요. 다시 시도해 주세요.") { onRemove(original) }
                }, enabled = !busy, modifier = Modifier.testTag("work-confirm-remove")) {
                    Text("근무 삭제", color = danger)
                }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("취소") } },
            containerColor = DarkSurface
        )
    }
    confirmRest?.let { next ->
        AlertDialog(
            onDismissRequest = { confirmRest = null },
            title = { Text("이 날짜의 휴가를 해제할까요?") },
            text = { Text("${if (next == "비") "비번으로" else "휴무로"} 변경하면 ${leaveCaption(leave)} 기록이 해제돼요. 저장할 때 적용됩니다.") },
            confirmButton = {
                TextButton(onClick = { kind = next; leave = null; confirmRest = null },
                    modifier = Modifier.testTag("work-confirm-clear")) { Text("해제 후 변경") }
            },
            dismissButton = { TextButton(onClick = { confirmRest = null }) { Text("취소") } },
            containerColor = DarkSurface
        )
    }
}

@Composable
private fun ShiftChoiceGrid(
    options: List<String?>, current: String?, enabled: Boolean, isLeave: Boolean, onSelect: (String?) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
        val columns = (maxWidth.value / (96 * LocalDensity.current.fontScale)).toInt().coerceIn(1, 3)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { code ->
                        val label = if (isLeave) leaveCaption(code) else shiftKindName(code.orEmpty())
                        val color = when {
                            code == null -> ThemeState.accentColor
                            isLeave -> leaveColor(code)
                            else -> shiftColor(code) ?: ThemeState.accentColor
                        }
                        val tag = if (isLeave) "work-leave-${code ?: "none"}" else "work-kind-$code"
                        ShiftChoice(label, color, current == code, enabled, Modifier.weight(1f).testTag(tag)) {
                            onSelect(code)
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun ShiftChoice(
    label: String, tint: Color, selected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    val fill = if (selected) ThemeState.palette.labelFill(tint) else DarkSurfaceVariant
    val ink = tint.readableOn(fill)
    Row(modifier.clip(shape).background(fill)
        .then(if (selected) Modifier.border(1.dp, ink, shape) else Modifier)
        .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
        .heightIn(min = 48.dp).padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically) {
        if (selected) Icon(Icons.Outlined.Check, null, tint = ink, modifier = Modifier.size(16.dp))
        else Spacer(Modifier.size(8.dp).background(tint.controlOn(fill), CircleShape))
        Text(label, color = if (selected) ink else TextPrimary.readableOn(fill),
            style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
    }
}
