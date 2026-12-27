package com.bettertick

import android.appwidget.AppWidgetHostView
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.ListView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.core.view.ancestors
import androidx.core.view.descendants
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.glance.appwidget.compose
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bettertick.data.model.DiaryEntry
import com.bettertick.data.model.Task
import com.bettertick.data.model.Tag
import com.bettertick.ui.components.TickFab
import com.bettertick.ui.navigation.BottomNavItem
import com.bettertick.ui.navigation.BottomNavTab
import com.bettertick.ui.screens.calendar.LocalChipShowTime
import com.bettertick.ui.screens.calendar.CalendarPrefs
import com.bettertick.ui.screens.calendar.skinFilledChip
import com.bettertick.ui.screens.calendar.detectCalendarPinch
import com.bettertick.ui.screens.calendar.components.ScrollableMonthCalendar
import com.bettertick.ui.screens.calendar.components.SelectedDatePanel
import com.bettertick.ui.screens.calendar.CalendarHeaderActions
import com.bettertick.ui.screens.calendar.components.CalendarWeekdays
import com.bettertick.ui.screens.calendar.components.weekStripHeight
import com.bettertick.ui.screens.tasks.TaskListSummary
import com.bettertick.ui.theme.PlannerTitle
import com.bettertick.ui.screens.tasks.SectionHeader
import com.bettertick.ui.screens.tasks.components.SwipeableTaskItem
import com.bettertick.ui.screens.calendar.components.TaskDateLookup
import com.bettertick.ui.screens.calendar.components.WeekRow
import com.bettertick.ui.screens.diary.DiaryPage
import com.bettertick.ui.theme.BetterTickTheme
import com.bettertick.ui.theme.DarkBackground
import com.bettertick.ui.theme.DarkSurface
import com.bettertick.ui.theme.StyleSkin
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.skinHeader
import com.bettertick.widget.WidgetServiceLocator
import com.bettertick.widget.calendar.ReminderWidget
import com.bettertick.widget.theme.WidgetPalette
import com.google.firebase.Timestamp
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId
import java.time.YearMonth
import java.util.Date

