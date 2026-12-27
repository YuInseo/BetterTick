package com.bettertick.widget.calendar

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.bettertick.R
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.controlOn
import com.bettertick.ui.theme.readableOn
import com.bettertick.ui.theme.swatchInk
import com.bettertick.widget.theme.WidgetIcon
import com.bettertick.widget.theme.WidgetPalette

@Composable
internal fun WidgetCalendarHeader(
    month: String,
    palette: WidgetPalette,
    previous: Action,
    next: Action,
    today: Action,
    add: Action,
    more: Action,
    weekly: Boolean = false,
    fontScale: Float = 1f
) {
    val height = if (weekly) 28 else 32
    val width = LocalSize.current.width.value - if (weekly) 20 else 24
    val system = LocalContext.current.resources.configuration.fontScale
    val narrow = width < 268
    val button = if (narrow) 27 else 32
    val todayWidth = if (narrow) 40 else 46
    val diameter = if (weekly) 24 else 28
    val accent = palette.accent.controlOn(palette.background)
    val ink = palette.text.readableOn(palette.background)

    // Reserve the controls first. Allow for the widest Korean range, "11월–12월",
    // and omit the decorative sticker before reducing the month at small widths.
    val space = width - (4 * button + todayWidth + 6) - 5
    val monthEm = if (month.length > 3) 5.2f else 2.4f
    val monthSize = minOf(
        (if (weekly) 19f else 20f) * fontScale,
        (if (weekly) 19f else 21f) / system,
        space.coerceAtLeast(1f) / (monthEm * system)
    )
    val sticker = ThemeState.styleSkin.stickerRes
    fun target(label: String, action: Action, size: Int = button) =
        GlanceModifier.width(size.dp).height(height.dp)
            .semantics { contentDescription = label }.clickable(action)

    Row(GlanceModifier.fillMaxWidth().height(height.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(month, maxLines = 1, style = TextStyle(
            color = ColorProvider(ink), fontSize = monthSize.sp, fontWeight = FontWeight.Bold
        ))
        if (sticker != null && space - monthEm * monthSize * system >= 56) {
            Spacer(GlanceModifier.width(4.dp))
            Image(ImageProvider(sticker), contentDescription = null,
                modifier = GlanceModifier.width(52.dp).height(26.dp))
        }
        Box(target("이전 주", previous), contentAlignment = Alignment.Center) {
            WidgetIcon(R.drawable.ic_widget_chevron_left, ink, 18.dp)
        }
        Box(target("다음 주", next), contentAlignment = Alignment.Center) {
            WidgetIcon(R.drawable.ic_widget_chevron_right, ink, 18.dp)
        }
        Spacer(GlanceModifier.defaultWeight())
        Box(target(if (weekly) "이번 주로 돌아가기" else "오늘로 이동", today, todayWidth),
            contentAlignment = Alignment.Center) {
            Box(GlanceModifier.width(todayWidth.dp).height(diameter.dp)
                .background(ColorProvider(palette.calendarSelection)).cornerRadius((diameter / 2).dp),
                contentAlignment = Alignment.Center) {
                Text("오늘", maxLines = 1, style = TextStyle(
                    color = ColorProvider(palette.calendarSelectionInk),
                    fontSize = minOf(13f * fontScale, 15f / system).sp, fontWeight = FontWeight.Bold
                ))
            }
        }
        Box(target("할 일 추가", add, button + 6), contentAlignment = Alignment.Center) {
            Box(GlanceModifier.size(diameter.dp).background(ColorProvider(accent)).cornerRadius((diameter / 2).dp),
                contentAlignment = Alignment.Center) {
                WidgetIcon(R.drawable.ic_widget_add, accent.swatchInk.readableOn(accent), 20.dp)
            }
        }
        Box(target(if (weekly) "Daydrift 열기" else "위젯 메뉴", more), contentAlignment = Alignment.Center) {
            WidgetIcon(if (weekly) R.drawable.ic_stat_bettertick else R.drawable.ic_widget_more, ink, 19.dp)
        }
    }
}
