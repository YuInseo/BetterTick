package com.bettertick.ui.screens.calendar

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bettertick.ui.theme.*

/** Both entry points edit the same local, immediately applied choices. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RotationVisibilitySheet(onDismiss: () -> Unit) {
    val caption = TextSecondary.readableOn(GroupedBackground)
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = GroupedBackground, contentColor = TextPrimary.readableOn(GroupedBackground)
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("주야비휴 표시", Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                TextButton(onClick = onDismiss) {
                    Text("완료", color = ThemeState.accentColor.readableOn(GroupedBackground),
                        fontWeight = FontWeight.SemiBold)
                }
            }
            Text("근무자용에는 항상 표시해요. 함께 볼 곳을 선택하세요.",
                color = caption, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(16.dp))
            OptionCard {
                VisibilityRow("달력", "calendar", Icons.Outlined.CalendarMonth,
                    CalendarPrefs.showRotation, CalendarPrefs::updateShowRotation)
                VisibilityRow("할 일", "tasks", Icons.Outlined.CheckBox,
                    CalendarPrefs.showTaskRotation, CalendarPrefs::updateShowTaskRotation)
            }
            Text("홈 화면 위젯", Modifier.padding(top = 20.dp, bottom = 8.dp).semantics { heading() },
                color = caption, style = MaterialTheme.typography.titleSmall)
            OptionCard {
                VisibilityRow("주간 달력 위젯", "weekly", Icons.Outlined.DateRange,
                    CalendarPrefs.showWeeklyRotation, CalendarPrefs::updateShowWeeklyRotation)
                VisibilityRow("리마인더 위젯", "reminder", Icons.Outlined.NotificationsNone,
                    CalendarPrefs.showReminderRotation, CalendarPrefs::updateShowReminderRotation)
            }
            Text("일근·당직과 일반 일정은 그대로 보여요. 근무와 휴가 기록은 삭제되지 않아요.",
                Modifier.padding(top = 12.dp), color = caption, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun VisibilityRow(
    label: String, key: String, icon: ImageVector, checked: Boolean, change: (Boolean) -> Unit
) {
    val accent = ThemeState.accentColor.controlOn(GroupedCard)
    val quiet = TextSecondary.controlOn(GroupedCard)
    Row(Modifier.fillMaxWidth().testTag("rotation-$key")
        .toggleable(checked, role = Role.Switch, onValueChange = change)
        .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val tint = if (checked) accent else quiet
        val fill = if (ThemeState.styleSkin.isCozy) ThemeState.palette.labelFill(tint) else GroupedCard
        Box(Modifier.size(36.dp).background(fill, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(21.dp), tint = tint.controlOn(fill))
        }
        Text(label, Modifier.weight(1f), color = TextPrimary.readableOn(GroupedCard),
            style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        Switch(checked = checked, onCheckedChange = null, colors = SwitchDefaults.colors(
            checkedTrackColor = accent, checkedThumbColor = accent.swatchInk, checkedBorderColor = accent,
            uncheckedTrackColor = GroupedCard, uncheckedThumbColor = quiet, uncheckedBorderColor = quiet
        ))
    }
}
