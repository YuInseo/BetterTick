package com.bettertick.ui.screens.custom

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.bettertick.data.model.ShiftDetection
import com.bettertick.data.model.Task
import com.bettertick.ui.screens.more.manualShiftDays
import com.bettertick.ui.screens.tasks.Workplace
import com.bettertick.ui.screens.tasks.components.ShiftRotationDialog
import com.bettertick.ui.theme.GroupedBackground
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.readableOn
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@Composable
internal fun DashboardPeriodButton(onClick: () -> Unit) {
    val accent = ThemeState.accentColor.readableOn(GroupedBackground)
    if (LocalDensity.current.fontScale > 1.3f) {
        IconButton(onClick = onClick, modifier = Modifier.testTag("work-range-open")) {
            Icon(Icons.Outlined.DateRange, "근무 기간 등록", tint = accent)
        }
        return
    }
    TextButton(onClick = onClick, modifier = Modifier.testTag("work-range-open")) {
        Icon(Icons.Outlined.DateRange, null, tint = accent, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(5.dp))
        Text("기간 등록", color = accent, maxLines = 1)
    }
}

@Composable
internal fun DashboardPeriodDialog(
    initial: LocalDate, workplaces: List<Workplace>, tasks: List<Task>,
    onDismiss: () -> Unit, onSave: suspend (LocalDate, List<String>, LocalDate) -> Unit,
    onComplete: (LocalDate, LocalDate) -> Unit
) {
    val scope = rememberCoroutineScope()
    val anchor = remember(initial) {
        ShiftDetection(initial.coerceIn(LocalDate.of(1900, 1, 1), LocalDate.of(2100, 12, 31)), emptyList(), emptyList())
    }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    // Keep the original dialog composed on a conflict. Both dates and the cycle remain editable.
    ShiftRotationDialog(
        detection = anchor, existingDays = remember(tasks) { manualShiftDays(tasks) },
        onDismiss = { if (!saving) onDismiss() },
        periodError = { start, end -> dashboardPeriodError(workplaces, start, end) },
        onApply = { start, pattern, end ->
            if (end != null && !saving) {
                saving = true
                scope.launch {
                    try {
                        // A disconnected batch may still be queued by Firestore. Never retry automatically.
                        val result = withTimeoutOrNull(15_000) { onSave(start, pattern, end) }
                        if (result == null) message = "등록 확인이 늦어지고 있어요. 다시 등록하기 전에 동기화 후 근무표를 확인해 주세요."
                        else onComplete(start, end)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: IllegalStateException) {
                        message = e.message ?: "일정이 변경됐어요. 등록 기간을 다시 확인해 주세요."
                    } catch (_: Exception) {
                        message = "근무 등록을 확인하지 못했어요. 연결 상태와 달력을 확인해 주세요."
                    } finally {
                        saving = false
                    }
                }
            }
        }
    )
    if (saving) {
        AlertDialog(onDismissRequest = {}, confirmButton = {},
            icon = { CircularProgressIndicator(Modifier.size(26.dp)) },
            title = { Text("근무를 등록하고 있어요") })
    }
    message?.let { text ->
        AlertDialog(onDismissRequest = { message = null }, title = { Text("등록 기간 확인") },
            text = { Text(text) }, confirmButton = {
                TextButton(onClick = { message = null }) { Text("확인") }
            })
    }
}
