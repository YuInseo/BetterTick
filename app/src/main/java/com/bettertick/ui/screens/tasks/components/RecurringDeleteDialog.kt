package com.bettertick.ui.screens.tasks.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bettertick.data.model.Task
import com.bettertick.data.model.occursOn
import com.bettertick.ui.theme.OverdueRed
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.readableOn
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Keep the date visible and fixed while deciding. An invalid date must never imply a series delete. */
@Composable
internal fun RecurringDeleteDialog(
    task: Task,
    occurrence: LocalDate?,
    onDismiss: () -> Unit,
    onSkip: ((Task, LocalDate) -> Unit)?,
    onDelete: (Task) -> Unit
) {
    val day = remember(task, occurrence) { (occurrence ?: LocalDate.now()).takeIf(task::occursOn) }
    var confirming by remember(task.id, day) { mutableStateOf(false) }
    val p = ThemeState.palette
    val accent = ThemeState.accentColor.readableOn(p.surface)
    val secondary = p.textSecondary.readableOn(p.surface)
    val danger = OverdueRed.readableOn(p.surface)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false
    )) {
        Box(Modifier.safeDrawingPadding().padding(16.dp), contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier.widthIn(max = 368.dp).fillMaxWidth(),
                shape = RoundedCornerShape(24.dp), color = p.surface, contentColor = p.textPrimary
            ) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
                    Text(
                        if (confirming) "반복 일정을 모두 삭제할까요?" else "반복 할 일 삭제",
                        Modifier.padding(horizontal = 22.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold
                    )
                    Text(task.title, Modifier.padding(horizontal = 22.dp), color = secondary,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(12.dp))
                    if (confirming) {
                        Text("지난 일정과 완료 기록도 삭제돼요.", Modifier.padding(horizontal = 22.dp))
                    } else {
                        if (day != null && onSkip != null) {
                            Row(
                                Modifier.fillMaxWidth().clickable(role = Role.Button) {
                                    onSkip(task, day)
                                    onDismiss()
                                }.padding(horizontal = 22.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.EventBusy, null, tint = accent)
                                Spacer(Modifier.width(14.dp))
                                Column {
                                    Text("하루만 건너뛰기", color = accent, fontWeight = FontWeight.SemiBold)
                                    Text(day.format(DateTimeFormatter.ofPattern("yyyy년 M월 d일", Locale.KOREAN)),
                                        style = MaterialTheme.typography.bodyMedium, color = secondary)
                                }
                            }
                        } else {
                            Text("하루만 건너뛰려면 달력에서 해당 날짜를 선택해 주세요.",
                                Modifier.padding(horizontal = 22.dp, vertical = 8.dp), color = secondary)
                        }
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button) {
                                confirming = true
                            }.padding(horizontal = 22.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, null, tint = danger)
                            Spacer(Modifier.width(14.dp))
                            Text("반복 전체 삭제", color = danger)
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onDismiss) { Text("취소", color = secondary) }
                        if (confirming) {
                            TextButton(onClick = {
                                onDelete(task)
                                onDismiss()
                            }) { Text("전체 삭제", color = danger, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }
}
