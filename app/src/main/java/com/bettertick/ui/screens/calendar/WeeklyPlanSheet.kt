package com.bettertick.ui.screens.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bettertick.data.model.Task
import com.bettertick.data.model.TaskList
import com.bettertick.ui.theme.AppPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WeeklyPlanSheet(
    anchor: LocalDate, today: LocalDate, tasks: List<Task>, lists: List<TaskList>,
    filter: WeeklyPlanFilter, onDismiss: () -> Unit
) {
    val weekStart = AppPrefs.weekStart
    val thisWeek = planWeekStart(today, weekStart)
    var week by remember(anchor, weekStart) { mutableStateOf(planWeekStart(anchor, weekStart)) }
    val names = remember(lists) { lists.associate { it.id to it.name } }
    // Report-only scope: do not change what is visible in the calendar.
    var includeCompleted by remember(filter.showCompleted) { mutableStateOf(filter.showCompleted) }
    val reportFilter = filter.copy(showCompleted = includeCompleted)
    val shown = key(week, tasks, reportFilter) {
        var plan by remember { mutableStateOf<WeeklyPlan?>(null) }
        LaunchedEffect(Unit) {
            plan = withContext(Dispatchers.Default) { calculateWeeklyPlan(tasks, week, reportFilter) }
        }
        plan
    }
    val dates = remember(week) {
        val last = week.plusDays(6)
        val sameYear = week.year == last.year
        val fmt = DateTimeFormatter.ofPattern(if (sameYear) "M.d" else "yyyy.M.d")
        "${week.format(fmt)} ~ ${last.format(fmt)}"
    }
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text("주간 계획 시간", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { week = week.minusWeeks(1) }) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "이전 주")
                    }
                    Text(dates, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    IconButton(onClick = { week = week.plusWeeks(1) }) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "다음 주")
                    }
                }
                if (week != thisWeek) TextButton(onClick = { week = thisWeek }) { Text("이번 주") }
            }
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = colors.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                                value = includeCompleted, role = Role.Switch, onValueChange = { includeCompleted = it }
                            ),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("완료 일정 포함", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                            Switch(checked = includeCompleted, onCheckedChange = null)
                        }
                        Text(if (includeCompleted) "총 계획 시간" else "미완료 일정 계획 시간",
                            style = MaterialTheme.typography.labelLarge)
                        Text(shown?.let { planMinutesLabel(it.minutes) } ?: "계산 중",
                            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        if (shown != null) Text("시간이 지정된 일정 ${shown.count}개", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (shown != null && shown.lists.isNotEmpty()) {
                item { Text("목록별", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
                items(shown.lists, key = { it.id }) { group ->
                    val label = names[group.id]?.ifBlank { "기본함" } ?: if (group.id.isBlank()) "기본함" else "알 수 없는 목록"
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(label, modifier = Modifier.weight(1f).padding(end = 8.dp))
                            Text(planMinutesLabel(group.minutes), fontWeight = FontWeight.SemiBold)
                        }
                        Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(8.dp)).background(colors.surfaceVariant)) {
                            Box(Modifier.fillMaxWidth((group.minutes.toDouble() / shown.minutes).toFloat())
                                .fillMaxHeight().background(colors.primary))
                        }
                    }
                }
            } else if (shown != null) {
                item { Text("이 주에는 집계할 일정이 없어요.", color = colors.onSurfaceVariant) }
            }
            item {
                Text("달력의 목록·태그 필터는 그대로 적용해요. 종일·취소 일정은 제외하고, 겹치는 일정은 각각 더해요. 실제 집중 시간과는 별개예요.",
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}
