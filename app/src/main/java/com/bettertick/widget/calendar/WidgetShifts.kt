package com.bettertick.widget.calendar

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.bettertick.data.model.SHIFT_KINDS
import com.bettertick.data.model.Task
import com.bettertick.data.model.abandonedOn
import com.bettertick.data.model.forDay
import com.bettertick.data.model.isShiftTask
import com.bettertick.data.model.normalizeShiftLabel
import com.bettertick.data.model.occursOn
import com.bettertick.data.model.shiftKind
import com.bettertick.data.model.shiftKindName
import com.bettertick.data.model.shiftKindOn
import com.bettertick.data.model.showOnSchedule
import com.bettertick.ui.screens.calendar.CalendarPrefs
import com.bettertick.ui.theme.readableOn
import com.bettertick.ui.theme.workShiftColor
import com.bettertick.widget.theme.WidgetPalette
import java.time.LocalDate

internal fun Task.isWidgetShift() = dueDate != null && parentId.isBlank() && isShiftTask()

/** Use the day-specific override; a skipped or cancelled occurrence must never claim a chip. */
internal fun Task.widgetShiftKind(day: LocalDate): String? {
    if (!isWidgetShift() || abandonedOn(day) || !occursOn(day)) return null
    val kind = shiftKind(shiftKindOn(day))
    return if (kind in SHIFT_KINDS || kind == "당직") kind else shiftKind(title)
}

/** Keep a legacy parenthetical note even when the shift name changes for just this date. */
internal fun Task.widgetShiftTitle(kind: String): String =
    shiftKindName(kind) + title.trim().removePrefix(normalizeShiftLabel(title))

/** The reminder strip has exactly one chip. Use its existing per-widget visibility filter. */
internal fun reminderShiftKind(rows: List<Task>, day: LocalDate): String? =
    CalendarPrefs.shiftsFirst(day, rows).firstNotNullOfOrNull { it.widgetShiftKind(day) }

/** Apply visibility to each occurrence before counting, choosing a chip or clipping rows. */
internal fun widgetTasksOnDay(
    tasks: List<Task>, day: LocalDate, showRotation: Boolean, showCompleted: Boolean
): List<Task> = tasks.asSequence()
    .filter { it.occursOn(day) && it.showOnSchedule(day, showRotation) }
    .map { it.forDay(day) }
    .filter { showCompleted || (!it.isCompleted && !it.isAbandoned) }
    .toList()

/** Prioritize the day's rotation before the weekly grid clips a busy date to three rows. */
internal fun weeklyWidgetTasks(tasks: List<Task>, day: LocalDate, showRotation: Boolean): List<Task> {
    val rows = widgetTasksOnDay(tasks, day, showRotation, showCompleted = false)
    return CalendarPrefs.shiftsFirst(day, rows).take(3)
}

internal fun WidgetPalette.shiftTint(kind: String): Color =
    workShiftColor(kind, dark = text.luminance() > background.luminance()) ?: accent

/** Opaque pills stay readable even if the user makes the widget backdrop transparent. */
@Composable
internal fun WidgetShiftChip(kind: String, palette: WidgetPalette, scale: Float) {
    val tint = palette.shiftTint(kind)
    val fill = tint.copy(alpha = .24f).compositeOver(palette.background)
    Box(
        modifier = GlanceModifier.fillMaxWidth().height(SHIFT_CHIP_HEIGHT.dp).background(ColorProvider(fill)).cornerRadius(5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = kind.take(1),
            style = TextStyle(color = ColorProvider(tint.readableOn(fill, 4.6f)), fontSize = (12 * scale).sp,
                fontWeight = FontWeight.Bold),
            maxLines = 1
        )
    }
}
