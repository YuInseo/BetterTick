package com.bettertick.ui.screens.tasks.components

import androidx.compose.runtime.getValue
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettertick.data.model.Tag
import com.bettertick.data.model.Task
import com.bettertick.data.model.memosOn
import com.bettertick.data.model.HALF_DAY_LEAVE_TYPES
import com.bettertick.data.model.SELECTABLE_LEAVE_TYPES
import com.bettertick.data.model.formatLeaveDays
import com.bettertick.data.model.isShiftTask
import com.bettertick.data.model.leaveOn
import com.bettertick.data.model.shiftTitleOn
import com.bettertick.data.model.shiftKindOn
import com.bettertick.data.model.shiftDay
import com.bettertick.ui.components.MarkdownText
import com.bettertick.ui.theme.OverdueRed
import com.bettertick.ui.theme.TextPrimary
import com.bettertick.ui.theme.TextSecondary
import com.bettertick.ui.theme.TextTertiary
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.priorityColor
import com.bettertick.util.DateUtils.toLocalDate
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** True for a 하위 할일 row: slightly smaller and tighter, so it reads as a child. */
val LocalCompactTaskRow = androidx.compose.runtime.compositionLocalOf { false }

/**
 * TickTick-style list row:
 *
 *   [▢]  Title ................................  ⟳ ⏰  오늘 오후 2:00
 *        notes preview / #tag chips                         list name
 *
 * - the checkbox is a small rounded square whose border carries the task's
 *   priority color (high red / medium yellow / low blue / none gray),
 * - the due date sits on the right: red when overdue, accent when today,
 *   gray otherwise,
 * - completed / won't-do rows fade their title to the tertiary text color.
 */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TaskItem(
    task: Task,
    onToggleComplete: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * When non-null, the date label reflects [overrideDate] instead of the
     * task's own due date. Used by the calendar's per-day panel so a daily
     * recurring task viewed on 4/26 reads "오늘" rather than its original
     * "4월 19일".
     */
    overrideDate: LocalDate? = null,
    listName: String = "기본함",
    resolvedTags: List<Tag> = emptyList(),
    /** 목록 ⋮ > 세부 정보 표시 — notes preview + tag pills. */
    showDetails: Boolean = com.bettertick.ui.screens.tasks.TaskListPrefs.showDetails,
    /** Long-press — enters multi-select in the task list. */
    onLongClick: (() -> Unit)? = null,
    /** 근무 할일의 병가 / 지휴 토글 (day, type). Null shows the used leave read-only. */
    onToggleLeave: ((LocalDate, String) -> Unit)? = null,
    /** False hides the 병가 / 지휴 chip row under a 근무 title. */
    showLeaveChips: Boolean = true,
    /** Checkbox long-press menu: 완료 / 취소됨 / 내일로 미루기. Null = no menu. */
    onStatusAction: ((com.bettertick.data.model.TaskStatusAction) -> Unit)? = null
) {
    val compactRow = LocalCompactTaskRow.current
    val isShift = task.isShiftTask()
    val shiftDay = if (isShift) task.shiftDay(overrideDate) else null
    val leave = if (isShift) task.leaveOn(shiftDay) else null
    val shownDate = overrideDate ?: task.dueDate?.toLocalDate()
    // Recurring tasks aren't really "overdue" — even when their stored
    // due date is in the past, the rule keeps producing fresh occurrences.
    val isOverdue = shownDate?.let {
        it.isBefore(LocalDate.now()) && !task.isCompleted && !task.isAbandoned &&
            task.repeatRule.isNullOrBlank() && !task.isShiftTask()
    } ?: false
    val isDone = task.isCompleted || task.isAbandoned

    // Start time comes from the task's own dueDate (even when overrideDate
    // shifts the shown day for a recurrence). Midnight = "no time".
    val startTime = task.dueDate?.toDate()?.toInstant()
        ?.atZone(ZoneId.systemDefault())?.toLocalTime()
    val hasTime = startTime != null && startTime != LocalTime.MIDNIGHT

    val accent = ThemeState.accentColor
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val dateColor = when {
        isDone -> TextTertiary
        isOverdue -> OverdueRed
        compactRow -> TextSecondary
        shownDate == LocalDate.now() -> accent
        else -> TextSecondary
    }
    val metaIconTint = TextTertiary

    Column(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 4.dp, end = 16.dp, top = if (compactRow) 2.dp else 6.dp, bottom = if (compactRow) 2.dp else 6.dp)
    ) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 44dp touch target keeps the parent drag detector from stealing the
        // tap; the visible box is TickTick's 18dp rounded square.
        if (isShift) {
            // 근무 일정 — no checkbox, but the title lines up with the titles
            // of rows that have one (same 44dp slot).
            Spacer(Modifier.width(44.dp))
        } else {
            var statusMenu by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .combinedClickable(
                        onClick = {
                            if (!task.isCompleted && !task.isAbandoned) {
                                com.bettertick.ui.components.CompletionFeedback.play(context, haptic)
                            }
                            onToggleComplete()
                        },
                        onLongClick = onStatusAction?.let {
                            {
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                statusMenu = true
                            }
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                TickCheckbox(
                    priority = task.priority,
                    isCompleted = task.isCompleted,
                    isAbandoned = task.isAbandoned,
                    size = 18.dp,
                    rounded = compactRow
                )
                if (onStatusAction != null) {
                    com.bettertick.ui.components.DropdownMenu(
                        expanded = statusMenu,
                        onDismissRequest = { statusMenu = false }
                    ) {
                        com.bettertick.data.model.TaskStatusAction.choicesFor(task).forEach { action ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(action.label) },
                                onClick = {
                                    statusMenu = false
                                    if (action == com.bettertick.data.model.TaskStatusAction.COMPLETE) {
                                        com.bettertick.ui.components.CompletionFeedback.play(context, haptic)
                                    }
                                    onStatusAction(action)
                                }
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            MarkdownText(
                text = if (isShift) task.shiftTitleOn(shiftDay) else task.title,
                color = if (isDone) TextTertiary else TextPrimary,
                // Nested rows stay readable; the inset group carries the hierarchy.
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            // 목록 이름 + 작은 아이콘(고정·메모·반복·알림): 제목 바로 아래 한 줄.
            val hasNotes = task.notes.isNotBlank() || task.memos.isNotEmpty() || task.dayNotes.isNotEmpty()
            val hasMetaIcons = task.isPinned || hasNotes ||
                !task.repeatRule.isNullOrBlank() || hasTime
            // Inherited list/repeat/alarm labels clutter every child. Keep only
            // meaningful pin/note indicators here; full metadata stays in detail.
            val showListName = !compactRow && listName.isNotBlank()
            val showMeta = if (compactRow) task.isPinned || hasNotes else hasMetaIcons
            if (showListName || showMeta) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 1.dp)
                ) {
                    if (showListName) {
                        Text(
                            text = listName,
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            color = TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    if (task.isPinned) {
                        Icon(Icons.Outlined.PushPin, contentDescription = "고정됨", tint = accent, modifier = Modifier.size(11.dp))
                    }
                    if (hasNotes) {
                        Icon(Icons.AutoMirrored.Outlined.Notes, contentDescription = "메모", tint = metaIconTint, modifier = Modifier.size(12.dp))
                    }
                    if (!compactRow && !task.repeatRule.isNullOrBlank()) {
                        Icon(Icons.Outlined.Repeat, contentDescription = "반복", tint = metaIconTint, modifier = Modifier.size(12.dp))
                    }
                    if (!compactRow && hasTime) {
                        Icon(Icons.Outlined.Alarm, contentDescription = "알림", tint = metaIconTint, modifier = Modifier.size(12.dp))
                    }
                }
            }
            if (showLeaveChips && isShift && (onToggleLeave != null || leave != null)) {
                Spacer(Modifier.height(4.dp))
                LeaveChipRow(
                    day = shiftDay,
                    used = leave,
                    onToggle = if (onToggleLeave != null && shiftDay != null) {
                        { type -> onToggleLeave(shiftDay, type) }
                    } else null
                )
            }
            if (showDetails && resolvedTags.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    resolvedTags.forEach { tag ->
                        val tagColor = runCatching {
                            Color(android.graphics.Color.parseColor(tag.color))
                        }.getOrDefault(accent)
                        TickTagChip(name = tag.name, color = tagColor)
                    }
                }
            }
        }

        if (shownDate != null) {
            Spacer(Modifier.width(8.dp))
            // Capped width (not a weight) so it hugs the right edge and a long
            // date never squeezes the title away.
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(max = 190.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    shownDate?.let { date ->
                        Text(
                            text = buildDateLabel(date, startTime, task.durationMinutes, hasTime),
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            color = dateColor,
                            maxLines = 2,
                            textAlign = androidx.compose.ui.text.style.TextAlign.End,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }
            }
        }
    }
    // 설명: below the row, lined up with the title and using the full width
    // (not squeezed beside the date column), wrapping onto several lines.
    if (showDetails && task.notes.isNotBlank()) {
        MarkdownText(
            text = task.notes.trim(),
            color = TextSecondary,
            fontSize = 13.sp,
            maxLines = 8,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 44.dp, bottom = 4.dp)
        )
    }
    // 메모장 메모: 공통 메모와 이 날짜 메모 (그 날 메모는 강조색).
    if (showDetails) {
        task.memosOn(overrideDate).take(4).forEach { memo ->
            MarkdownText(
                text = "· " + memo.text.trim(),
                color = if (memo.day.isBlank()) TextSecondary else accent,
                fontSize = 13.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 44.dp, bottom = 4.dp)
            )
        }
    }
    }
}

