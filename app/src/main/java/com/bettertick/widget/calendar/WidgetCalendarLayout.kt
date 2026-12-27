package com.bettertick.widget.calendar

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.background
import androidx.glance.layout.Box
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.unit.ColorProvider
import com.bettertick.widget.theme.WidgetPalette
import kotlin.math.ceil

internal const val SHIFT_CHIP_HEIGHT = 18
internal const val STACKED_DATE_HEIGHT = 20

@Composable
internal fun WidgetDateDivider(palette: WidgetPalette, gap: Int) {
    Spacer(GlanceModifier.height(gap.dp))
    Box(GlanceModifier.fillMaxWidth().height(1.dp)
        .background(ColorProvider(palette.text.copy(alpha = .27f)))) {}
    Spacer(GlanceModifier.height(gap.dp))
}

/** All dimensions are dp. Include the rule and its margins in the fixed header, so the
 * remaining height can be divided into complete, scrollable rows at fractional densities. */
internal class ReminderLayout(
    height: Float, scale: Float, showWeek: Boolean, showDetail: Boolean,
    shifts: Boolean, hasMarks: Boolean, fitted: Boolean, taskCount: Int
) {
    val weekdayScale = scale.coerceAtMost(1.25f)
    val weekday = ceil(18 * weekdayScale).toInt().coerceAtLeast(18) + 2
    private val marks = if (shifts) SHIFT_CHIP_HEIGHT + 10 else if (hasMarks) 8 else 0
    private val fullWeek = if (showWeek) weekday + 32 + marks + 4 else 0
    private val summary = ceil(20 * scale).toInt().coerceAtLeast(20) + 1
    private val fullHeader = 32 + 4 + fullWeek + 9 + summary
    private val inlineMin = (22 * scale + 4).coerceAtLeast(34f)
    private val minRow = if (showDetail) (39 * scale).coerceAtLeast(40f) else inlineMin
    val compact = if (fitted) height < fullHeader + 16 + minRow * (if (taskCount > 1) 2 else 1)
        else height < fullHeader + 65
    val short = compact && height < 148
    val edge = if (short) 2 else if (compact) 4 else if (fitted) 8 else 12
    val dividerGap = if (short) 2 else if (compact) 3 else 4
    private val compactWeek = if (!showWeek) 0 else (if (short) 0 else weekday) +
        (if (shifts) STACKED_DATE_HEIGHT + SHIFT_CHIP_HEIGHT else 32)
    val header = if (compact) 32 + compactWeek + 2 * dividerGap + 1 else fullHeader
    val available = (height - edge * 2 - header).coerceAtLeast(1f)
    private val preferInline = taskCount > 1 && available < 2 * minRow && available >= 2 * inlineMin
    val rows = if (preferInline) 2 else (available / minRow).toInt().coerceAtLeast(1)
    val inlineTime = fitted && (preferInline || available / rows < 39 * scale)

    fun rowHeight(density: Float) = ceil(available * density / rows) / density
}

/** Keep task names ahead of optional clock lines when resizing the seven-column widget. */
internal class WeeklyGridLayout(height: Float) {
    // Switch to the roomier date row only when three chips still fit below it.
    val compact = height < 167
    val edge = if (compact) 4 else 8
    val headerGap = if (compact) 2 else 4
    val weekday = if (compact) 18 else 20
    val date = if (compact) 24 else 26
    val dividerGap = if (compact) 2 else 4
    private val available = height - edge * 2 - 28 - headerGap - weekday - date - 2 * dividerGap - 1
    val rows = ((available + 2) / 22).toInt().coerceIn(1, 3)
    fun clockLines(shown: Int) = ((available + 2 - shown * 22) / 15).toInt().coerceIn(0, shown)
}
