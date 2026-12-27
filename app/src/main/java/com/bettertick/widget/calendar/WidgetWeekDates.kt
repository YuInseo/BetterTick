package com.bettertick.widget.calendar

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.bettertick.data.model.KoreanHolidays
import com.bettertick.ui.theme.readableOn
import com.bettertick.widget.theme.WidgetPalette
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle as DayStyle
import java.util.Locale

/** The weekday and day number form a single target, even in the compact reminder. */
@Composable
internal fun WidgetWeekDates(
    dates: List<LocalDate>, today: LocalDate, selected: LocalDate, palette: WidgetPalette,
    weekdayHeight: Int, dateHeight: Int, fontScale: Float = 1f, select: ((LocalDate) -> Action)? = null
) {
    val system = LocalContext.current.resources.configuration.fontScale
    val narrow = dateHeight == STACKED_DATE_HEIGHT
    val diameter = minOf(28, dateHeight)
    val weekdaySize = minOf(13 * fontScale, weekdayHeight * .73f / system).sp
    val numberSize = minOf((if (narrow) 14 else 17) * fontScale, diameter * .72f / system, 19f / system).sp
    Row(GlanceModifier.fillMaxWidth().height((weekdayHeight + dateHeight).dp)) {
        for (day in dates) {
            val chosen = day == selected
            val current = day == today
            val holiday = KoreanHolidays.name(day)
            val weekday = day.dayOfWeek.getDisplayName(DayStyle.SHORT, Locale.KOREAN)
            val special = when {
                day.dayOfWeek == DayOfWeek.SUNDAY || holiday != null -> palette.sunday
                day.dayOfWeek == DayOfWeek.SATURDAY -> palette.saturday
                else -> null
            }
            val dayInk = (special ?: if (day < today) palette.text2 else palette.text).readableOn(palette.background)
            val labelInk = (if (chosen) palette.accent else special ?: palette.text2).readableOn(palette.background)
            val label = buildString {
                append("${day.monthValue}월 ${day.dayOfMonth}일 ${weekday}요일")
                if (holiday != null) append(", $holiday")
                if (current) append(", 오늘")
                if (chosen && select != null) append(", 선택됨")
            }
            val cell = GlanceModifier.defaultWeight().semantics { contentDescription = label }
            Column(
                modifier = if (select != null) cell.clickable(select(day)) else cell,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (weekdayHeight > 0) {
                    Box(GlanceModifier.fillMaxWidth().height(weekdayHeight.dp), contentAlignment = Alignment.Center) {
                        Text(weekday, style = TextStyle(color = ColorProvider(labelInk), fontSize = weekdaySize,
                            fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium), maxLines = 1)
                    }
                }
                Box(GlanceModifier.fillMaxWidth().height(dateHeight.dp), contentAlignment = Alignment.Center) {
                    val tile = GlanceModifier.width((if (narrow) 28 else diameter).dp).height(diameter.dp)
                    Box(
                        if (chosen) tile.background(ColorProvider(palette.dateFill)).cornerRadius(16.dp) else tile,
                        contentAlignment = Alignment.Center
                    ) {
                        Text(day.dayOfMonth.toString(), style = TextStyle(
                            color = ColorProvider(when {
                                chosen -> palette.dateInk
                                current -> palette.calendarTodayInk
                                else -> dayInk
                            }),
                            fontWeight = if (chosen || current) FontWeight.Bold else FontWeight.Medium,
                            fontSize = numberSize
                        ), maxLines = 1)
                    }
                    if (current && !chosen && !narrow) {
                        Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                            Box(GlanceModifier.width(10.dp).height(2.dp).background(
                                ColorProvider(palette.calendarTodayInk)).cornerRadius(1.dp)) {}
                        }
                    }
                }
            }
        }
    }
}