/**
 * TickTick checkbox — 18dp rounded square. Border color = priority color;
 * completed fills gray with a white check, "won't do" shows a gray ✕.
 */
@Composable
fun TickCheckbox(
    priority: Int,
    isCompleted: Boolean,
    isAbandoned: Boolean = false,
    size: androidx.compose.ui.unit.Dp = 18.dp,
    rounded: Boolean = false
) {
    val shape = if (rounded || ThemeState.styleSkin.isCozy) RoundedCornerShape(50) else RoundedCornerShape(4.dp)
    val border = priorityColor(priority)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .then(
                when {
                    isCompleted -> Modifier.background(TextTertiary)
                    isAbandoned -> Modifier.border(1.5.dp, TextTertiary, shape)
                    priority > 0 -> Modifier
                        .background(border.copy(alpha = 0.08f))
                        .border(1.5.dp, border, shape)
                    else -> Modifier.border(1.5.dp, border, shape)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        when {
            isCompleted -> Icon(
                Icons.Default.Check,
                contentDescription = "완료",
                tint = Color.White,
                modifier = Modifier.size(size * 0.75f)
            )
            isAbandoned -> Icon(
                Icons.Default.Close,
                contentDescription = "하지 않음",
                tint = TextTertiary,
                modifier = Modifier.size(size * 0.7f)
            )
            else -> {}
        }
    }
}

/** TickTick tag pill — tinted background with the tag color as text. */
@Composable
fun TickTagChip(name: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = if (ThemeState.isDark) 0.24f else 0.14f))
            .padding(horizontal = 7.dp, vertical = 1.dp)
    ) {
        Text(
            text = name,
            fontSize = 11.sp,
            color = color,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp)
        )
    }
}