/** Real window coordinates and Android host views, with synthetic content and no user account. */
@RunWith(AndroidJUnit4::class)
class HomeLayoutTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val automation get() = instrumentation.uiAutomation

    private fun shell(command: String) {
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command)).use { it.readBytes() }
    }

    private fun scrollFrames(scenario: ActivityScenario<ComponentActivity>, name: String, gesture: () -> Unit) {
        val durations = java.util.concurrent.ConcurrentLinkedQueue<Long>()
        val drops = java.util.concurrent.atomic.AtomicInteger()
        val worker = android.os.HandlerThread("scroll-frame-metrics").apply { start() }
        val listener = android.view.Window.OnFrameMetricsAvailableListener { _, metrics, dropped ->
            if (metrics.getMetric(android.view.FrameMetrics.FIRST_DRAW_FRAME) == 0L) {
                val ns = metrics.getMetric(android.view.FrameMetrics.TOTAL_DURATION)
                if (ns > 0) durations.add(ns)
            }
            drops.addAndGet(dropped)
        }
        scenario.onActivity { it.window.addOnFrameMetricsAvailableListener(listener, android.os.Handler(worker.looper)) }
        try {
            gesture()
            SystemClock.sleep(250)
        } finally {
            scenario.onActivity { it.window.removeOnFrameMetricsAvailableListener(listener) }
            worker.quitSafely()
            worker.join(1_000)
        }
        val sorted = durations.sorted()
        val p95 = sorted.getOrNull(kotlin.math.ceil(sorted.size * .95).toInt() - 1) ?: 0L
        android.util.Log.i("BTScroll", "$name frames=${sorted.size} p95_ms=${p95 / 1_000_000.0} " +
            "frames_ge_50ms=${sorted.count { it >= 50_000_000L }} dropped_reports=${drops.get()}")
    }

    private fun capture(name: String) {
        shell("screencap -p /data/local/tmp/editor-ui/$name.png")
    }

    private fun awaitCondition(label: String, predicate: () -> Boolean) {
        val until = SystemClock.elapsedRealtime() + 12_000
        while (!predicate()) {
            if (SystemClock.elapsedRealtime() >= until) {
                capture("host_failure")
                error(label)
            }
            SystemClock.sleep(100)
        }
    }

    private fun find(node: AccessibilityNodeInfo?, match: (AccessibilityNodeInfo) -> Boolean): Rect? {
        if (node == null) return null
        if (match(node)) return Rect().also(node::getBoundsInScreen)
        for (i in 0 until node.childCount) find(node.getChild(i), match)?.let { return it }
        return null
    }

    private fun bounds(label: String, match: (AccessibilityNodeInfo) -> Boolean): Rect {
        var result: Rect? = null
        awaitCondition(label) {
            result = find(automation.rootInActiveWindow, match)
            // A sheet dismissal can leave a snapshot of the preceding Compose window cached.
            if (result == null && android.os.Build.VERSION.SDK_INT >= 34) automation.clearCache()
            result?.isEmpty == false
        }
        return requireNotNull(result)
    }

    private fun tap(rect: Rect) = shell("input tap ${rect.centerX()} ${rect.centerY()}")

    @Test fun taskListKeepsLongTitlesAndCheckboxesUsableAcrossSkins() {
        val oldSkin = ThemeState.styleSkin
        val oldDark = ThemeState.darkTheme
        val oldFollow = ThemeState.followSystemDark
        val name = ThemeState.themeName
        val accent = ThemeState.colorThemeAccent
        val today = LocalDate.now()
        fun at(hour: Int) = Timestamp(Date.from(today.atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant()))
        val tasks = listOf(
            Task(id = "report", title = "다음 주 회의 자료 정리하기", dueDate = at(9), priority = 3,
                notes = "수정한 일정표를 팀에 공유하기", isPinned = true),
            Task(id = "shift", title = "야간", dueDate = at(18), durationMinutes = 480,
                leaves = mapOf(today.toString() to "전반차")),
            Task(id = "walk", title = "공원 산책", dueDate = at(16), durationMinutes = 30),
            Task(id = "book", title = "도서관에 책 반납하기", priority = 2)
        )
        val tabs = listOf(BottomNavItem.Tasks to "할 일", BottomNavItem.Calendar to "달력",
            BottomNavItem.Diary to "일기", BottomNavItem.More to "설정")
        val checked = androidx.compose.runtime.mutableStateOf(false)
        try {
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    ThemeState.updateFollowSystemDark(false)
                    ThemeState.applyTheme(name, accent, false)
                    ThemeState.applyStyleSkin(StyleSkin.PEACH)
                    activity.setContent {
                        BetterTickTheme {
                            Column(Modifier.fillMaxSize().background(DarkBackground).systemBarsPadding()) {
                                Box(Modifier.fillMaxWidth().skinHeader().padding(16.dp)) { PlannerTitle("오늘") }
                                Box(Modifier.weight(1f).fillMaxWidth()) {
                                    androidx.compose.foundation.lazy.LazyColumn {
                                        item { TaskListSummary(if (checked.value) 3 else 4, if (checked.value) 3 else 2) }
                                        item { SectionHeader("오늘", 4, expanded = true) {} }
                                        items(tasks.size) { i ->
                                            val task = tasks[i]
                                            SwipeableTaskItem(
                                                task = task.copy(isCompleted = i == 0 && checked.value),
                                                onToggleComplete = { checked.value = !checked.value },
                                                onClick = {}, onMove = {}, onDelete = {}, onReschedule = {},
                                                listName = if (i < 2) "업무" else "개인",
                                                resolvedTags = if (i == 0) listOf(Tag(name = "기획", color = "#FFAC38"),
                                                    Tag(name = "회의", color = "#70AAF3")) else emptyList()
                                            )
                                        }
                                        item { SectionHeader("완료됨", 2, expanded = false) {} }
                                    }
                                    TickFab(onClick = {}, size = 48.dp,
                                        modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp))
                                }
                                Row(Modifier.fillMaxWidth().background(DarkSurface)) {
                                    tabs.forEach { (tab, label) ->
                                        BottomNavTab(Modifier.weight(1f), tab.icon, label,
                                            tab == BottomNavItem.Tasks, MaterialTheme.colorScheme.primary) {}
                                    }
                                }
                            }
                        }
                    }
                }
                fun firstCheck() = bounds("first task checkbox") { it.stateDescription?.toString() == "미완료" }
                val check = firstCheck()
                val title = bounds("task title") { it.text?.contains(tasks.first().title) == true }
                assertTrue("checkbox must be independently tappable", check.centerX() < title.centerX())
                capture("tasks_peach")
                tap(check)
                bounds("summary counts completion") { it.text?.toString() == "남은 할 일 3개" }
                bounds("completed checkbox") { it.stateDescription?.toString() == "완료됨" }
                scenario.onActivity {
                    ThemeState.applyStyleSkin(StyleSkin.LAVENDER)
                    ThemeState.applyTheme(name, accent, true)
                }
                awaitCondition("dark skin applied") {
                    val frame = automation.takeScreenshot() ?: return@awaitCondition false
                    try {
                        frame.getPixel(3, frame.height / 2) == StyleSkin.LAVENDER.palette(true).background.toArgb()
                    } finally {
                        frame.recycle()
                    }
                }
                capture("tasks_lavender_dark")
                tap(bounds("completed checkbox after restyling") { it.stateDescription?.toString() == "완료됨" })
                bounds("summary follows reopen") { it.text?.toString() == "남은 할 일 4개" }
            }
        } finally {
            instrumentation.runOnMainSync {
                ThemeState.applyStyleSkin(oldSkin)
                ThemeState.applyTheme(name, accent, oldDark)
                ThemeState.updateFollowSystemDark(oldFollow)
            }
        }
    }

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Test fun calendarKeepsSkinAcrossSelectedWeekAndDarkMonth() {
        val oldSkin = ThemeState.styleSkin
        val oldDark = ThemeState.darkTheme
        val oldFollow = ThemeState.followSystemDark
        val name = ThemeState.themeName
        val accent = ThemeState.colorThemeAccent
        val weeks = List(42) { LocalDate.of(2026, 11, 29).plusDays(it.toLong()) }.chunked(7)
        val week = weeks[3]
        val day = week[1]
        val selected = androidx.compose.runtime.mutableStateOf<LocalDate?>(null)
        val showDarkSelectedWeek = androidx.compose.runtime.mutableStateOf(false)
        val showMonth = androidx.compose.runtime.mutableStateOf(false)
        val fullDay = androidx.compose.runtime.mutableStateOf(false)
        val lastAction = androidx.compose.runtime.mutableStateOf("")
        val grid = java.util.concurrent.atomic.AtomicReference(androidx.compose.ui.geometry.Rect.Zero)
        val shifts = listOf("비", "주간", "야간", "주간", "야간", "휴", "일근")
        val plans = listOf("산책", "독서", "요가", "장보기", "수영", "도서관", "청소")
        val lookup = TaskDateLookup(weeks.flatten().associateWith { date ->
            val index = date.dayOfWeek.value % 7
            val start = date.atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant()
            val task = Task(id = "day-$date", title = shifts[index], dueDate = Timestamp(Date.from(start)),
                durationMinutes = 480, leaves = mapOf(week[3].toString() to "연차", day.toString() to "병가"))
            listOf(task.copy(notes = "가방에 책과 수첩 챙기기"),
                Task(id = "plan-$date", title = plans[index], parentId = task.id,
                    dueDate = Timestamp(Date.from(start.plusSeconds(7200))), durationMinutes = 30))
        })
        val tabs = listOf(BottomNavItem.Tasks to "할 일", BottomNavItem.Calendar to "달력",
            BottomNavItem.Diary to "일기", BottomNavItem.More to "설정")
        try {
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    ThemeState.updateFollowSystemDark(false)
                    ThemeState.applyTheme(name, accent, false)
                    ThemeState.applyStyleSkin(StyleSkin.PEACH)
                    activity.setContent {
                        BetterTickTheme {
                            Column(Modifier.fillMaxSize().background(DarkBackground).systemBarsPadding()) {
                                androidx.compose.material3.TopAppBar(
                                    modifier = Modifier.skinHeader(),
                                    windowInsets = WindowInsets(0, 0, 0, 0),
                                    colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                                        containerColor = androidx.compose.ui.graphics.Color.Transparent),
                                    title = { PlannerTitle("12월", year = 2026) },
                                    actions = {
                                        CalendarHeaderActions(day, onToday = { lastAction.value = "오늘로 이동" },
                                            onViews = { lastAction.value = "보기 방식" },
                                            onMore = { lastAction.value = "더보기" })
                                    }
                                )
                                CalendarWeekdays()
                                if (showMonth.value || (ThemeState.isDark && !showDarkSelectedWeek.value)) {
                                    Box(Modifier.weight(1f).fillMaxWidth().onGloballyPositioned {
                                        grid.set(it.boundsInWindow())
                                    }) {
                                        Column(Modifier.padding(horizontal = 8.dp)) {
                                            weeks.forEachIndexed { i, days ->
                                                WeekRow(days, i, weeks, day, selected.value, lookup,
                                                    { selected.value = it }, showMonthChips = true)
                                            }
                                        }
                                        TickFab(onClick = {}, size = 48.dp,
                                            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp))
                                    }
                                } else {
                                    val activeDay = selected.value ?: day
                                    if (!fullDay.value) Box(Modifier.padding(horizontal = 8.dp)) {
                                        CompositionLocalProvider(LocalChipShowTime provides false) {
                                            WeekRow(week, 0, listOf(week), day, activeDay, lookup,
                                                { selected.value = it }, height = weekStripHeight())
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    SelectedDatePanel(lookup.tasksOn(activeDay), activeDay, {}, {}, Modifier.weight(1f),
                                        onShowDay = { fullDay.value = true },
                                        onShowWeek = if (fullDay.value) ({ fullDay.value = false }) else null,
                                        onShowMonth = { showMonth.value = true }, today = day)
                                }
                                Row(Modifier.fillMaxWidth().background(DarkSurface)) {
                                    tabs.forEach { (tab, label) ->
                                        BottomNavTab(Modifier.weight(1f), tab.icon, label,
                                            tab == BottomNavItem.Calendar, MaterialTheme.colorScheme.primary) {}
                                    }
                                }
                            }
                        }
                    }
                }
                bounds("Selected date panel") { it.text?.toString()?.contains("수첩") == true }
                fun checkFrame(dark: Boolean, label: String, skin: StyleSkin = StyleSkin.PEACH) {
                    val palette = skin.palette(dark)
                    val expected = palette.background.toArgb()
                    val focus = palette.focusAccent?.let {
                        val base = requireNotNull(skin.accent(dark))
                        skinFilledChip(base, false, palette, focused = true).background.toArgb()
                    }
                    val column = week.indexOf(selected.value ?: day)
                    awaitCondition("Wrong background beside the calendar in $label") {
                        val frame = automation.takeScreenshot() ?: return@awaitCondition false
                        try {
                            if (frame.getPixel(3, frame.height / 2) != expected) return@awaitCondition false
                            if (focus == null) return@awaitCondition true
                            // Large fonts push the focused week lower. Scan the grid's actual
                            // viewport without the header and bottom navigation.
                            val viewport = grid.get()
                            val rows = viewport.top.toInt() until minOf(viewport.bottom.toInt(), frame.height)
                            val columns = (0..6).filter { i ->
                                val center = (2 * i + 1) * frame.width / 14
                                (rows step 3).any { y ->
                                    (center - 12..center + 12 step 4).any { x -> frame.getPixel(x, y) == focus }
                                }
                            }
                            columns == listOf(column)
                        } finally {
                            frame.recycle()
                        }
                    }
                    capture(label)
                }
                for (action in listOf("오늘로 이동", "보기 방식", "더보기")) {
                    val button = bounds(action) { it.contentDescription?.toString() == action }
                    tap(button)
                    awaitCondition("Calendar header did not open $action") { lastAction.value == action }
                }
                checkFrame(false, "calendar_peach")
                scenario.onActivity { showMonth.value = true }
                bounds("full month in day mode") { it.text?.toString() == "30" }
                checkFrame(false, "calendar_peach_month")
                assertNull(find(automation.rootInActiveWindow) { it.contentDescription?.toString() == "스케줄 보기" })
                scenario.onActivity { showMonth.value = false }
                bounds("back in selected week") { it.contentDescription?.toString() == "하루 일정 펼치기" }
                tap(bounds("December 24 in the selected week") { it.text?.toString() == "24" })
                bounds("Selected panel follows calendar tap") { it.text?.toString() == "12월 24일 목요일" }
                bounds("Selected day's subtask is visible") { it.text?.toString() == "수영" }
                scenario.onActivity {
                    showDarkSelectedWeek.value = true
                    ThemeState.applyTheme(name, accent, true)
                }
                checkFrame(true, "calendar_peach_dark_selected_week")
                tap(bounds("expand day") { it.contentDescription?.toString() == "하루 일정 펼치기" })
                awaitCondition("full day without a week button") {
                    fullDay.value && find(automation.rootInActiveWindow) { it.text?.toString() == "주 보기" } == null
                }
                scenario.onActivity { fullDay.value = false }
                scenario.onActivity {
                    showMonth.value = false
                    showDarkSelectedWeek.value = false
                    selected.value = null
                }
                checkFrame(true, "calendar_peach_dark")
                scenario.onActivity { ThemeState.applyStyleSkin(StyleSkin.LAVENDER) }
                checkFrame(true, "calendar_lavender_dark", StyleSkin.LAVENDER)
                scenario.onActivity { selected.value = week[4] }
                checkFrame(true, "calendar_lavender_selected", StyleSkin.LAVENDER)
            }
        } finally {
            instrumentation.runOnMainSync {
                ThemeState.applyStyleSkin(oldSkin)
                ThemeState.applyTheme(name, accent, oldDark)
                ThemeState.updateFollowSystemDark(oldFollow)
            }
        }
    }

    @Test fun monthHeaderFollowsCalendarScrollingInBothDirections() {
        val january = YearMonth.of(2026, 1)
        val months = (0L..5L).map { january.plusMonths(it) }
        val first = january.atDay(1)
        val lookup = TaskDateLookup((0L..150L).associate { offset ->
            val date = first.plusDays(offset)
            date to List(3) { n -> Task(id = "scroll-$offset-$n", title = "스크롤 일정 $n") }
        })
        val visible = androidx.compose.runtime.mutableStateOf(january)
        val pinchCalls = java.util.concurrent.atomic.AtomicInteger()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    BetterTickTheme {
                        Column(Modifier.fillMaxSize().background(DarkBackground).systemBarsPadding()) {
                            Text(visible.value.toString(), Modifier.padding(16.dp))
                            ScrollableMonthCalendar(months, null, lookup, january, {}, { visible.value = it },
                                Modifier.weight(1f).fillMaxWidth().pointerInput(Unit) {
                                    detectCalendarPinch { pinchCalls.incrementAndGet() }
                                })
                        }
                    }
                }
            }
            bounds("initial January heading") { it.text?.toString() == "2026-01" }
            val frame = requireNotNull(automation.takeScreenshot())
            val w = frame.width
            val h = frame.height
            frame.recycle()
            fun swipe(from: Int, to: Int) = shell("input swipe ${w / 2} $from ${w / 2} $to 230")
            scrollFrames(scenario, "month_vertical") {
                repeat(2) { swipe(h * 8 / 10, h * 3 / 10) }
            }
            awaitCondition("month header moves forward with the calendar") {
                find(automation.rootInActiveWindow) { it.text?.toString() in setOf("2026-02", "2026-03", "2026-04", "2026-05", "2026-06") } != null
            }
            // Fling distance varies with emulator load. Two forward flicks can
            // cover more than four reverse drags. Stop at the actual return to January.
            for (attempt in 1..8) {
                if (visible.value == january) break
                swipe(h * 3 / 10, h * 8 / 10)
            }
            bounds("January heading returns after reversing scroll") { it.text?.toString() == "2026-01" }
            assertEquals(january, visible.value)
            assertEquals("A one-finger fling is not a pinch", 0, pinchCalls.get())
        }
    }

    @Test fun longTaskListScrollDoesNotOpenRowActions() {
        val picked = java.util.concurrent.atomic.AtomicInteger(-1)
        val date = LocalDate.now().atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant()
        val tasks = List(120) { n -> Task(id = "task-scroll-$n", title = "목록 성능 ${n.toString().padStart(3, '0')}",
            notes = "태그와 시간, **메모**가 함께 있는 예시입니다.", dueDate = Timestamp(Date.from(date)),
            durationMinutes = 60) }
        val tags = listOf(Tag(name = "연습", color = "#FFAC38"), Tag(name = "회고", color = "#70AAF3"))
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    BetterTickTheme {
                        androidx.compose.foundation.lazy.LazyColumn(
                            Modifier.fillMaxSize().background(DarkBackground).systemBarsPadding()
                        ) {
                            items(tasks.size, key = { tasks[it].id }, contentType = { "task" }) { index ->
                                SwipeableTaskItem(tasks[index], onToggleComplete = {}, onClick = { picked.set(index) },
                                    onMove = {}, onDelete = {}, onReschedule = {}, resolvedTags = tags)
                            }
                        }
                    }
                }
            }
            bounds("task list starts at first row") { it.text?.toString() == "목록 성능 000" }
            val frame = requireNotNull(automation.takeScreenshot())
            val w = frame.width
            val h = frame.height
            frame.recycle()
            scrollFrames(scenario, "tasks_vertical") {
                repeat(2) { shell("input swipe ${w / 2} ${h * 8 / 10} ${w / 2} ${h * 3 / 10} 230") }
            }
            awaitCondition("task list moved beyond first row") {
                find(automation.rootInActiveWindow) { it.text?.toString() == "목록 성능 000" } == null
            }
            assertEquals(-1, picked.get())
            assertNull(find(automation.rootInActiveWindow) { it.contentDescription?.toString() == "메뉴 닫기" })
            val next = bounds("a later row can be tapped") {
                (it.text?.toString()?.removePrefix("목록 성능 ")?.toIntOrNull() ?: -1) > 0 &&
                    it.isVisibleToUser && it.boundsInScreenCenterWithin(h / 5, h * 4 / 5)
            }
            tap(next)
            awaitCondition("tap still opens a later task") { picked.get() > 0 }
        }
    }

    private fun AccessibilityNodeInfo.boundsInScreenCenterWithin(top: Int, bottom: Int): Boolean =
        Rect().also { getBoundsInScreen(it) }.centerY() in top..bottom

    @Test fun indexedColorsKeepFirstValidTagAndFallBackForMissingLists() {
        val list = com.bettertick.data.model.TaskList(id = "work", color = "#116688")
        val bad = Tag(id = "bad", color = "invalid")
        val blue = Tag(id = "blue", color = "#2244AA")
        val green = Tag(id = "green", color = "#22AA44")
        val index = com.bettertick.ui.screens.calendar.CalendarColorIndex(
            listOf(list, list.copy(color = "#FFFFFF")), listOf(bad, blue, green, bad.copy(color = "#FF0000"))
        )
        assertEquals(android.graphics.Color.parseColor(list.color), index.forList("work")?.toArgb())
        assertNull(index.forList(""))
        assertNull(index.forList("missing"))
        assertEquals(android.graphics.Color.parseColor(green.color),
            index.forTags(listOf("missing", "bad", "green", "blue"))?.toArgb())
        assertEquals(android.graphics.Color.parseColor(blue.color), index.forTags(listOf("blue", "green"))?.toArgb())
        assertNull(index.forTags(listOf("bad")))
    }

    @Test fun openDiaryFromBottomTabAndKeepEditorInWindow() {
        val oldSkin = ThemeState.styleSkin
        val day = LocalDate.now()
        val entry = DiaryEntry(id = "fixture", dateStr = day.toString(), content = "햇살이 비치는 오후", mood = 3)
        val entries = (0L..3L).map { offset ->
            entry.copy(dateStr = day.minusDays(offset).toString(), mood = listOf(3, 4, 2, 1)[offset.toInt()])
        }.associateBy { it.dateStr }
        val tabs = listOf(BottomNavItem.Tasks, BottomNavItem.Calendar, BottomNavItem.Diary, BottomNavItem.More)
        val density = instrumentation.targetContext.resources.displayMetrics.density
        try {
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    ThemeState.applyStyleSkin(StyleSkin.LAVENDER)
                    activity.enableEdgeToEdge()
                    activity.setContent {
                        BetterTickTheme {
                            val nav = rememberNavController()
                            val route = nav.currentBackStackEntryAsState().value?.destination?.route
                            Scaffold(bottomBar = {
                                Row(Modifier.fillMaxWidth().navigationBarsPadding()) {
                                    tabs.forEach { tab ->
                                        val name = when (tab) {
                                            BottomNavItem.Tasks -> "할 일"
                                            BottomNavItem.Calendar -> "달력"
                                            BottomNavItem.More -> "설정"
                                            else -> tab.label
                                        }
                                        BottomNavTab(Modifier.weight(1f), tab.icon, name,
                                            route == tab.route, MaterialTheme.colorScheme.primary) {
                                            nav.navigate(tab.route)
                                        }
                                    }
                                }
                            }) { padding ->
                                NavHost(nav, BottomNavItem.Tasks.route,
                                    Modifier.padding(padding).consumeWindowInsets(padding)) {
                                    composable(BottomNavItem.Tasks.route) { Box(Modifier.fillMaxSize()) }
                                    composable(BottomNavItem.Diary.route) {
                                        DiaryPage(day, entry, entries, null, 0, null,
                                            { _, _, _ -> }, { _, _, _ -> }, {}, {}, {}, {})
                                    }
                                }
                            }
                        }
                    }
                }
                tap(bounds("Diary tab") { it.contentDescription?.toString() == "일기" || it.text?.toString() == "일기" })
                fun editor() = bounds("Diary editor") { it.isEditable }
                editor()
                SystemClock.sleep(600)
                capture("journal_host")
                tap(editor())
                fun keyboardTop(): Int {
                    var top = 0
                    scenario.onActivity { activity ->
                        val root = activity.window.decorView
                        val ime = androidx.core.view.ViewCompat.getRootWindowInsets(root)
                            ?.getInsets(androidx.core.view.WindowInsetsCompat.Type.ime())?.bottom ?: 0
                        if (ime > 0) top = root.height - ime
                    }
                    return top
                }
                awaitCondition("Keyboard did not open") { keyboardTop() > 0 }
                shell("input keyevent KEYCODE_MOVE_END")
                shell("input text '!'")
                fun checkEditor(name: String): Rect {
                    SystemClock.sleep(500)
                    capture(name)
                    val area = editor()
                    val save = bounds("Save button") { it.text?.toString() == "저장" }
                    val gap = keyboardTop() - area.bottom
                    assertTrue("Save $save above editor $area", save.top >= 0 && save.bottom <= area.top)
                    assertTrue("Keyboard gap $gap, editor $area", gap in 0..(42f * density).toInt())
                    return area
                }
                val initial = checkEditor("journal_host_keyboard")
                // Reproduce a host panning the Android content after Compose already applied the IME.
                scenario.onActivity { it.findViewById<View>(android.R.id.content).translationY = -116f * density }
                val moved = checkEditor("journal_host_panned")
                assertEquals(initial.top.toFloat(), moved.top.toFloat(), 2 * density)
                scenario.onActivity { it.findViewById<View>(android.R.id.content).translationY = 0f }
                shell("input keyevent BACK")
                awaitCondition("Keyboard did not close") { keyboardTop() == 0 }
                bounds("Date strip restored") { it.text?.toString() == "좋음" }
            }
        } finally {
            instrumentation.runOnMainSync { ThemeState.applyStyleSkin(oldSkin) }
        }
    }

    @Test fun widgetDateFollowsTodayAfterMidnight() {
        val day = LocalDate.of(2026, 12, 31)
        val prefs = mutablePreferencesOf()
        val previous = day.minusWeeks(1)
        prefs[ReminderWidget.SELECTED_DATE_KEY] = previous.toString()
        assertEquals(day, ReminderWidget.displayedDate(prefs, day))
        ReminderWidget.selectDate(prefs, previous.toString(), day)
        assertEquals(previous, ReminderWidget.displayedDate(prefs, day))
        val tomorrow = day.plusDays(1)
        assertEquals(tomorrow, ReminderWidget.displayedDate(prefs, tomorrow))
    }

    @Test fun reminderWithSubtasksFitsWidgetHost() {
        val day = LocalDate.now()
        val oldRotation = CalendarPrefs.showReminderRotation
        val oldSkin = ThemeState.styleSkin
        val oldDark = ThemeState.darkTheme
        val oldFollow = ThemeState.followSystemDark
        val name = ThemeState.themeName
        val accent = ThemeState.colorThemeAccent
        val oldTasks = WidgetServiceLocator.tasksCache.value
        val tasks = listOf("비", "산책하기", "책 읽기", "저녁 준비", "화분 물 주기", "하루 정리", "편지 쓰기").mapIndexed { i, title ->
            val time = day.atTime(9 + i, 0).atZone(ZoneId.systemDefault())
            Task(id = "w$i", title = title, parentId = if (i in 1..4) "w0" else "",
                dueDate = Timestamp(Date.from(time.toInstant())), durationMinutes = 60, repeatRule = "daily")
        }
        try {
            WidgetServiceLocator.publishTasks(tasks)
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                val context = instrumentation.targetContext
                val density = context.resources.displayMetrics.density
                scenario.onActivity {
                    ThemeState.updateFollowSystemDark(false)
                    ThemeState.applyTheme(name, accent, false)
                    ThemeState.applyStyleSkin(StyleSkin.LAVENDER)
                }
                // Keep all three shift-on layouts. With the parent hidden, all six
                // ordinary rows (including four children) must remain reachable.
                for ((width, height, showRotation) in listOf(
                    Triple(336, 286, true), Triple(260, 190, true), Triple(250, 110, true),
                    Triple(336, 286, false)
                )) {
                    scenario.onActivity { CalendarPrefs.updateShowReminderRotation(showRotation) }
                    val expectedCount = if (showRotation) tasks.size else tasks.size - 1
                    val remote = runBlocking {
                        withTimeout(15_000) {
                            ReminderWidget().compose(context, size = DpSize(width.dp, height.dp), state = emptyPreferences())
                        }
                    }
                    lateinit var host: AppWidgetHostView
                    scenario.onActivity { activity ->
                        host = AppWidgetHostView(activity)
                        val parent = android.widget.FrameLayout(activity)
                        parent.setBackgroundColor(0xff708488.toInt())
                        val w = minOf((width * density).toInt(), activity.resources.displayMetrics.widthPixels)
                        parent.addView(host, android.widget.FrameLayout.LayoutParams(w, (height * density).toInt(), android.view.Gravity.CENTER))
                        activity.setContentView(parent)
                        host.addView(remote.apply(activity, host))
                    }
                    awaitCondition("Widget rows missing") {
                        var loaded = false
                        scenario.onActivity { loaded = host.descendants.filterIsInstance<ListView>().any { it.childCount > 0 } }
                        loaded
                    }
                    if (height == 286) {
                        val origin = IntArray(2)
                        val listOrigin = IntArray(2)
                        scenario.onActivity {
                            host.getLocationOnScreen(origin)
                            val list = host.descendants.filterIsInstance<ListView>().first()
                            list.getLocationOnScreen(listOrigin)
                            val palette = WidgetPalette.current()
                            val date = host.descendants.filterIsInstance<TextView>()
                                .single { it.text.toString() == day.dayOfMonth.toString() }
                            val fill = palette.dateFill.toArgb()
                            val badge = date.ancestors.filterIsInstance<View>().firstOrNull {
                                (it.background as? ColorDrawable)?.color == fill
                            }
                            assertEquals(palette.dateInk.toArgb(), date.currentTextColor)
                            assertTrue("Selected date needs a visible solid fill", badge != null &&
                                badge.getGlobalVisibleRect(Rect()) && ColorUtils.calculateContrast(date.currentTextColor, fill) >= 4.5)
                            // Glance supports rounded corners from Android 12 onward.
                            if (android.os.Build.VERSION.SDK_INT >= 31 && badge != null) {
                                assertTrue("Expected a round date badge", badge.clipToOutline && badge.width == badge.height)
                            }
                            val rows = list.descendants.filterIsInstance<TextView>()
                            val title = rows.first { it.text.toString() == if (showRotation) "비번" else tasks[1].title }
                            val time = rows.first { ':' in it.text }
                            assertTrue("The task title should stand out from its time", title.textSize > time.textSize)
                            val minimum = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 16f, context.resources.displayMetrics)
                            assertTrue("Expected a 16sp title", title.textSize >= minimum - 1)
                        }
                        // Stay inside the 12dp list padding. At 19dp we can hit the rounded
                        // checkbox stroke when a shift chip changes the available row height.
                        val expected = WidgetPalette.current().background.toArgb()
                        awaitCondition("The week and task list must share the widget background") {
                            val frame = automation.takeScreenshot() ?: return@awaitCondition false
                            try {
                                frame.getPixel(origin[0] + host.width / 2, origin[1] + (47 * density).toInt()) == expected &&
                                    frame.getPixel(listOrigin[0] + (8 * density).toInt(), listOrigin[1] + (12 * density).toInt()) == expected
                            } finally {
                                frame.recycle()
                            }
                        }
                    }
                    capture(if (showRotation) "widgets_tasks_$height" else "widgets_children_only")
                    scenario.onActivity {
                        val list = host.descendants.filterIsInstance<ListView>().first()
                        assertEquals(expectedCount, list.count)
                        val labels = host.descendants.filterIsInstance<android.widget.TextView>()
                            .filter { it.text.toString() == "비" }.toList()
                        assertEquals("Shift visibility at ${height}dp", showRotation,
                            labels.any { it.getGlobalVisibleRect(Rect()) })
                        if (!showRotation) {
                            assertTrue("First child must stay visible", list.descendants
                                .filterIsInstance<android.widget.TextView>().any {
                                    it.text.toString() == tasks[1].title && it.getGlobalVisibleRect(Rect())
                                })
                        }
                        if (height >= 190 && context.resources.configuration.fontScale <= 1.5f) {
                            assertTrue("Room for two tasks at ${height}dp", list.childCount >= 2)
                        }
                        val last = list.getChildAt(list.childCount - 1)
                        // Fractional dp density can round each child by one physical pixel.
                        assertTrue("Partial task at ${list.height}, bottom ${last.bottom}",
                            last.bottom <= list.height + list.childCount + 1)
                        for (text in list.descendants.filterIsInstance<android.widget.TextView>()) {
                            if (text.text.isEmpty()) continue
                            val visible = Rect()
                            val minInk = text.paint.fontMetrics.let { it.descent - it.ascent }
                            assertTrue("Clipped label ${text.text} at ${height}dp",
                                text.getGlobalVisibleRect(visible) && visible.height() + 2 >= minInk)
                        }
                        list.setSelection(expectedCount - 1)
                    }
                    awaitCondition("Last task unreachable") {
                        var end = false
                        scenario.onActivity {
                            end = host.descendants.filterIsInstance<ListView>().first().lastVisiblePosition == expectedCount - 1
                        }
                        end
                    }
                }
            }
        } finally {
            WidgetServiceLocator.publishTasks(oldTasks)
            instrumentation.runOnMainSync {
                CalendarPrefs.updateShowReminderRotation(oldRotation)
                ThemeState.applyStyleSkin(oldSkin)
                ThemeState.applyTheme(name, accent, oldDark)
                ThemeState.updateFollowSystemDark(oldFollow)
            }
        }
    }
}
