package com.bettertick.ui.screens.more

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettertick.data.model.Task
import com.bettertick.ui.screens.calendar.OptionCard
import com.bettertick.ui.screens.calendar.OptionNavRow
import com.bettertick.ui.screens.calendar.OptionPage
import com.bettertick.ui.screens.calendar.OptionSwitchRow
import com.bettertick.ui.screens.tasks.LeavePrefs
import com.bettertick.ui.theme.GroupedBackground
import com.bettertick.ui.theme.readableOn
import com.bettertick.ui.theme.TextSecondary
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlinx.coroutines.delay

internal val LeaveKinds = listOf("지휴", "특휴", "연차", "병가")
private val DangerRed = Color(0xFFE5483F)

/** Manage companies and open the schedule or recorded leave in the right workplace. */
@Composable
fun WorkplacesScreen(
    onBack: () -> Unit,
    tasks: List<Task> = emptyList(),
    onRegisterShifts: (suspend (List<Task>) -> Unit)? = null
) {
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    var leaveId by rememberSaveable { mutableStateOf<String?>(null) }
    var scheduleId by rememberSaveable { mutableStateOf<String?>(null) }

    val screens = rememberSaveableStateHolder()
    val workplaces = LeavePrefs.workplaces
    val today by produceState(LocalDate.now()) {
        while (true) {
            val now = ZonedDateTime.now()
            value = now.toLocalDate()
            val tomorrow = value.plusDays(1).atStartOfDay(now.zone)
            delay(Duration.between(now, tomorrow).toMillis().coerceAtLeast(1L))
        }
    }
    leaveId?.let { id ->
        val company = workplaces.firstOrNull { it.id == id }
        if (company == null) {
            LaunchedEffect(id) { leaveId = null }
        } else {
            BackHandler { leaveId = null }
            screens.SaveableStateProvider("leave-$id") {
                WorkplaceLeaveScreen(company, tasks, today, onBack = { leaveId = null })
            }
        }
        return
    }
    scheduleId?.let { id ->
        val company = workplaces.firstOrNull { it.id == id }
        if (company == null) {
            LaunchedEffect(id) { scheduleId = null }
        } else {
            BackHandler { scheduleId = null }
            screens.SaveableStateProvider("schedule-$id") {
                WorkplaceScheduleScreen(company, workplaces, tasks,
                    onBack = { scheduleId = null }, onRegister = onRegisterShifts, today = today)
            }
        }
        return
    }
    detailId?.let { id ->
        BackHandler { detailId = null }
        screens.SaveableStateProvider(id) {
            WorkplaceDetailScreen(id = id, onBack = { detailId = null }, onSchedule = { scheduleId = id },
                onLeave = { leaveId = id })
        }
        return
    }

    val current = workplaceForSchedule(workplaces, today)
    val others = LeavePrefs.workplaces.filterNot { it.id == current?.id }.sortedByDescending { it.start ?: LocalDate.MIN }
    screens.SaveableStateProvider("workplace-list") {
        OptionPage(title = SettingsCategory.WORKPLACES.title, onBack = onBack) {
            if (current != null) {
                SettingsSectionLabel("현재 근무지")
                OptionCard {
                    OptionNavRow(current.name, subtitle = current.rangeLabel) { detailId = current.id }
                    val summary = remember(current, workplaces, today, tasks) {
                        currentRosterSummary(current, workplaces, today, tasks)
                    }
                    OptionNavRow("근무표 바로 보기", subtitle = summary) { scheduleId = current.id }
                    OptionNavRow("휴가 잔여·사용 내역", subtitle = "병가 · 연가 · 지휴 · 특휴") { leaveId = current.id }
                }
            }
            if (others.isNotEmpty()) {
                SettingsSectionLabel(if (current == null) "등록한 근무지" else "다른 근무지")
                OptionCard {
                    others.forEach { wp ->
                        OptionNavRow(wp.name, subtitle = wp.rangeLabel) { detailId = wp.id }
                    }
                }
            }
            Text(
                "근무지를 눌러 회사 이름과 재직 기간을 확인하거나 수정하세요.",
                fontSize = 13.sp, color = TextSecondary.readableOn(GroupedBackground), lineHeight = 19.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            OptionCard { OptionNavRow("근무지 추가") { adding = true } }
            OptionCard {
                OptionSwitchRow(
                    title = "달력에 휴가 버튼 표시",
                    subtitle = "달력 왼쪽 아래에서 남은 휴가를 확인해요.",
                    checked = LeavePrefs.showScheduleButton,
                    onCheckedChange = LeavePrefs::updateShowScheduleButton
                )
            }
        }
    }

    if (adding) {
        NameDialog(
            title = "근무지 추가",
            initial = "",
            onDismiss = { adding = false },
            onConfirm = { name ->
                adding = false
                detailId = LeavePrefs.addWorkplace(name, start = null, end = null).id
            }
        )
    }
}

@Composable
private fun WorkplaceDetailScreen(
    id: String, onBack: () -> Unit, onSchedule: () -> Unit, onLeave: () -> Unit
) {
    val context = LocalContext.current
    val wp = LeavePrefs.workplaces.firstOrNull { it.id == id }
    if (wp == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    var renaming by remember { mutableStateOf(false) }
    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    OptionPage(title = wp.name, onBack = onBack) {
        OptionCard {
            OptionNavRow("이름", value = wp.name) { renaming = true }
            OptionNavRow("근무 시작일", value = wp.start?.toString() ?: "설정 안 함") { pickStart = true }
            OptionNavRow("퇴사일", value = wp.end?.toString() ?: "재직 중") { pickEnd = true }
        }

        OptionCard {
            OptionNavRow("근무 스케줄", subtitle = "주·야·비·휴 일정 보기와 반복 등록", onClick = onSchedule)
            OptionNavRow("휴가 잔여·사용 내역", subtitle = "병가 · 연가 · 지휴 · 특휴", onClick = onLeave)
        }

        if (LeavePrefs.workplaces.size > 1) {
            OptionCard {
                Text(
                    "근무지 삭제",
                    fontSize = 16.sp, color = DangerRed,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { confirmDelete = true }
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                )
            }
        }
    }

    if (renaming) {
        NameDialog(
            title = "근무지 이름",
            initial = wp.name,
            onDismiss = { renaming = false },
            onConfirm = { LeavePrefs.renameWorkplace(wp.id, it); renaming = false }
        )
    }
    if (pickStart) {
        WorkStartPickerDialog(
            initial = wp.start,
            title = "근무 시작일",
            onDismiss = { pickStart = false },
            onPick = { day ->
                if (wp.end != null && day.isAfter(wp.end)) {
                    Toast.makeText(context, "근무 시작일은 퇴사일보다 앞이어야 합니다", Toast.LENGTH_SHORT).show()
                } else {
                    LeavePrefs.updateWorkplaceDates(wp.id, day, wp.end)
                    pickStart = false
                }
            }
        )
    }
    if (pickEnd) {
        WorkStartPickerDialog(
            initial = wp.end,
            title = "퇴사일",
            clearLabel = "재직 중",
            onClear = { LeavePrefs.updateWorkplaceDates(wp.id, wp.start, null); pickEnd = false },
            onDismiss = { pickEnd = false },
            onPick = { day ->
                if (wp.start != null && day.isBefore(wp.start)) {
                    Toast.makeText(context, "퇴사일은 근무 시작일보다 뒤여야 합니다", Toast.LENGTH_SHORT).show()
                } else {
                    LeavePrefs.updateWorkplaceDates(wp.id, wp.start, day)
                    pickEnd = false
                }
            }
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("'${wp.name}'을(를) 삭제할까요?") },
            text = { Text("이 근무지 정보만 삭제돼요. 기존 일정과 기록은 그대로 남아요.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    LeavePrefs.deleteWorkplace(wp.id)
                    onBack()
                }) { Text("삭제", color = DangerRed) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("취소") } }
        )
    }
}

@Composable
private fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(30) },
                singleLine = true,
                placeholder = { Text("회사 이름") }
            )
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onConfirm(name.trim()) }) { Text("저장") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } }
    )
}
