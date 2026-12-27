package com.bettertick.widget.calendar

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.SizeMode
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity as actionStartActivityWithIntent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.currentState
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.bettertick.MainActivity
import com.bettertick.QuickAddActivity
import com.bettertick.R
import com.bettertick.data.model.Task
import com.bettertick.data.model.TaskList
import com.bettertick.ui.screens.calendar.CalendarPrefs
import com.bettertick.widget.WidgetServiceLocator
import com.bettertick.widget.theme.WidgetPalette
import com.bettertick.widget.theme.WidgetColorValues
import com.bettertick.ui.theme.ThemeState
import com.bettertick.data.model.forDay
import com.bettertick.data.model.occursOn
import com.bettertick.data.model.usesWorkPresentation
import com.bettertick.data.model.groupedUnderParents
import com.bettertick.data.model.subtaskDepths
import com.bettertick.data.model.leaveOn
import com.bettertick.data.model.shiftKindOn
import com.bettertick.data.model.shiftTitleOn
import com.bettertick.widget.util.WidgetDateUtils
import com.bettertick.widget.util.WidgetDateUtils.localDueDate
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.ceil

/** Leave colours for the widget: soft coral 병가, mint 연차, amber 특휴, lilac 지휴 —
 *  used as tints (like the shift chips), never as loud solid blocks. */
private fun widgetLeaveColor(type: String): Color = when (type) {
    "병가" -> Color(0xFFFF8A80)
    "전병가" -> Color(0xFFFF9DB7)
    "후병가" -> Color(0xFFE9A0D3)
    "연차" -> Color(0xFF5FCB8F)
    "전반차" -> Color(0xFF76DFAD)
    "후반차" -> Color(0xFF86DCCC)
    "특휴" -> Color(0xFFF2B35B)
    else -> Color(0xFFA992F2)
}

/** 위젯 설정 > 글자 크기. */
private fun fontScale(size: String): Float = when (size) {
    "small" -> 0.88f
    "large" -> 1.15f
    else -> 1f
}

/** AppWidget id of the widget being composed (per-widget settings & taps). */
private val LocalWidgetId = androidx.compose.runtime.staticCompositionLocalOf { 0 }

class ReminderWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Log.i("ReminderWidget", "provideGlance start id=$id")
        // Read from the hot cache kept in sync by BetterTickApplication. If
        // the cache is still empty (e.g. widget rendered before auth/Firestore
        // warmed up), fall back to a one-shot cold read so the first paint
        // after a cold boot still shows real data.
        val cachedTasks = WidgetServiceLocator.tasksCache.value
        val initialTasks = if (cachedTasks.isNotEmpty()) cachedTasks else
            WidgetServiceLocator.safeLoad(emptyList()) {
                WidgetServiceLocator.taskRepository.observeAllTasks().first()
            }
        val cachedLists = WidgetServiceLocator.listsCache.value
        val initialLists = if (cachedLists.isNotEmpty()) cachedLists else
            WidgetServiceLocator.safeLoad(emptyList<TaskList>()) {
                WidgetServiceLocator.listRepository.observeLists().first()
            }
        val widgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(0)

        provideContent {
            // Re-read everything settings-related on each composition.
            // Glance's update() does NOT re-invoke provideGlance on Glance
            // 1.1 — only the composition re-runs. Keeping the read inside
            // the composable means every SETTINGS_VERSION_KEY bump picks
            // up the fresh SharedPreferences.
            val ctxInside = LocalContext.current
            // Follow the live cache: update() only re-runs this composition,
            // so a list captured above would keep showing the pre-tap state
            // (e.g. a checkbox that never turns into ✓).
            val liveTasks by WidgetServiceLocator.tasksCache.collectAsState()
            val tasks = if (liveTasks.isNotEmpty()) liveTasks else initialTasks
            val liveLists by WidgetServiceLocator.listsCache.collectAsState()
            val listById = (if (liveLists.isNotEmpty()) liveLists else initialLists).associateBy { it.id }
            val settings = WidgetServiceLocator.reminderSettings(ctxInside, widgetId)
            val state = currentState<Preferences>()
            val today = WidgetDateUtils.today()
            val selectedDate = displayedDate(state, today)
            val menuOpen = state[MENU_OPEN_KEY] ?: false
            Log.i(
                "ReminderWidget",
                "render selectedDate=$selectedDate menuOpen=$menuOpen " +
                    "opacity=${settings.opacity} showCompleted=${settings.showCompleted} showDetail=${settings.showDetail}"
            )

            val weekDates = WidgetDateUtils.weekDates(selectedDate)
            // `occursOn` expands each task's repeat rule so the dot/filter
            // reflects every date the task applies to — not just the due
            // date. Daily/weekly/monthly/yearly/weekdays all handled.
            val visible = tasks.filter {
                settings.accepts(it)
            }
            // How many (non-shift) tasks each day has, for the little dots (max 3).
            val taskCount = weekDates.associateWith { d ->
                visible.count { !it.usesWorkPresentation() && it.occursOn(d) &&
                    (settings.showCompleted || it.forDay(d).let { row -> !row.isCompleted && !row.isAbandoned }) }.coerceAtMost(3)
            }
            // 근무 그 날의 종류 (주간/야간/비번/휴무) — shown as a small chip under each date.
            val shiftOn = weekDates.associateWith { d ->
                visible.firstOrNull { it.usesWorkPresentation() && it.occursOn(d) }?.shiftKindOn(d)?.takeIf { it.isNotBlank() }
            }
            // 병가·연차·특휴 that day: its own solid chip instead of the shift's.
            val leaveOnDay = weekDates.associateWith { d ->
                visible.firstOrNull { it.usesWorkPresentation() && it.occursOn(d) }?.leaveOn(d)
            }
            // 기한 지난 할일 포함: unfinished one-off tasks from earlier days
            // are listed under today, like TickTick's 오늘 view.
            val overdue = if (settings.showOverdue && selectedDate == today) {
                visible.filter { t ->
                    !t.isCompleted && !t.isAbandoned && t.repeatRule.isNullOrBlank() && !t.usesWorkPresentation() &&
                        (t.localDueDate()?.isBefore(today) == true)
                }
            } else emptyList()
            val comparator: Comparator<Task> = when (settings.sort) {
                "priority" -> compareByDescending<Task> { it.priority }
                    .thenBy { it.dueDate?.toDate()?.time ?: Long.MAX_VALUE }
                "title" -> compareBy<Task> { it.title.lowercase() }
                // Time of day (repeating tasks keep their series start date, so
                // compare the clock time); untimed last — same as the calendar.
                else -> compareBy<Task> { t ->
                    t.dueDate?.toDate()?.toInstant()?.atZone(ZoneId.systemDefault())?.toLocalTime()
                        ?.takeIf { it != java.time.LocalTime.MIDNIGHT }?.toSecondOfDay() ?: Int.MAX_VALUE
                }
            }
            val sortedTasks = (overdue + visible.filter { it.occursOn(selectedDate) }
                // 날짜별 체크: a repeat shows that day's done state.
                .map { it.forDay(selectedDate) }
                .filter { settings.showCompleted || (!it.isCompleted && !it.isAbandoned) })
                .distinctBy { it.id }
                // Finished tasks sink to the bottom.
                .sortedWith(
                    compareBy<Task> { it.isCompleted || it.isAbandoned }
                        // 근무(주/야/비/휴) first, like the calendar.
                        .thenBy { if (it.usesWorkPresentation()) 0 else 1 }
                        .then(comparator)
                )
            val dayTasks = CalendarPrefs.applyDayOrder(selectedDate, sortedTasks).groupedUnderParents()

            androidx.compose.runtime.CompositionLocalProvider(LocalWidgetId provides widgetId) {
                ReminderContent(today, selectedDate, weekDates, taskCount, shiftOn, leaveOnDay, dayTasks, listById, settings, menuOpen)
            }
        }
    }

    companion object {
        // Glance state keys, shared with WidgetActionDispatcher. These live
        // in Glance's own per-widget Preferences datastore — Glance's change
        // detection tracks them and triggers re-composition on write.
        val SELECTED_DATE_KEY = stringPreferencesKey("selected_date")
        private val PICKED_ON = stringPreferencesKey("selected_on")
        val MENU_OPEN_KEY = booleanPreferencesKey("menu_open")

        internal fun selectDate(prefs: MutablePreferences, date: String, today: LocalDate = WidgetDateUtils.today()) {
            prefs[SELECTED_DATE_KEY] = date
            prefs[PICKED_ON] = today.toString()
            prefs[MENU_OPEN_KEY] = false
        }

        internal fun displayedDate(state: Preferences, today: LocalDate): LocalDate {
            if (state[PICKED_ON] != today.toString()) return today
            val date = state[SELECTED_DATE_KEY] ?: return today
            return runCatching { LocalDate.parse(date) }.getOrDefault(today)
        }
    }

    @androidx.compose.runtime.Composable
    private fun ReminderContent(
        today: LocalDate,
        selectedDate: LocalDate,
        weekDates: List<LocalDate>,
        taskCount: Map<LocalDate, Int>,
        shiftOn: Map<LocalDate, String?>,
        leaveOnDay: Map<LocalDate, String?>,
        tasks: List<Task>,
        listById: Map<String, TaskList>,
        settings: WidgetServiceLocator.ReminderSettings,
        menuOpen: Boolean
    ) {
        val pal = WidgetPalette.current(settings.theme)
        val fs = fontScale(settings.fontSize)
        val baseBg = pal.backdrop(settings.opacity)
        val sticker = ThemeState.styleSkin.stickerRes
        val size = LocalSize.current
        val fitted = tasks.isNotEmpty() && !settings.isMemo
        val shifts = shiftOn.values.any { it != null } || leaveOnDay.values.any { it != null }
        val hasMarks = shifts || taskCount.values.any { it > 0 }
        val context = LocalContext.current
        val systemScale = context.resources.configuration.fontScale
        val scale = fs * systemScale
        // A ListView otherwise starts the next checkbox even when only a few pixels remain.
        // Reserve a bounded calendar and split the rest into full, scrollable task rows.
        val minRow = if (settings.showDetail) (34 * scale).coerceAtLeast(38f) else 34f
        val weekday = ceil(16 * scale).toInt().coerceAtLeast(16) + 2
        val marks = if (!hasMarks) 0 else if (shifts) 30 else 10
        val week = if (settings.showWeek) 32 + weekday + marks + 10 else 9
        val summary = ceil(18 * scale).toInt().coerceAtLeast(18) + 10
        val fullHeader = 32 + 4 + week + summary
        // Removing the retired shift mark reduces the estimated header height.
        // Still use the compact header when a full one would leave only one row.
        val targetRows = if (tasks.size > 1) 2 else 1
        val compact = if (fitted) size.height.value < fullHeader + 16 + minRow * targetRows
            else sticker != null && size.height < (if (settings.showWeek) 195.dp else 150.dp)
        val short = compact && size.height < 148.dp
        val edge = if (compact) 4 else if (fitted) 8 else 12
        val compactWeek = if (!settings.showWeek) 9 else if (short) 35 else 35 + weekday
        val headerHeight = if (compact) 32 + compactWeek else fullHeader
        val available = (size.height.value - edge * 2 - headerHeight).coerceAtLeast(1f)
        // At large type sizes two inline rows can still fit when two stacked rows cannot.
        val inlineMin = (22 * scale + 6).coerceAtLeast(36f)
        val preferInline = tasks.size > 1 && available < 2 * minRow && available >= 2 * inlineMin
        val rows = if (preferInline) 2 else (available / minRow).toInt().coerceAtLeast(1)
        val density = context.resources.displayMetrics.density
        val rowHeight = (ceil(available * density / rows) / density).dp
        val inlineTime = fitted && (preferInline || rowHeight.value < 35 * scale + 2)
        // Outer Box stacks the menu overlay on top of the main Column.
        // NOTE: do not set `contentAlignment` on this Box — Glance applies
        // that alignment to every child including the fillMaxSize content
        // Column, which can cause the inner Row width to shrink and drop
        // the last columns of the week strip.
        // Outer clickable opens the app for any tap that isn't claimed by a
        // child clickable (header buttons, date cells, task rows, etc.).
        // In Glance, child clickables override the parent's, so the inner
        // controls keep their dedicated actions.
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(baseBg))
                .cornerRadius(20.dp)
                .clickable(actionStartActivity<MainActivity>())
        ) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .padding(vertical = edge.dp)
            ) {
                val header = GlanceModifier.fillMaxWidth().padding(horizontal = 12.dp)
                Column(modifier = if (fitted) header.height(headerHeight.dp) else header) {
                    HeaderRow(today, selectedDate, pal, fs)
                    if (!compact) Spacer(GlanceModifier.height(if (fitted) 4.dp else if (sticker != null) 5.dp else 8.dp))
                    if (settings.showWeek) {
                        // The week and tasks share the root background, including its opacity.
                        Column(modifier = if (sticker != null) GlanceModifier.fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = if (compact) 0.dp else 4.dp)
                            else GlanceModifier.fillMaxWidth()) {
                            if (!short) {
                                DayOfWeekRow(pal, fs)
                                Spacer(GlanceModifier.height(2.dp))
                            }
                            // Keep two digits inside the 28dp selection tile at enlarged font sizes.
                            DatesRow(today, selectedDate, weekDates, pal, minOf(fs, 1.30f / systemScale))
                            if (hasMarks && !compact) {
                                Spacer(GlanceModifier.height(2.dp))
                                DotsRow(weekDates, taskCount, shiftOn, leaveOnDay, selectedDate, fs, pal, shifts)
                            }
                        }
                        Spacer(GlanceModifier.height(if (compact) 3.dp else 5.dp))
                    }
                    if ((sticker == null && !fitted) || !settings.showWeek) {
                        Box(modifier = GlanceModifier.fillMaxWidth().height(1.dp)
                            .background(ColorProvider(pal.text3.copy(alpha = 0.18f)))) {}
                        Spacer(GlanceModifier.height(8.dp))
                    }
                    if (!compact && (tasks.isNotEmpty() || sticker == null || !settings.showWeek)) {
                        DaySummary(today, selectedDate, tasks, pal, fs)
                        if (!fitted) Spacer(GlanceModifier.height(6.dp))
                    }
                }

                if (tasks.isEmpty()) {
                    val addIntent = QuickAddActivity.widgetIntent(context, selectedDate, LocalWidgetId.current)
                    val holiday = com.bettertick.data.model.KoreanHolidays.name(selectedDate)
                    Column(
                        modifier = (if (sticker != null) GlanceModifier.fillMaxSize()
                            else GlanceModifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp))
                            .clickable(actionStartActivityWithIntent(addIntent)),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (sticker != null && !compact) {
                            // Give the illustration only the space left by the label and add action.
                            Image(ImageProvider(sticker), contentDescription = null,
                                modifier = GlanceModifier.width(152.dp).defaultWeight())
                        }
                        if (!short) Text(
                            text = when {
                                settings.isFiltered -> "필터에 맞는 할 일이 없어요"
                                holiday != null -> "$holiday · 쉬는 날이에요"
                                selectedDate == today -> "오늘은 여유로운 날이에요"
                                sticker != null -> "${selectedDate.monthValue}월 ${selectedDate.dayOfMonth}일은 할 일이 없어요"
                                else -> "할 일이 없어요"
                            },
                            style = TextStyle(color = ColorProvider(pal.text2), fontSize = (12 * fs).sp)
                        )
                        if (!short) Spacer(GlanceModifier.height(if (sticker != null && !compact) 7.dp else 4.dp))
                        Text(
                            text = when {
                                short && settings.isFiltered -> "필터에 맞는 할 일이 없어요"
                                sticker != null -> "＋ 할 일 추가"
                                else -> "+ 눌러서 할 일 추가"
                            },
                            modifier = if (sticker != null && !compact) GlanceModifier.padding(vertical = 6.dp)
                                else GlanceModifier,
                            style = TextStyle(color = ColorProvider(pal.accent), fontSize = (if (sticker != null) 12 * fs else 11 * fs).sp, fontWeight = FontWeight.Medium)
                        )
                    }
                } else {
                    val depths = tasks.subtaskDepths()
                    LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                        items(tasks, itemId = { it.id.hashCode().toLong() }) { task ->
                            val depth = depths[task.id] ?: 0
                            val row = if (fitted) GlanceModifier.fillMaxWidth().height(rowHeight)
                                else GlanceModifier.fillMaxWidth().padding(vertical = 5.dp)
                            Column(
                                modifier = row.padding(start = (12 + 10 * depth).dp, end = 12.dp)
                                    .clickable(
                                        if (task.usesWorkPresentation()) actionStartActivity<MainActivity>()
                                        else actionStartActivityWithIntent(
                                            WidgetTaskMenuActivity.intent(context, task.id, selectedDate)
                                        )
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TaskRow(task, listById, settings.showDetail, pal, fs, selectedDate, settings.isMemo, inlineTime)
                            }
                        }
                    }
                }
            }

            // Overflow menu overlay — shown only when the user taps ⋮.
            // Wrapped in its own fillMaxSize Box with TopEnd alignment so
            // the menu positions itself without affecting the main Column's
            // available width (see Box alignment caveat above).
            if (menuOpen) {
                Box(
                    modifier = GlanceModifier.fillMaxSize(),
                    contentAlignment = Alignment.TopEnd
                ) {
                    Column(
                        modifier = GlanceModifier
                            .padding(top = 44.dp, end = 10.dp)
                            .background(ColorProvider(pal.menu))
                            .cornerRadius(14.dp)
                    ) {
                        MenuItem(
                            pal = pal,
                            label = "새로 고침",
                            intent = dispatcherIntent(
                                context,
                                WidgetActionDispatcher.ACTION_REFRESH,
                                LocalWidgetId.current
                            )
                        )
                        MenuItem(
                            pal = pal,
                            label = "설정",
                            intent = dispatcherIntent(
                                context,
                                WidgetActionDispatcher.ACTION_OPEN_SETTINGS,
                                LocalWidgetId.current
                            )
                        )
                    }
                }
            }
        }
    }

    /** "오늘 · 3개 남음 · 2개 완료" (or the picked day, with its holiday name). */
    @androidx.compose.runtime.Composable
    private fun DaySummary(today: LocalDate, selectedDate: LocalDate, tasks: List<Task>, pal: WidgetPalette, fs: Float) {
        val plain = tasks.filter { !it.usesWorkPresentation() }
        val done = plain.count { it.isCompleted || it.isAbandoned }
        val left = plain.size - done
        val dayLabel = when (selectedDate) {
            today -> "오늘"
            today.plusDays(1) -> "내일"
            today.minusDays(1) -> "어제"
            else -> "${selectedDate.monthValue}월 ${selectedDate.dayOfMonth}일 " +
                selectedDate.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.KOREAN)
        }
        val holiday = com.bettertick.data.model.KoreanHolidays.name(selectedDate)
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = dayLabel + (holiday?.let { " · $it" } ?: ""),
                style = TextStyle(
                    color = ColorProvider(if (holiday != null) pal.sunday else pal.text),
                    fontSize = (12 * fs).sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Spacer(GlanceModifier.defaultWeight())
            if (plain.isNotEmpty()) {
                Text(
                    text = if (left == 0) "모두 완료 ✓" else "${left}개 남음" + if (done > 0) " · ${done}개 완료" else "",
                    style = TextStyle(
                        color = ColorProvider(if (left == 0) pal.complete else pal.text2),
                        fontSize = (11 * fs).sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun MenuItem(pal: WidgetPalette, label: String, intent: Intent) {
        Box(
            modifier = GlanceModifier
                .clickable(actionStartActivityWithIntent(intent))
                .padding(horizontal = 22.dp, vertical = 14.dp)
        ) {
            Text(
                text = label,
                style = TextStyle(
                    color = ColorProvider(pal.text),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            )
        }
    }

    @androidx.compose.runtime.Composable
    private fun HeaderRow(today: LocalDate, selectedDate: LocalDate, pal: WidgetPalette, fs: Float) {
        val context = LocalContext.current
        val prevWeek = selectedDate.minusWeeks(1)
        val nextWeek = selectedDate.plusWeeks(1)
        // + opens the app's quick-add sheet (date, tags, list, priority, note
        // blocks) — an Activity, so its pickers and dialogs work.
        val addIntent = QuickAddActivity.widgetIntent(context, selectedDate, LocalWidgetId.current)
        val menuToggleIntent = dispatcherIntent(
            context,
            WidgetActionDispatcher.ACTION_TOGGLE_MENU,
            LocalWidgetId.current
        )
        // Tapping the badge always jumps back to today — that's its whole
        // purpose on Samsung's Reminder widget.
        val jumpToToday = selectDateAction(today)

        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left flex region — AppBadge left-aligned. Equal weight with the
            // right flex region keeps the `‹ 4월 ›` group truly centered
            // despite the right side (+/⋮) being wider than the badge.
            Box(
                modifier = GlanceModifier.defaultWeight(),
                contentAlignment = Alignment.CenterStart
            ) {
                AppBadge(today, jumpToToday, pal)
            }

            // Center group — `‹ 4월 ›` with clickable arrows.
            Box(
                modifier = GlanceModifier
                    .size(32.dp)
                    .clickable(selectDateAction(prevWeek)),
                contentAlignment = Alignment.Center
            ) {
                com.bettertick.widget.theme.WidgetIcon(com.bettertick.R.drawable.ic_widget_chevron_left, pal.text2, (16 * fs).dp)
            }
            Text(
                text = "${selectedDate.monthValue}월",
                style = TextStyle(
                    color = ColorProvider(pal.text),
                    fontSize = (15 * fs).sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Box(
                modifier = GlanceModifier
                    .size(32.dp)
                    .clickable(selectDateAction(nextWeek)),
                contentAlignment = Alignment.Center
            ) {
                com.bettertick.widget.theme.WidgetIcon(com.bettertick.R.drawable.ic_widget_chevron_right, pal.text2, (16 * fs).dp)
            }

            // Right flex region — + and ⋮ right-aligned.
            Box(
                modifier = GlanceModifier.defaultWeight(),
                contentAlignment = Alignment.CenterEnd
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = GlanceModifier
                            .size(32.dp)
                            .clickable(actionStartActivityWithIntent(addIntent)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = GlanceModifier.size(25.dp)
                                .background(ColorProvider(pal.calendarSelection)).cornerRadius(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            com.bettertick.widget.theme.WidgetIcon(com.bettertick.R.drawable.ic_widget_add,
                                pal.calendarSelectionInk, (18 * fs).dp)
                        }
                    }
                    Box(
                        modifier = GlanceModifier
                            .size(32.dp)
                            .clickable(actionStartActivityWithIntent(menuToggleIntent)),
                        contentAlignment = Alignment.Center
                    ) {
                        com.bettertick.widget.theme.WidgetIcon(com.bettertick.R.drawable.ic_widget_more, pal.text2, (18 * fs).dp)
                    }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun AppBadge(today: LocalDate, onTap: androidx.glance.action.Action, pal: WidgetPalette) {
        // Calendar-outline badge that always shows TODAY's day-of-month
        // (unrelated to the selected date). Tapping it jumps the week strip
        // back to today — Samsung Reminder widget parity.
        Box(
            modifier = GlanceModifier
                .size(30.dp)
                .clickable(onTap),
            contentAlignment = Alignment.Center
        ) {
            com.bettertick.widget.theme.WidgetIcon(com.bettertick.R.drawable.ic_widget_today, pal.text, 26.dp)
            // The number sits in the calendar's body, below its two rings.
            Box(modifier = GlanceModifier.padding(top = 3.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = today.dayOfMonth.toString(),
                    style = TextStyle(
                        color = ColorProvider(pal.text),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun DayOfWeekRow(pal: WidgetPalette, fs: Float) {
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            for (i in 0..6) {
                Box(
                    modifier = GlanceModifier.defaultWeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = WidgetDateUtils.dayOfWeekKoreanSunFirst(i),
                        style = TextStyle(
                            color = ColorProvider(when (i) {
                                0 -> pal.sunday
                                6 -> pal.saturday
                                else -> pal.text3
                            }),
                            fontSize = (11 * fs).sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun DatesRow(today: LocalDate, selectedDate: LocalDate, weekDates: List<LocalDate>, pal: WidgetPalette, fs: Float) {
        val context = LocalContext.current
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            weekDates.forEach { date ->
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .height(32.dp)
                        .clickable(selectDateAction(date)),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        date == selectedDate -> {
                            Box(
                                modifier = GlanceModifier
                                    .size(28.dp)
                                    .background(ColorProvider(pal.calendarSelection))
                                    .cornerRadius(8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = date.dayOfMonth.toString(),
                                    style = TextStyle(
                                        color = ColorProvider(pal.calendarSelectionInk),
                                        fontSize = (14 * fs).sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                        date == today -> {
                            // A tiny underline distinguishes today from the selected date.
                            Box(GlanceModifier.size(28.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = date.dayOfMonth.toString(),
                                    style = TextStyle(
                                        color = ColorProvider(pal.calendarTodayInk),
                                        fontSize = (14 * fs).sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Box(GlanceModifier.fillMaxSize().padding(bottom = 2.dp),
                                    contentAlignment = Alignment.BottomCenter) {
                                    Box(GlanceModifier.width(7.dp).height(2.dp)
                                        .background(ColorProvider(pal.calendarTodayInk)).cornerRadius(1.dp)) {}
                                }
                            }
                        }
                        else -> {
                            // 공휴일·일요일 red, 토요일 blue; days already past fade back.
                            val red = date.dayOfWeek == java.time.DayOfWeek.SUNDAY ||
                                com.bettertick.data.model.KoreanHolidays.name(date) != null
                            val base = when {
                                red -> pal.sunday
                                date.dayOfWeek == java.time.DayOfWeek.SATURDAY -> pal.saturday
                                else -> pal.text
                            }
                            Text(
                                text = date.dayOfMonth.toString(),
                                style = TextStyle(
                                    color = ColorProvider(when {
                                        !date.isBefore(today) -> base
                                        !ThemeState.styleSkin.isCozy -> base.copy(alpha = .45f)
                                        base == pal.text -> pal.text2
                                        else -> base
                                    }),
                                    fontSize = (14 * fs).sp
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun DotsRow(
        weekDates: List<LocalDate>,
        taskCount: Map<LocalDate, Int>,
        shiftOn: Map<LocalDate, String?>,
        leaveOnDay: Map<LocalDate, String?>,
        selectedDate: LocalDate,
        fs: Float,
        pal: WidgetPalette,
        shifts: Boolean
    ) {
        // Under each date: that day's shift chip (주·야·비·휴), then up to three
        // small dots for its other tasks.
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            weekDates.forEach { date ->
                Column(
                    modifier = GlanceModifier.defaultWeight().height(if (shifts) 26.dp else 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val kind = shiftOn[date]
                    val leave = leaveOnDay[date]
                    if (shifts) Box(modifier = GlanceModifier.height(16.dp), contentAlignment = Alignment.Center) {
                        if (leave != null) {
                            // 병가 etc.: the same soft pill as a shift, in the leave's colour.
                            val tint = widgetLeaveColor(leave)
                            Box(
                                modifier = GlanceModifier
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                                    .background(ColorProvider(tint.copy(alpha = 0.22f)))
                                    .cornerRadius(7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = leave.take(1),
                                    style = TextStyle(color = ColorProvider(pal.label(tint)), fontSize = (9 * fs).sp, fontWeight = FontWeight.Bold),
                                    maxLines = 1
                                )
                            }
                        } else if (kind != null) {
                            val tint = com.bettertick.ui.screens.tasks.components.shiftColor(kind) ?: pal.accent
                            Box(
                                modifier = GlanceModifier
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                                    .background(ColorProvider(tint.copy(alpha = 0.22f)))
                                    .cornerRadius(7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = kind.take(1),
                                    style = TextStyle(color = ColorProvider(pal.label(tint)), fontSize = (9 * fs).sp, fontWeight = FontWeight.Bold),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (shifts) Spacer(GlanceModifier.height(4.dp))
                    val n = taskCount[date] ?: 0
                    if (n > 0) Row(verticalAlignment = Alignment.CenterVertically) {
                        val dot = if (date == selectedDate) pal.accent else pal.accent.copy(alpha = 0.55f)
                        repeat(n) { i ->
                            if (i > 0) Spacer(GlanceModifier.width(3.dp))
                            Box(
                                modifier = GlanceModifier
                                    .size(4.dp)
                                    .background(ColorProvider(dot))
                                    .cornerRadius(2.dp)
                            ) {}
                        }
                    }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun TaskRow(
        task: Task,
        listById: Map<String, TaskList>,
        showDetail: Boolean,
        pal: WidgetPalette,
        fs: Float,
        today: LocalDate,
        memo: Boolean,
        inlineTime: Boolean
    ) {
        val context = LocalContext.current
        val done = task.isCompleted || task.isAbandoned
        // 근무 일정: badge instead of a checkbox, plus the leave used that day.
        val isShift = task.usesWorkPresentation()
        val leave = if (isShift) task.leaveOn(today) else null
        val ring = when {
            done -> pal.text3
            task.priority == 3 -> Color(0xFFE5483F)
            task.priority == 2 -> Color(0xFFF5A623)
            task.priority == 1 -> Color(0xFF4772FA)
            else -> pal.text3
        }
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isShift) {
                // The bar keeps the shift's own colour; the leave shows as the small badge.
                val tint = com.bettertick.ui.screens.tasks.components.shiftColor(task.shiftKindOn(today))
                    ?: pal.accent
                // Slim coloured bar, like the shift card accent in the app.
                Box(
                    modifier = GlanceModifier
                        .width(4.dp)
                        .height(30.dp)
                        .background(ColorProvider(tint))
                        .cornerRadius(2.dp)
                ) {}
            } else if (memo) {
                // 메모 모드: a slim colored bar instead of a checkbox.
                Box(
                    modifier = GlanceModifier
                        .width(3.dp)
                        .height(18.dp)
                        .background(ColorProvider(if (done) pal.text3 else ring))
                        .cornerRadius(2.dp)
                ) {}
            } else {
                // 체크박스 모드: priority-colored box; tapping it completes or
                // reopens the task. The 28dp box is the touch target.
                Box(
                    modifier = GlanceModifier
                        .size(28.dp)
                        .clickable(
                            actionStartActivityWithIntent(
                                toggleTaskIntent(context, task.id, LocalWidgetId.current, today)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = GlanceModifier
                            .size(20.dp)
                            .background(ColorProvider(ring.copy(alpha = 0.9f)))
                            .cornerRadius(6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (done) {
                            com.bettertick.widget.theme.WidgetIcon(
                                if (task.isAbandoned) com.bettertick.R.drawable.ic_widget_close else com.bettertick.R.drawable.ic_widget_check,
                                pal.background,
                                13.dp
                            )
                        } else {
                            Box(
                                modifier = GlanceModifier
                                    .size(16.dp)
                                    .background(ColorProvider(pal.background))
                                    .cornerRadius(4.dp)
                            ) {}
                        }
                    }
                }
            }
            Spacer(GlanceModifier.width(if (isShift) 9.dp else 6.dp))

            // Title + optional time subtitle
            Column(
                modifier = GlanceModifier.defaultWeight()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isShift) com.bettertick.data.model.shiftKindName(task.shiftTitleOn(today)) else task.title,
                        style = TextStyle(
                            color = ColorProvider(if (done) pal.text3 else pal.text),
                            fontSize = (13 * fs).sp,
                            fontWeight = FontWeight.Medium,
                            textDecoration = if (done) androidx.glance.text.TextDecoration.LineThrough else null
                        ),
                        maxLines = if (memo) 2 else 1
                    )
                    if (leave != null) {
                        // Small tinted badge on the title line, the balance quietly beside it.
                        val tint = widgetLeaveColor(leave)
                        Spacer(GlanceModifier.width(6.dp))
                        Box(
                            modifier = GlanceModifier
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                                .background(ColorProvider(tint.copy(alpha = 0.2f)))
                                .cornerRadius(6.dp)
                        ) {
                            Text(
                                text = leave,
                                style = TextStyle(color = ColorProvider(pal.label(tint)), fontSize = (10 * fs).sp, fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }
                        com.bettertick.ui.screens.tasks.LeavePrefs.remainingLabel(leave, today)?.let { left ->
                            Spacer(GlanceModifier.width(6.dp))
                            Text(
                                text = left,
                                style = TextStyle(color = ColorProvider(pal.text3), fontSize = (10 * fs).sp),
                                maxLines = 1
                            )
                        }
                    }
                }
                // 메모 모드 shows the task's notes like a sticky note.
                if (memo && task.notes.isNotBlank()) {
                    Spacer(GlanceModifier.height(2.dp))
                    Text(
                        text = task.notes.trim(),
                        style = TextStyle(color = ColorProvider(pal.text2), fontSize = (11 * fs).sp),
                        maxLines = 3
                    )
                }
                if (showDetail && !inlineTime) {
                    val subtitle = buildTaskSubtitle(task, today)
                    if (subtitle != null) {
                        if (memo) Spacer(GlanceModifier.height(2.dp))
                        val isOverdue = task.isOverdueNow()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = subtitle,
                                style = TextStyle(
                                    color = ColorProvider(
                                        if (isOverdue) WidgetColorValues.red
                                        else pal.text2
                                    ),
                                    fontSize = (11 * fs).sp
                                ),
                                maxLines = 1
                            )
                            if (task.reminders.isNotEmpty()) {
                                Spacer(GlanceModifier.width(6.dp))
                                Image(
                                    provider = ImageProvider(R.drawable.ic_widget_alarm),
                                    contentDescription = null,
                                    modifier = GlanceModifier.size(12.dp),
                                    colorFilter = ColorFilter.tint(ColorProvider(pal.text3))
                                )
                            }
                            // Repeat icon — shown when repeatRule is set.
                            if (!task.repeatRule.isNullOrBlank()) {
                                Spacer(GlanceModifier.width(4.dp))
                                Image(
                                    provider = ImageProvider(R.drawable.ic_widget_repeat),
                                    contentDescription = null,
                                    modifier = GlanceModifier.size(12.dp),
                                    colorFilter = ColorFilter.tint(ColorProvider(pal.text3))
                                )
                            }
                        }
                    }
                }
            }

            // A very short widget has space for just one line. Keep the start time beside the title.
            if (showDetail && inlineTime) {
                buildTaskSubtitle(task, today)?.let { subtitle ->
                    Spacer(GlanceModifier.width(6.dp))
                    Text(
                        text = subtitle.substringBefore(" – "),
                        style = TextStyle(color = ColorProvider(if (task.isOverdueNow()) WidgetColorValues.red else pal.text2),
                            fontSize = (11 * fs).sp),
                        maxLines = 1
                    )
                }
            } else if (showDetail && task.listId.isNotBlank() && listById[task.listId] != null) {
                Spacer(GlanceModifier.width(8.dp))
                val listName = listById[task.listId]?.name ?: "기본함"
                Text(
                    text = listName,
                    style = TextStyle(
                        color = ColorProvider(pal.text3),
                        fontSize = (10 * fs).sp
                    ),
                    maxLines = 1
                )
            }
        }
    }

    /**
     * Intent targeting [WidgetActionDispatcher] for a date cell. Action +
     * payload live inside the data URI path — Glance's PendingIntent
     * pipeline proved unreliable at forwarding extras, but the URI always
     * survives. PendingIntent identity is (component, action, data), so
     * each per-date URI gets its own pending intent.
     */
    /** Date / today / arrow tap → [SelectWidgetDateAction] for this widget. */
    private fun selectDateAction(date: LocalDate): androidx.glance.action.Action =
        androidx.glance.appwidget.action.actionRunCallback<SelectWidgetDateAction>(
            androidx.glance.action.actionParametersOf(SelectWidgetDateAction.DateKey to date.toString())
        )

    private fun selectDateIntent(context: Context, date: LocalDate, widgetId: Int): Intent =
        Intent(context, WidgetActionDispatcher::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION
            data = Uri.parse("bettertick://widget/selectdate/$date?w=$widgetId")
        }

    /** Checkbox tap: completes / reopens the task (체크박스 모드). */
    private fun toggleTaskIntent(context: Context, taskId: String, widgetId: Int, day: LocalDate): Intent =
        Intent(context, WidgetActionDispatcher::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION
            data = Uri.parse("bettertick://widget/toggle/${Uri.encode(taskId)}/$day?w=$widgetId")
        }

    /**
     * Intent targeting [WidgetActionDispatcher] for a named action other
     * than date selection. Data URI is keyed on the action name so each has
     * its own PendingIntent.
     */
    private fun dispatcherIntent(context: Context, action: String, widgetId: Int): Intent =
        Intent(context, WidgetActionDispatcher::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION
            data = Uri.parse("bettertick://widget/action/$action?w=$widgetId")
        }

    /**
     * True when the task's due date is strictly in the past and it is
     * neither completed nor abandoned — matches the app's red-subtitle rule.
     * Recurring tasks are excluded: their stored due date is just the series
     * start, so showing red there misrepresents an actively-recurring task.
     */
    private fun Task.isOverdueNow(): Boolean {
        if (isCompleted || isAbandoned || usesWorkPresentation()) return false
        if (!repeatRule.isNullOrBlank()) return false
        val due = dueDate?.toDate()?.toInstant()?.atZone(ZoneId.systemDefault())?.toLocalDate()
            ?: return false
        return due.isBefore(LocalDate.now())
    }

    /**
     * Build subtitle like "4월 20일", "4월 20일, 오후 4:00", or
     * "4월 20일, 오후 4:00 - 오후 5:00". Emoji suffixes dropped — the
     * alarm/repeat icons are rendered separately by TaskRow.
     */
    private fun buildTaskSubtitle(task: Task, shownDay: LocalDate): String? {
        val dueDate = task.dueDate ?: return null
        val startDate = dueDate.toDate()
        val startDt = startDate.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime()
        // A repeating task shows the day being viewed, not its series start.
        val day = if (task.repeatRule.isNullOrBlank()) startDt.toLocalDate() else shownDay
        // The date is only worth showing when it isn't the day on screen (기한 지남).
        val dateLabel = if (day == shownDay) null else "${day.monthValue}월 ${day.dayOfMonth}일"
        if (startDt.hour == 0 && startDt.minute == 0) return dateLabel ?: "하루 종일"

        // 시간 형식 설정을 따른다 (오후 6:00 / 18:00 / 08:00).
        val fmt = { t: java.time.LocalTime -> com.bettertick.ui.theme.AppPrefs.formatTime(t) }
        val startLabel = fmt(startDt.toLocalTime())
        val dur = task.durationMinutes
        val time = if (dur <= 0) startLabel
            else "$startLabel – ${fmt(startDt.plusMinutes(dur.toLong()).toLocalTime())}"
        return listOfNotNull(dateLabel, time).joinToString(", ")
    }
}