private fun buildDateLabel(
    date: LocalDate,
    startTime: LocalTime?,
    durationMinutes: Int,
    hasTime: Boolean
): String {
    val today = LocalDate.now()
    val dayLabel = when (date) {
        today -> "오늘"
        today.plusDays(1) -> "내일"
        today.minusDays(1) -> "어제"
        else -> if (date.year == today.year) "${date.monthValue}월 ${date.dayOfMonth}일"
            else "${date.year}년 ${date.monthValue}월 ${date.dayOfMonth}일"
    }
    if (!hasTime || startTime == null) return dayLabel
    val p = com.bettertick.ui.theme.AppPrefs
    val start = p.formatTime(startTime)
    val time = if (durationMinutes > 0) {
        val end = startTime.plusMinutes(durationMinutes.toLong())
        val sameHalf = (startTime.hour < 12) == (end.hour < 12)
        "$start - ${if (sameHalf && !p.is24h) formatClock(end) else p.formatTime(end)}"
    } else start
    return if (date == today) time else "$dayLabel, $time"
}


private fun formatClock(time: LocalTime): String {
    val h = when {
        time.hour == 0 -> 12
        time.hour > 12 -> time.hour - 12
        else -> time.hour
    }
    return "%d:%02d".format(h, time.minute)
}


