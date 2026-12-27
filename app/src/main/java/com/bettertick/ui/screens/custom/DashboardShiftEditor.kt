package com.bettertick.ui.screens.custom

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.bettertick.data.model.*
import com.bettertick.data.repository.canRemoveDashboardShift
import com.bettertick.ui.screens.more.shiftHours
import com.bettertick.ui.screens.tasks.LeavePrefs
import com.bettertick.ui.screens.tasks.components.leaveColor
import com.bettertick.ui.screens.tasks.components.shiftColor
import com.bettertick.ui.theme.*
import com.bettertick.util.DateUtils.formatDayOfWeek
import com.bettertick.util.DateUtils.toLocalDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate

private val shiftOptions = (SHIFT_KINDS + "당직").distinct()

private fun leaveCaption(type: String?) = when (type) {
    null -> "휴가 없음"
    "연차" -> "연가"
    else -> type
}

private fun shiftSelection(kind: String, leave: String?) =
    listOfNotNull(shiftKindName(kind), leave?.let(::leaveCaption)).joinToString(" · ")

/** One entry's weight. The ledger can merge concurrent entries on the same date. */
internal fun dashboardLeavePreview(task: Task?, day: LocalDate, type: String): String {
    val bucket = leaveCaption(leaveAllowanceType(type))
    val days = formatLeaveDays(LeavePrefs.leaveEntryDays(task, day, type))
    val hours = if (type in HALF_DAY_LEAVE_TYPES) " (4시간)" else ""
    return "이 근무 기준 · $bucket ${days}일$hours"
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
    onRemove: suspend (Task) -> Unit,
    onPeriod: (() -> Unit)? = null,
    initialShiftId: String? = null
) {
    com.bettertick.update.ProtectEditFromUpdate()
    // Freeze the selection until dismissal. A sync must not silently replace the task
    // being edited with a different shift (or turn an edit into a new registration).
    val shifts = remember(day) { dashboardShifts(tasks, day) }
    val others = remember(tasks, day) {
        val shiftIds = shifts.mapTo(mutableSetOf()) { it.id }
        tasks.filter { it.id !in shiftIds && it.occursOn(day) && !it.abandonedOn(day) }
            .sortedBy { it.dueDate?.toLocalDateTime()?.toLocalTime() }
    }
    var selectedId by rememberSaveable(day, initialShiftId) { mutableStateOf(initialShiftId ?: shifts.firstOrNull()?.id) }
    val original = shifts.find { it.id == selectedId }
    if (original == null && (selectedId != null || shifts.isNotEmpty())) {
        // A stale shortcut or a restored draft must never target a different task.
        AlertDialog(onDismissRequest = onDismiss, title = { Text("근무 일정이 변경됐어요") },
            text = { Text("근무표에서 해당 날짜를 다시 확인해 주세요.") },
            confirmButton = { TextButton(onClick = onDismiss) { Text("확인") } })
        return
    }
    val hasChildren = remember(tasks, original?.id) {
        original != null && original.id.isNotBlank() && tasks.any { it.parentId == original.id }
    }
    val removalBlocked = remember(original, hasChildren, day) {
        when {
            original == null -> null
            hasChildren && original.repeatRule.isNullOrBlank() ->
                "하위 할 일이 연결돼 있어요. 상세 보기에서 확인해 주세요."
            !original.canRemoveDashboardShift(day) ->
                "완료 내역이나 메모가 있는 근무는 여기서 삭제할 수 없어요."
            else -> null
        }
    }
    val removalNotice = if (hasChildren)
        "근무와 휴가는 이날만 삭제하고, 하위 할 일도 이날만 건너뛰어요."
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
    val dirty = kind != originalKind.orEmpty() || leave != originalLeave
    val canSave = dirty && kind in shiftOptions && (kind in WORK_SHIFT_KINDS || leave == null)
    val selection = shiftSelection(kind, leave)
    var discardAction by remember(day) { mutableStateOf<(() -> Unit)?>(null) }
    fun leaveDraft(action: () -> Unit) {
        if (busy) return
        if (dirty) discardAction = action else action()
    }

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
    fun open(task: Task) = leaveDraft {
        onDismiss()
        onOpenTask(task, day.takeUnless { task.repeatRule.isNullOrBlank() })
    }

    val date = "${day.year}년 ${day.monthValue}월 ${day.dayOfMonth}일 (${day.formatDayOfWeek()})"
    val accent = ThemeState.accentColor.readableOn(DarkSurface)
    val secondary = TextSecondary.readableOn(DarkSurface)
    val danger = OverdueRed.readableOn(DarkSurface)
    val typography = MaterialTheme.typography
    val confirmHide by rememberUpdatedState<() -> Boolean> {
        if (!busy && dirty) discardAction = onDismiss
        !busy && !dirty
    }
    ModalBottomSheet(
        onDismissRequest = { leaveDraft(onDismiss) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true,
            confirmValueChange = { it != SheetValue.Hidden || confirmHide() }),
        containerColor = DarkSurface, contentColor = TextPrimary
    ) {
        Column(Modifier.fillMaxWidth().weight(1f, fill = false)
            .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(date, modifier = Modifier.weight(1f).semantics { heading() },
                    style = typography.titleLarge, fontWeight = FontWeight.Bold)
                IconButton(onClick = { leaveDraft(onDismiss) }, enabled = !busy) {
                    Icon(Icons.Outlined.Close, "근무 편집 닫기", tint = secondary)
                }
            }
            Text(buildAnnotatedString {
                if (original != null) append(shiftSelection(originalKind.orEmpty(), originalLeave))
                else if (!canSave) append("새 근무")
                if (canSave) {
                    if (original != null) append(" → ")
                    withStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold)) { append(selection) }
                }
                append("  ·  ${hours ?: "종일"}")
            }, color = secondary, style = typography.bodyMedium,
                modifier = Modifier.testTag("work-shift-summary").semantics { liveRegion = LiveRegionMode.Polite })
            Spacer(Modifier.height(12.dp))
            if (shifts.size > 1) {
                Text("수정할 근무 선택", style = typography.labelLarge, color = secondary)
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    shifts.forEachIndexed { index, shift ->
                        val code = shiftKind(shift.shiftKindOn(day))
                        val summary = listOfNotNull("${index + 1}. ${shiftKindName(code)}", shift.shiftHours() ?: "종일",
                            shift.dashboardLeave(day)?.let(::leaveCaption)).joinToString(" · ")
                        ShiftChoice(summary, shiftColor(code) ?: accent, shift.id == original?.id,
                            !busy, Modifier.fillMaxWidth().testTag("work-shift-${shift.id}")) {
                            if (shift.id != selectedId) leaveDraft { selectedId = shift.id }
                        }
                    }
                }
            }
            EditorHeading("근무") {
                val scopeHint = listOfNotNull(
                    if (!original?.repeatRule.isNullOrBlank()) "이 날짜만 변경" else null,
                    if (hours != null) "기존 시간 유지" else null
                ).joinToString(" · ")
                if (original == null && onPeriod != null) {
                    TextButton(onClick = { leaveDraft { onDismiss(); onPeriod() } }, enabled = !busy,
                        modifier = Modifier.testTag("work-range-day")) {
                        Icon(Icons.Outlined.DateRange, null, tint = accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("이날부터 기간 등록", color = accent)
                    }
                } else if (scopeHint.isNotBlank()) {
                    Text(scopeHint, color = secondary, style = typography.bodySmall)
                }
            }
            ShiftKinds(kind, !busy) { next ->
                error = null
                if (next == kind) return@ShiftKinds
                if (next !in WORK_SHIFT_KINDS && leave != null) confirmRest = next else kind = next
            }
            val showLeave = kind in WORK_SHIFT_KINDS || leave != null
            Spacer(Modifier.height(8.dp))
            EditorHeading("휴가") {
                TextButton(onClick = { leaveDraft { onDismiss(); onBalances(day) } }, enabled = !busy,
                    modifier = Modifier.testTag("work-balances"), contentPadding = PaddingValues(horizontal = 2.dp)) {
                    Text("잔여·사용 내역", color = accent)
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = accent, modifier = Modifier.size(18.dp))
                }
            }
            if (showLeave) {
                LeaveChoices(leave, !busy, kind in WORK_SHIFT_KINDS) { choice ->
                    error = null
                    leave = choice
                }
                val type = leave
                val hint = when {
                    type == null && originalLeave != null -> "저장하면 이 근무의 ${leaveCaption(originalLeave)} 기록을 해제해요."
                    type == null -> "전·후병가와 반차는 각각 4시간 (0.5일)"
                    kind !in WORK_SHIFT_KINDS || type !in SELECTABLE_LEAVE_TYPES ->
                        "이날은 ${leaveCaption(type)} 기록이 있어요."
                    else -> dashboardLeavePreview(original, day, type)
                }
                Text(hint, color = secondary, style = typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp).testTag("work-leave-preview"))
            } else {
                Text(if (kind.isBlank()) "근무를 선택하면 휴가를 지정할 수 있어요." else "쉬는 날에는 휴가를 차감하지 않아요.",
                    style = typography.bodySmall, color = secondary)
            }
            if (original != null) {
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = DividerColor)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { open(original) }, enabled = !busy,
                        modifier = Modifier.testTag("work-detail"), contentPadding = PaddingValues(horizontal = 4.dp)) {
                        Icon(Icons.Outlined.OpenInNew, null, tint = secondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("상세 보기", color = secondary)
                    }
                    val removeInk = if (removalBlocked == null) danger else secondary
                    TextButton(onClick = { confirmRemove = true }, enabled = !busy && removalBlocked == null,
                        modifier = Modifier.testTag("work-remove"), contentPadding = PaddingValues(horizontal = 4.dp)) {
                        Icon(Icons.Outlined.DeleteOutline, null, tint = removeInk, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("근무 삭제", color = removeInk)
                    }
                }
                if (removalBlocked != null || hasChildren) Text(removalBlocked ?: removalNotice,
                    modifier = Modifier.padding(bottom = 8.dp), style = typography.bodySmall, color = secondary)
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
            modifier = Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp).fillMaxWidth()
                .heightIn(min = 48.dp).testTag("work-save"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ThemeState.accentColor,
                contentColor = ThemeState.onAccentColor.readableOn(ThemeState.accentColor))) {
            val action = if (original == null) "등록" else "저장"
            Text(when {
                busy -> "처리 중…"
                canSave -> "$selection $action"
                else -> "근무 $action"
            }, style = typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }

    discardAction?.let { proceed ->
        AlertDialog(
            onDismissRequest = { discardAction = null },
            title = { Text("변경 내용을 버릴까요?") },
            text = { Text("이날의 근무와 휴가 변경 내용은 아직 저장되지 않았어요.") },
            confirmButton = {
                TextButton(onClick = { discardAction = null; proceed() }) { Text("변경 취소", color = danger) }
            },
            dismissButton = { TextButton(onClick = { discardAction = null }) { Text("계속 편집") } },
            containerColor = DarkSurface
        )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorHeading(title: String, action: @Composable () -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.CenterVertically).semantics { heading() })
        Box(Modifier.align(Alignment.CenterVertically).heightIn(min = 40.dp), contentAlignment = Alignment.Center) {
            action()
        }
    }
}

