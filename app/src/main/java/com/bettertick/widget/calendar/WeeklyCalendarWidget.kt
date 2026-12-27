package com.bettertick.widget.calendar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionSendBroadcast
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import com.bettertick.overlay.QuickOverlayReceiver
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.bettertick.MainActivity
import com.bettertick.QuickAddActivity
import com.bettertick.data.model.Task
import com.bettertick.data.model.TaskList
import com.bettertick.ui.screens.calendar.CalendarPrefs
import com.bettertick.ui.theme.readableOn
import com.bettertick.widget.WidgetServiceLocator
import com.bettertick.widget.theme.WidgetColors
import com.bettertick.widget.theme.WidgetColorValues
import com.bettertick.widget.theme.WidgetPalette
import com.bettertick.widget.util.WidgetDateUtils
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Weekly calendar widget — Samsung-Calendar-style row of 7 day columns with
 * up to 3 task chips per day, color-coded by list color. Tapping any chip,
 * day, or background opens the main app.
 */
class WeeklyCalendarWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Log.i("WeeklyCalendarWidget", "provideGlance start id=$id")
        val initialTasks = WidgetServiceLocator.tasksCache.initial {
            WidgetServiceLocator.safeLoad(emptyList()) {
                WidgetServiceLocator.taskRepository.observeAllTasks().first()
            }
        }
        val initialLists = WidgetServiceLocator.listsCache.initial {
            WidgetServiceLocator.safeLoad(emptyList<TaskList>()) {
                WidgetServiceLocator.listRepository.observeLists().first()
            }
        }

        provideContent {
            // Follow the live caches — update() only re-runs this composition.
            val liveTasks by WidgetServiceLocator.tasksCache.snapshots.collectAsState()
            val tasks = liveTasks ?: initialTasks
            val liveLists by WidgetServiceLocator.listsCache.snapshots.collectAsState()
            val listById = (liveLists ?: initialLists).associateBy { it.id }
            val state = currentState<Preferences>()
            val today = WidgetDateUtils.today()
            val anchorDate = displayedWeek(state, today)
            val weekDates = WidgetDateUtils.weekDates(anchorDate)
            val showRotation = CalendarPrefs.showWeeklyRotation
            val tasksByDate = weekDates.associateWith { weeklyWidgetTasks(tasks, it, showRotation) }
            CalendarContent(today, anchorDate, weekDates, tasksByDate, listById)
        }
    }

    companion object {
        val ANCHOR_DATE_KEY = stringPreferencesKey("weekly_anchor_date")

        internal fun displayedWeek(state: Preferences, today: LocalDate): LocalDate =
            state[ANCHOR_DATE_KEY]?.let(::parseWeekDate) ?: today
    }

    @androidx.compose.runtime.Composable
    private fun CalendarContent(
        today: LocalDate,
        anchorDate: LocalDate,
        weekDates: List<LocalDate>,
        tasksByDate: Map<LocalDate, List<Task>>,
        listById: Map<String, TaskList>
    ) {
        val scale = LocalContext.current.resources.configuration.fontScale
        val compact = LocalSize.current.height < 135.dp
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(WidgetColors.background)
                .cornerRadius(20.dp)
                .clickable(actionStartActivity<MainActivity>())
        ) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = if (compact) 4.dp else 10.dp)
            ) {
                HeaderRow(anchorDate)
                Spacer(GlanceModifier.height(if (compact) 2.dp else 6.dp))
                if (!compact || scale <= 1.35f) DayOfWeekRow()
                Spacer(GlanceModifier.height(2.dp))
                WeekRow(today, weekDates, tasksByDate, listById)
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun HeaderRow(anchorDate: LocalDate) {
        val context = LocalContext.current
        val prevWeek = anchorDate.minusWeeks(1)
        val nextWeek = anchorDate.plusWeeks(1)
        val addIntent = Intent(QuickOverlayReceiver.ACTION_QUICK_ADD).apply {
            setClass(context, QuickOverlayReceiver::class.java)
        }
        val monthName = weekMonthLabel(anchorDate)
        val palette = WidgetPalette.current()
        val scale = context.resources.configuration.fontScale
        val compact = LocalSize.current.width < 278.dp
        val monthSize = if (compact && monthName.length > 3) 11f else 14f

        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .width(40.dp)
                    .height(28.dp)
                    .background(ColorProvider(palette.calendarSelection))
                    .cornerRadius(9.dp)
                    .semantics { contentDescription = "이번 주로 돌아가기" }
                    .clickable(selectWeekAction(TODAY_WEEK)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "오늘",
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(palette.calendarSelectionInk),
                        fontSize = (12 * minOf(1f, 1.30f / scale)).sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            Box(
                modifier = GlanceModifier.defaultWeight(),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = GlanceModifier
                            .width(28.dp)
                            .height(28.dp)
                            .semantics { contentDescription = "이전 주" }
                            .clickable(selectWeekAction(prevWeek.toString())),
                        contentAlignment = Alignment.Center
                    ) {
                        com.bettertick.widget.theme.WidgetIcon(com.bettertick.R.drawable.ic_widget_chevron_left, com.bettertick.widget.theme.WidgetColorValues.textPrimary, 17.dp)
                    }
                    Text(
                        text = monthName,
                        maxLines = 1,
                        style = TextStyle(
                            color = WidgetColors.textPrimary,
                            fontSize = (monthSize * minOf(1f, (if (compact) 1f else 1.3f) / scale)).sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Box(
                        modifier = GlanceModifier
                            .width(28.dp)
                            .height(28.dp)
                            .semantics { contentDescription = "다음 주" }
                            .clickable(selectWeekAction(nextWeek.toString())),
                        contentAlignment = Alignment.Center
                    ) {
                        com.bettertick.widget.theme.WidgetIcon(com.bettertick.R.drawable.ic_widget_chevron_right, com.bettertick.widget.theme.WidgetColorValues.textPrimary, 17.dp)
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = GlanceModifier
                        .width(28.dp)
                        .height(28.dp)
                        .semantics { contentDescription = "할 일 추가" }
                        .clickable(actionSendBroadcast(addIntent)),
                    contentAlignment = Alignment.Center
                ) {
                    com.bettertick.widget.theme.WidgetIcon(com.bettertick.R.drawable.ic_widget_add, com.bettertick.widget.theme.WidgetColorValues.textPrimary, 18.dp)
                }
                Box(
                    modifier = GlanceModifier
                        .width(20.dp)
                        .height(28.dp)
                        .semantics { contentDescription = "Daydrift 열기" }
                        .clickable(actionStartActivity<MainActivity>()),
                    contentAlignment = Alignment.Center
                ) {
                    com.bettertick.widget.theme.WidgetIcon(com.bettertick.R.drawable.ic_widget_more, com.bettertick.widget.theme.WidgetColorValues.textPrimary, 16.dp)
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun DayOfWeekRow() {
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            for (i in 0..6) {
                Box(
                    modifier = GlanceModifier.defaultWeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = WidgetDateUtils.dayOfWeekKoreanSunFirst(i),
                        style = TextStyle(
                            color = WidgetColors.textTertiary,
                            fontSize = 10.sp
                        )
                    )
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun WeekRow(
        today: LocalDate,
        weekDates: List<LocalDate>,
        tasksByDate: Map<LocalDate, List<Task>>,
        listById: Map<String, TaskList>
    ) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .fillMaxHeight()
        ) {
            weekDates.forEach { date ->
                DayCell(
                    date = date,
                    isToday = date == today,
                    tasks = tasksByDate[date].orEmpty(),
                    listById = listById,
                    modifier = GlanceModifier.defaultWeight().fillMaxHeight()
                )
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun DayCell(
        date: LocalDate,
        isToday: Boolean,
        tasks: List<Task>,
        listById: Map<String, TaskList>,
        modifier: GlanceModifier
    ) {
        Column(
            modifier = modifier.padding(horizontal = 1.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = GlanceModifier
                    .width(20.dp)
                    .height(20.dp)
                    .let {
                        if (isToday) it
                            .background(WidgetColors.today)
                            .cornerRadius(10.dp)
                        else it
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = date.dayOfMonth.toString(),
                    style = TextStyle(
                        color = if (isToday) WidgetColors.onToday else WidgetColors.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal
                    )
                )
            }
            Spacer(GlanceModifier.height(2.dp))
            tasks.forEach { task ->
                val kind = task.widgetShiftKind(date)
                if (kind != null) {
                    val scale = LocalContext.current.resources.configuration.fontScale
                    val palette = WidgetPalette.current()
                    WidgetShiftChip(kind, palette, minOf(1f, 1.04f / scale))
                    // On taller widgets keep the shift start without displacing the chip.
                    val time = task.dueDate?.toDate()?.toInstant()?.atZone(ZoneId.systemDefault())?.toLocalTime()
                    if (LocalSize.current.height >= 135.dp && time != null && time != LocalTime.MIDNIGHT) {
                        Text(
                            text = "%02d:%02d".format(time.hour, time.minute),
                            style = TextStyle(color = ColorProvider(palette.text2.readableOn(palette.background)),
                                fontSize = (9 * minOf(1f, 1.08f / scale)).sp),
                            maxLines = 1
                        )
                    }
                } else TaskChip(task, listById)
                Spacer(GlanceModifier.height(2.dp))
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun TaskChip(task: Task, listById: Map<String, TaskList>) {
        val list = listById[task.listId]
        val color = parseColor(list?.color, fallback = WidgetColorValues.blue)
        val timeLabel = formatTimeRange(task)
        val chipText = ColorProvider(if (color.luminance() > .18f) Color.Black else Color.White)
        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(ColorProvider(color))
                .cornerRadius(3.dp)
                .padding(horizontal = 3.dp, vertical = 2.dp)
        ) {
            Text(
                text = task.title,
                style = TextStyle(
                    color = chipText,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
            if (timeLabel != null) {
                Text(
                    text = timeLabel,
                    style = TextStyle(
                        color = chipText,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    maxLines = 1
                )
            }
        }
    }

    /** Korean "오후4:00-5:00" style range for timed tasks; null for all-day
     *  (midnight dueDate) so the chip stays compact. End period is dropped
     *  when start/end share the same AM/PM to save horizontal space. */
    private fun formatTimeRange(task: Task): String? {
        val start = task.dueDate?.toDate()?.toInstant()
            ?.atZone(ZoneId.systemDefault())?.toLocalTime() ?: return null
        if (start == LocalTime.MIDNIGHT) return null
        val dur = task.durationMinutes
        val end = if (dur > 0) start.plusMinutes(dur.toLong()) else start
        val startLabel = koreanClock(start)
        if (dur <= 0) return startLabel
        val samePeriod = (start.hour < 12) == (end.hour < 12)
        val endLabel = if (samePeriod) shortClock(end) else koreanClock(end)
        return "$startLabel-$endLabel"
    }

    private fun koreanClock(t: LocalTime): String {
        val period = if (t.hour < 12) "오전" else "오후"
        val h = ((t.hour + 11) % 12) + 1
        return "$period$h:%02d".format(t.minute)
    }

    private fun shortClock(t: LocalTime): String {
        val h = ((t.hour + 11) % 12) + 1
        return "$h:%02d".format(t.minute)
    }

    private fun parseColor(hex: String?, fallback: Color): Color {
        if (hex.isNullOrBlank()) return fallback
        return runCatching { Color(AndroidColor.parseColor(hex)) }.getOrDefault(fallback)
    }

    private fun selectWeekAction(value: String) = actionRunCallback<SelectWidgetWeekAction>(
        actionParametersOf(SelectWidgetWeekAction.WeekKey to value)
    )
}