/** Color of a leave kind (병가 red, 지휴 purple). */
fun leaveColor(type: String): Color = when (type) {
    "병가" -> Color(0xFFE5483F)
    "전병가" -> Color(0xFFDA507C)
    "후병가" -> Color(0xFFC85CAD)
    "연차" -> Color(0xFF35B36A)
    "전반차" -> Color(0xFF31A982)
    "후반차" -> Color(0xFF58BBA7)
    "특휴" -> Color(0xFFE59A1A)
    else -> Color(0xFF8E6CEF)
}

/** Block color of a shift kind: the user's pick (설정 > 일반 > 근무 블록 색상), else the default. */
fun shiftColor(kind: String): Color? =
    com.bettertick.ui.screens.tasks.LeavePrefs.shiftColors[kind]?.let { Color(it) } ?: defaultShiftColor(kind)

/** Default per shift kind: 주 orange · 야 indigo · 비 teal · 휴 slate · 당직 pink. */
fun defaultShiftColor(kind: String): Color? = when (kind) {
    "주" -> Color(0xFFF2994A)
    "야" -> Color(0xFF5C6BC0)
    "비" -> Color(0xFF26A69A)
    "휴" -> Color(0xFF8A94A6)
    "당직" -> Color(0xFFE0567A)
    "일근" -> Color(0xFF26A69A)
    else -> null
}

/** [base] unless [task] is a shift — then the color of what [day] counts as. */
fun shiftAwareColor(task: Task, day: LocalDate?, base: Color): Color {
    if (!task.isShiftTask()) return base
    val kind = task.shiftKindOn(day)
    if (kind == "주" && ThemeState.isDark && ThemeState.styleSkin.isCozy &&
        kind !in com.bettertick.ui.screens.tasks.LeavePrefs.shiftColors) {
        return Color(0xFFB997EB)
    }
    return shiftColor(kind) ?: base
}

/**
 * 병가 / 지휴 / 연차 chips for a shift on [day], each with the days left in
 * its allowance (설정 > 일반 > 휴가 일수). Read-only ([onToggle] null) shows
 * only the leave that was used.
 */
@Composable
fun LeaveChipRow(
    day: LocalDate?,
    used: String?,
    onToggle: ((String) -> Unit)?
) {
    // One straight line (scrolls if the row is narrow) with short labels.
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SELECTABLE_LEAVE_TYPES.forEach { type ->
            if (onToggle != null || used == type) {
                val left = day?.let { com.bettertick.ui.screens.tasks.LeavePrefs.remaining(type, it) }
                LeaveChip(
                    label = type,
                    selected = used == type,
                    remaining = left?.let { if (it >= 0) "${formatLeaveDays(it)}일" else "${formatLeaveDays(-it)}일 초과" },
                    onClick = onToggle?.let { { it(type) } }
                )
            }
        }
    }
}

/**
 * Detail sheet header (top right): two small chips — 근무 (주 / 야 / 비 / 휴 /
 * 일근 for that day) and 휴가 (지휴 / 병가 / 연차 with days left) — each opening
 * a dropdown. Picking the title's own shift goes back to the rotation.
 */
