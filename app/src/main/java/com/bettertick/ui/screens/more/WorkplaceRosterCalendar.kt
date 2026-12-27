package com.bettertick.ui.screens.more

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bettertick.data.model.shiftKindName
import com.bettertick.ui.screens.tasks.components.shiftColor
import com.bettertick.ui.theme.*
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WorkplaceRosterCalendar(
    month: YearMonth,
    days: List<RosterDay>,
    today: LocalDate,
    selectedKind: String?,
    selectedDate: LocalDate?,
    onKind: (String?) -> Unit,
    onDate: (LocalDate?) -> Unit
) {
    val byDate = remember(days) { days.associateBy { it.date } }
    val counts = remember(days) { rosterDayCounts(days) }
    val offset = AppPrefs.dayIndexInWeek(month.atDay(1).dayOfWeek)
    val accent = ThemeState.accentColor
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            AppPrefs.weekdayLabels().forEach { label ->
                Text(label, Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium, color = TextSecondary.readableOn(GroupedCard))
            }
        }
        repeat((offset + month.lengthOfMonth() + 6) / 7) { week ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { column ->
                    val number = week * 7 + column - offset + 1
                    if (number !in 1..month.lengthOfMonth()) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        val date = month.atDay(number)
                        val kinds = byDate[date]?.kinds.orEmpty()
                        val visibleKinds = if (selectedKind == null) kinds else kinds.filter { it == selectedKind }
                        RosterCell(
                            date, visibleKinds, date == today, date == selectedDate, Modifier.weight(1f)
                        ) { onDate(date.takeUnless { it == selectedDate }) }
                    }
                }
            }
        }
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 4.dp).padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = selectedKind == null && selectedDate == null,
                onClick = { onKind(null) },
                label = { Text("전체 ${days.size}일") }
            )
            counts.forEach { (kind, count) ->
                val color = shiftColor(kind) ?: accent
                FilterChip(
                    selected = selectedKind == kind,
                    onClick = { onKind(kind.takeUnless { it == selectedKind }) },
                    leadingIcon = {
                        Box(Modifier.size(9.dp).background(color, RoundedCornerShape(3.dp)))
                    },
                    label = { Text("${shiftKindName(kind)} ${count}일") }
                )
            }
        }
    }
}

@Composable
private fun RosterCell(
    date: LocalDate, kinds: List<String>, today: Boolean, selected: Boolean, modifier: Modifier,
    onClick: () -> Unit
) {
    val kind = kinds.firstOrNull()
    val accent = ThemeState.accentColor
    val color = shiftColor(kind.orEmpty()) ?: accent
    val shape = RoundedCornerShape(10.dp)
    val fill = when {
        selected -> accent
        kind != null -> color.copy(alpha = if (ThemeState.isDark) .24f else .15f).compositeOver(GroupedCard)
        else -> GroupedCard
    }
    val border = if (today && !selected) Modifier.border(1.5.dp, accent.controlOn(fill), shape) else Modifier
    val description = buildString {
        if (today) append("오늘 ")
        append("${date.monthValue}월 ${date.dayOfMonth}일")
        if (kind != null) append(" " + kinds.joinToString(", ", transform = ::shiftKindName))
    }
    val interaction = if (kind == null) Modifier else Modifier.selectable(
        selected = selected, role = Role.Button, onClick = onClick
    )
    Column(
        modifier.padding(1.dp).clip(shape).background(fill).then(border).then(interaction)
            .clearAndSetSemantics { contentDescription = description }
            .heightIn(min = 48.dp).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.labelMedium,
            color = (if (selected) Color.White else if (kind == null) TextSecondary else TextPrimary).readableOn(fill),
            fontWeight = if (today || selected) FontWeight.Bold else FontWeight.Medium)
        if (kind != null) {
            Text(kind + if (kinds.size > 1) "+" else "", style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                color = (if (selected) Color.White else color).readableOn(fill))
        }
    }
}
