package com.bettertick.ui.screens.tasks.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettertick.data.model.HALF_DAY_LEAVE_TYPES
import com.bettertick.data.model.SELECTABLE_LEAVE_TYPES
import com.bettertick.data.model.Task
import com.bettertick.data.model.WORK_SHIFT_KINDS
import com.bettertick.data.model.abandonedOn
import com.bettertick.data.model.isShiftTask
import com.bettertick.data.model.leaveOn
import com.bettertick.data.model.occursOn
import com.bettertick.data.model.shiftKind
import com.bettertick.data.model.shiftKindOn
import com.bettertick.data.model.withLeaveToggled
import com.bettertick.ui.components.DropdownMenu
import com.bettertick.ui.theme.DarkSurface
import com.bettertick.ui.theme.TextSecondary
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.labelFill
import com.bettertick.ui.theme.readableOn
import com.bettertick.util.DateUtils.toLocalDate
import java.time.LocalDate

/** A recurring series opened from search does not identify an occurrence. Never guess "today". */
internal fun Task.leaveEditorDay(occurrence: LocalDate?): LocalDate? {
    if (parentId.isNotBlank() || !isShiftTask()) return null
    val day = if (repeatRule.isNullOrBlank()) dueDate?.toLocalDate() else occurrence
    if (day == null || shiftKind(shiftKindOn(day)) !in WORK_SHIFT_KINDS || abandonedOn(day)) return null
    return day.takeIf { occursOn(it) }
}

// A title suffix only counts as an actual leave record on a one-off shift (Task.leaveEntries).
private fun Task.recordedLeave(day: LocalDate): String? =
    if (repeatRule.isNullOrBlank()) leaveOn(day) else leaves[day.toString()]?.takeIf { it.isNotBlank() }

internal fun Task.withShiftLeave(day: LocalDate, choice: String?): Task {
    if (leaveEditorDay(day) != day || (choice != null && choice !in SELECTABLE_LEAVE_TYPES)) return this
    val before = recordedLeave(day)
    if (before == choice) return this
    val updated = withLeaveToggled(day, choice ?: before ?: return this)
    if (repeatRule.isNullOrBlank() || title == updated.title) return updated
    // Keep a legacy suffix on other occurrences. A blank override masks it only on the cleared date.
    return copy(leaves = leaves + (day.toString() to choice.orEmpty()))
}

private fun leaveLabel(type: String): String = if (type == "연차") "연가" else type

@Composable
internal fun ShiftLeavePicker(task: Task, day: LocalDate, onChange: (Task) -> Unit) {
    var expanded by remember(task.id, day) { mutableStateOf(false) }
    val current = task.recordedLeave(day)
    val palette = ThemeState.palette
    val tint = current?.let(::leaveColor) ?: ThemeState.accentColor
    val fill = palette.labelFill(tint)
    val ink = tint.readableOn(fill)
    val caption = TextSecondary.readableOn(DarkSurface)
    val date = "${day.year}년 ${day.monthValue}월 ${day.dayOfMonth}일"
    Box {
        Row(
            Modifier.testTag("shift-leave-picker").clip(RoundedCornerShape(12.dp)).background(fill)
                .clickable(role = Role.Button, onClickLabel = "$date 휴가 선택") { expanded = true }
                .heightIn(min = 32.dp).padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(current?.let(::leaveLabel) ?: "휴가", color = ink, fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold, maxLines = 1)
            Spacer(Modifier.width(3.dp))
            Icon(Icons.Outlined.ExpandMore, null, tint = ink, modifier = Modifier.size(15.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false },
            modifier = Modifier.background(DarkSurface)) {
            Text("$date 휴가", fontSize = 13.sp, color = caption,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            if (current != null) {
                DropdownMenuItem(
                    modifier = Modifier.testTag("shift-leave-clear"),
                    text = { Text("휴가 해제", color = caption) },
                    onClick = { expanded = false; onChange(task.withShiftLeave(day, null)) }
                )
            }
            SELECTABLE_LEAVE_TYPES.forEach { type ->
                val color = leaveColor(type).readableOn(DarkSurface)
                DropdownMenuItem(
                    modifier = Modifier.testTag("shift-leave-$type").semantics { selected = current == type },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(leaveLabel(type), color = color, fontWeight = FontWeight.SemiBold)
                            if (type in HALF_DAY_LEAVE_TYPES) {
                                Spacer(Modifier.width(12.dp))
                                Text("4시간 · 0.5일", color = caption, fontSize = 13.sp)
                            }
                        }
                    },
                    trailingIcon = {
                        if (current == type) Icon(Icons.Filled.Check, null, tint = color, modifier = Modifier.size(18.dp))
                    },
                    onClick = { expanded = false; onChange(task.withShiftLeave(day, type)) }
                )
            }
        }
    }
}
