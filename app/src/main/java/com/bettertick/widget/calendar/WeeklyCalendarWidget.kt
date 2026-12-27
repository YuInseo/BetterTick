package com.bettertick.widget.calendar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import android.content.Context
import android.graphics.Color as AndroidColor
import android.util.Log
import androidx.compose.ui.graphics.Color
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
import androidx.glance.appwidget.action.actionStartActivity as actionStartActivityWithIntent
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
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
    override val sizeMode = SizeMode.Exact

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

        val widgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(0)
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
            CalendarContent(today, anchorDate, weekDates, tasksByDate, listById, widgetId)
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
        listById: Map<String, TaskList>, widgetId: Int
    ) {
        val context = LocalContext.current
        val layout = WeeklyGridLayout(LocalSize.current.height.value)
        val palette = WidgetPalette.current()
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(palette.background))
                .cornerRadius(20.dp)
                .clickable(actionStartActivity<MainActivity>())
        ) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = layout.edge.dp)
            ) {
                WidgetCalendarHeader(
                    month = weekMonthLabel(anchorDate), palette = palette, weekly = true,
                    previous = selectWeekAction(anchorDate.minusWeeks(1).toString()),
                    next = selectWeekAction(anchorDate.plusWeeks(1).toString()),
                    today = selectWeekAction(TODAY_WEEK),
                    add = actionStartActivityWithIntent(QuickAddActivity.widgetIntent(context, anchorDate, widgetId)),
                    more = actionStartActivity<MainActivity>()
                )
                Spacer(GlanceModifier.height(layout.headerGap.dp))
                WidgetWeekDates(weekDates, today, today, palette, layout.weekday, layout.date)
                WidgetDateDivider(palette, layout.dividerGap)
                WeekRow(weekDates, tasksByDate, listById, layout)
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun WeekRow(
        weekDates: List<LocalDate>,
        tasksByDate: Map<LocalDate, List<Task>>,
        listById: Map<String, TaskList>,
        layout: WeeklyGridLayout
    ) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .fillMaxHeight()
        ) {
            weekDates.forEach { date ->
                DayCell(
                    date = date,
                    layout = layout,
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
        layout: WeeklyGridLayout,
        tasks: List<Task>,
        listById: Map<String, TaskList>,
        modifier: GlanceModifier
    ) {
        val shown = tasks.take(layout.rows)
        var clocks = layout.clockLines(shown.size)
        val scale = LocalContext.current.resources.configuration.fontScale
        val palette = WidgetPalette.current()
        val clockSize = (10 * minOf(1f, 1.04f / scale)).sp
        val description = tasks.joinToString(", ") { task ->
            val name = task.widgetShiftKind(date)?.let { task.widgetShiftTitle(it) } ?: task.title
            listOfNotNull(name, formatTimeRange(task)).joinToString(" ")
        }
        Column(
            modifier = modifier.padding(horizontal = 2.dp).semantics {
                contentDescription = "${date.monthValue}월 ${date.dayOfMonth}일 $description"
            },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            shown.forEachIndexed { index, task ->
                if (index > 0) Spacer(GlanceModifier.height(2.dp))
                val kind = task.widgetShiftKind(date)
                // A 24-hour start fits even a 250dp widget. TalkBack keeps the complete range.
                val time = task.dueDate?.toDate()?.toInstant()?.atZone(ZoneId.systemDefault())?.toLocalTime()
                val clock = if (clocks > 0 && time != null && time != LocalTime.MIDNIGHT) {
                    clocks--
                    "%02d:%02d".format(time.hour, time.minute)
                } else null
                if (kind != null) {
                    WidgetShiftChip(kind, palette, minOf(1f, 1.04f / scale))
                    if (clock != null) {
                        Text(
                            text = clock,
                            style = TextStyle(color = ColorProvider(palette.text2.readableOn(palette.background)),
                                fontSize = clockSize),
                            maxLines = 1
                        )
                    }
                } else TaskChip(task, listById, clock, scale)
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun TaskChip(task: Task, listById: Map<String, TaskList>, timeLabel: String?, scale: Float) {
        val list = listById[task.listId]
        val color = parseColor(list?.color, fallback = WidgetColorValues.blue)
        val fill = WidgetPalette.current().chipFill(color)
        val chipText = ColorProvider(color.readableOn(fill, 4.6f))
        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(if (timeLabel == null) 20.dp else 35.dp)
                .background(ColorProvider(fill))
                .cornerRadius(7.dp)
                .padding(horizontal = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = task.title,
                style = TextStyle(
                    color = chipText,
                    fontSize = (13 * minOf(1f, 1.04f / scale)).sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
            if (timeLabel != null) {
                Text(
                    text = timeLabel,
                    style = TextStyle(
                        color = chipText,
                        fontSize = (10 * minOf(1f, 1.04f / scale)).sp,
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