@Composable
private fun ShiftKinds(current: String, enabled: Boolean, onSelect: (String) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
        val width = maxWidth.value / LocalDensity.current.fontScale.coerceAtLeast(1f)
        val columns = if (width >= 312) 6 else if (width >= 162) 3 else 2
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            shiftOptions.chunked(columns).forEach { options ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    options.forEach { code ->
                        val selected = current == code
                        val color = shiftColor(code) ?: ThemeState.accentColor
                        val fill = if (selected) ThemeState.palette.labelFill(color) else DarkSurface
                        val ink = color.readableOn(fill)
                        val icon = dashboardShiftIcon(code)
                        val shape = RoundedCornerShape(14.dp)
                        Column(Modifier.weight(1f).testTag("work-kind-$code")
                            .clip(shape).background(fill)
                            .then(if (selected) Modifier.border(1.dp, ink, shape) else Modifier)
                            .selectable(selected, enabled = enabled, role = Role.RadioButton) { onSelect(code) }
                            .heightIn(min = 64.dp).padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(icon, null, tint = color.controlOn(fill), modifier = Modifier.size(22.dp))
                            Text(shiftKindName(code), color = if (selected) ink else TextPrimary,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaveChoices(current: String?, enabled: Boolean, working: Boolean, onSelect: (String?) -> Unit) {
    val options: List<String?> = listOf(null) + if (working) SELECTABLE_LEAVE_TYPES else emptyList()
    BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
        val width = maxWidth.value / LocalDensity.current.fontScale
        val columns = if (!working || width < 150) 1 else if (width < 270) 2 else 3
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { type ->
                        val color = type?.let(::leaveColor) ?: ThemeState.accentColor
                        ShiftChoice(leaveCaption(type), color, current == type, enabled,
                            Modifier.weight(1f).testTag("work-leave-${type ?: "none"}")) { onSelect(type) }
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
    val palette = ThemeState.palette
    val fill = if (selected) palette.labelFill(tint)
        else palette.textPrimary.copy(alpha = if (palette.isDark) .07f else .055f).compositeOver(palette.surface)
    val ink = (if (selected) tint else palette.textPrimary).readableOn(fill)
    val shape = RoundedCornerShape(12.dp)
    Row(modifier.clip(shape).background(fill)
        .then(if (selected) Modifier.border(1.dp, tint.controlOn(palette.surface), shape) else Modifier)
        .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
        .heightIn(min = 48.dp).padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically) {
        if (selected) Icon(Icons.Outlined.Check, null, tint = ink, modifier = Modifier.size(16.dp))
        Text(label, color = ink,
            style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
    }
}