@Composable
fun ShiftDayPickers(
    day: LocalDate?,
    kind: String,
    onPickKind: ((String) -> Unit)?,
    used: String?,
    balances: Map<String, Double?>,
    /** Toggles [type] on [day]: picking the used one again clears it. */
    onToggleLeave: ((String) -> Unit)?
) {
    var kindMenu by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var leaveMenu by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    fun leftFor(type: String): Double? = balances[type]
    fun leftLabel(left: Double?): String? = when {
        left == null -> null
        left >= 0 -> "${formatLeaveDays(left)}일 남음"
        else -> "${formatLeaveDays(-left)}일 초과"
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // ── 근무 ──
        Box {
            val c = shiftColor(kind) ?: ThemeState.accentColor
            HeaderChip(
                text = com.bettertick.data.model.shiftKindName(kind),
                color = c,
                filled = true,
                enabled = onPickKind != null,
                onClick = { kindMenu = true }
            )
            com.bettertick.ui.components.DropdownMenu(expanded = kindMenu, onDismissRequest = { kindMenu = false }) {
                com.bettertick.data.model.SHIFT_KINDS.forEach { k ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(com.bettertick.data.model.shiftKindName(k)) },
                        leadingIcon = { Dot(shiftColor(k) ?: ThemeState.accentColor) },
                        trailingIcon = {
                            if (k == kind) Icon(Icons.Default.Check, contentDescription = "선택됨", tint = ThemeState.accentColor, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            kindMenu = false
                            if (k != kind) onPickKind?.invoke(k)
                        }
                    )
                }
            }
        }
        // ── 휴가 ──
        Box {
            val left = used?.let { leftFor(it) }
            HeaderChip(
                text = if (used == null) "휴가" else used + (left?.let { if (it >= 0) " ${formatLeaveDays(it)}일" else " ${formatLeaveDays(-it)}일 초과" } ?: ""),
                color = if (used != null) leaveColor(used) else TextSecondary,
                filled = used != null,
                enabled = onToggleLeave != null,
                onClick = { leaveMenu = true }
            )
            com.bettertick.ui.components.DropdownMenu(expanded = leaveMenu, onDismissRequest = { leaveMenu = false }) {
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text("사용 안 함", color = TextSecondary) },
                    trailingIcon = {
                        if (used == null) Icon(Icons.Default.Check, contentDescription = "선택됨", tint = ThemeState.accentColor, modifier = Modifier.size(18.dp))
                    },
                    onClick = {
                        leaveMenu = false
                        if (used != null) onToggleLeave?.invoke(used)
                    }
                )
                SELECTABLE_LEAVE_TYPES.forEach { type ->
                    val l = leftFor(type)
                    androidx.compose.material3.DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(if (type in HALF_DAY_LEAVE_TYPES) "$type · 4시간" else type,
                                    color = leaveColor(type), fontWeight = FontWeight.SemiBold)
                                leftLabel(l)?.let {
                                    Spacer(Modifier.width(8.dp))
                                    Text(it, fontSize = 13.sp, color = if (l != null && l < 0) OverdueRed else TextSecondary)
                                }
                            }
                        },
                        leadingIcon = { Dot(leaveColor(type)) },
                        trailingIcon = {
                            if (used == type) Icon(Icons.Default.Check, contentDescription = "선택됨", tint = ThemeState.accentColor, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            leaveMenu = false
                            if (used != type) onToggleLeave?.invoke(type)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun Dot(color: Color) {
    Box(
        Modifier
            .size(7.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(color)
    )
}

/** Small pill with a ▾ for the sheet header; tinted when [filled]. */
@Composable
private fun HeaderChip(
    text: String,
    color: Color,
    filled: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .then(
                if (filled) Modifier.background(color.copy(alpha = 0.16f))
                else Modifier.border(1.dp, TextTertiary.copy(alpha = 0.5f), shape)
            )
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 8.dp, end = if (enabled) 3.dp else 8.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (filled) {
            Dot(color)
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (filled) color else TextSecondary,
            maxLines = 1
        )
        if (enabled) {
            Icon(
                androidx.compose.material.icons.Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = if (filled) color else TextTertiary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/** Round badge with the shift label (주 / 야 / 비 / 휴); tinted by the leave used. */
@Composable
fun ShiftBadge(label: String, leave: String?) {
    val tint = leave?.let { leaveColor(it) } ?: shiftColor(label) ?: ThemeState.accentColor
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Text(label.take(2), fontSize = if (label.length > 1) 10.sp else 12.sp, fontWeight = FontWeight.Bold, color = tint)
    }
}

/** 병가 / 지휴 toggle pill. Filled when that leave was used on the day. */
@Composable
fun LeaveChip(label: String, selected: Boolean, onClick: (() -> Unit)?, remaining: String? = null) {
    val c = leaveColor(label)
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .then(if (selected) Modifier.background(c) else Modifier.border(1.dp, TextTertiary.copy(alpha = 0.6f), shape))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
        val over = remaining?.endsWith("초과") == true
        Text(
            text = buildString {
                append(label)
                if (selected) append(" ✓")
                if (remaining != null) append(" ").append(remaining)
            },
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = when {
                selected -> Color.White
                over -> OverdueRed
                else -> TextSecondary
            }
        )
    }
}
