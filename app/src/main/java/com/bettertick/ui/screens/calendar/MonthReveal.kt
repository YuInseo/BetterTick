package com.bettertick.ui.screens.calendar

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.bettertick.ui.screens.calendar.components.CalendarWeekdays
import com.bettertick.ui.screens.calendar.components.ScrollableMonthCalendar
import com.bettertick.ui.screens.calendar.components.TaskDateLookup
import com.bettertick.ui.screens.calendar.components.rememberMonthCalendarGrid
import com.bettertick.ui.screens.calendar.components.weekStripHeight
import com.bettertick.ui.screens.calendar.components.weekTopPx
import com.bettertick.ui.theme.DarkBackground
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.round

/** Keep both surfaces at their final size. Only their layers move while the finger is down. */
internal class MonthReveal(
    private val threshold: Float,
    private val scope: CoroutineScope,
    private val availableHeight: () -> Int,
    val day: DayExpansion,
    private val onExpanded: () -> Unit
) {
    private var offset by mutableFloatStateOf(0f)
    val travel get() = availableHeight().coerceAtLeast(1).toFloat()
    private var settling: Job? = null
    val visible by derivedStateOf { offset > 0f }
    private val progress get() = (offset / travel).coerceIn(0f, 1f)

    // A new touch catches a settling panel exactly where it is on screen.
    fun hold(): Float {
        settling?.cancel()
        settling = null
        return offset
    }

    fun pull(distance: Float) {
        offset = distance
    }

    fun release() {
        if (offset == 0f || offset >= travel || settling?.isActive == true) return
        // Only use the short-pull threshold to decide where an unfinished drag settles.
        if (offset >= threshold) expand() else settle(0f)
    }

    fun expand() {
        if (offset >= travel) onExpanded() else settle(1f)
    }

    private fun settle(target: Float) {
        settling?.cancel()
        val start = progress
        val duration = (150 + 270 * abs(target - start)).toInt()
        settling = scope.launch {
            animate(start, target, animationSpec = tween(duration, easing = CubicBezierEasing(.32f, .1f, .28f, 1f))) { value, _ ->
                offset = travel * value
            }
            if (target == 1f) onExpanded()
        }
    }

    // Align adjacent opaque layers to the same pixel so the grid cannot peek through the seam.
    private val panelY get() = round(offset)

    // Keep the selected week under the finger until it reaches its row in the month.
    private fun weekY(top: Float) = if (top <= travel) minOf(panelY, top) else round(top * progress)

    fun Modifier.monthLayer(weekTop: Float) = graphicsLayer {
        translationY = weekY(weekTop) - weekTop
        alpha = (offset / threshold).coerceIn(0f, 1f)
    }

    fun Modifier.weekLayer(weekTop: Float) = graphicsLayer {
        translationY = weekY(weekTop)
        // Switch both versions of the same row together to avoid overlapping event labels.
        alpha = if (offset >= maxOf(weekTop, threshold) || progress >= .9f) 0f else 1f
    }.background(DarkBackground)

    fun Modifier.agendaLayer() = graphicsLayer {
        translationY = panelY
    }.background(DarkBackground)
}

/** The preview becomes the live month without recreating its list or changing the visible month mid-pull. */
@Composable
internal fun MonthWithAgenda(
    months: List<YearMonth>,
    date: LocalDate?,
    initialMonth: () -> YearMonth,
    lookup: TaskDateLookup,
    onDateSelected: (LocalDate) -> Unit,
    onVisibleMonthChanged: (YearMonth) -> Unit,
    onExpanded: () -> Unit,
    modifier: Modifier = Modifier,
    onDaySwiped: (LocalDate) -> Unit = onDateSelected,
    dayContent: @Composable (LocalDate, MonthReveal, Modifier) -> Unit
) {
    val grid = rememberMonthCalendarGrid(months)
    var lastDate by remember { mutableStateOf(date) }
    val density = LocalDensity.current
    val stripHeight = with(density) { weekStripHeight().roundToPx() }
    val latestExpand by rememberUpdatedState(onExpanded)
    var weekdayHeight by remember { mutableIntStateOf(0) }
    var height by remember { mutableIntStateOf(0) }
    // Paging between days keeps the week folded. Going to the month resets it.
    val day = key(date != null, density) {
        val scope = rememberCoroutineScope()
        remember(stripHeight) {
            DayExpansion(scope, with(density) { 38.dp.toPx() }) { (weekdayHeight + stripHeight).toFloat() }
        }
    }
    val reveal = key(date, day) {
        val scope = rememberCoroutineScope()
        remember { MonthReveal(with(density) { 56.dp.toPx() }, scope, { height - stripHeight }, day) { latestExpand() } }
    }
    val weekTop = if (date != null) grid.weekTopPx(date, lookup) else 0f
    BackHandler(enabled = day.full) { day.showWeek() }
    val hidden = if (day.full) Modifier.clearAndSetSemantics {} else Modifier
    Column(with(day) { modifier.dayViewport() }) {
        Box(Modifier.onSizeChanged { weekdayHeight = it.height }.then(hidden)) { CalendarWeekdays() }
        Box(Modifier.weight(1f).fillMaxSize().clipToBounds().onSizeChanged { height = it.height }) {
            if (date == null || reveal.visible) {
                val month = remember { date?.let(YearMonth::from) ?: initialMonth() }
                val anchor = remember { date ?: lastDate?.takeIf { YearMonth.from(it) == month } }
                val preview = date != null
                val layer = if (preview) with(reveal) {
                    Modifier.monthLayer(weekTop).clearAndSetSemantics {}
                } else Modifier
                ScrollableMonthCalendar(
                    months, null, lookup, month,
                    onDateSelected = { if (!preview) onDateSelected(it) },
                    onVisibleMonthChanged = onVisibleMonthChanged,
                    modifier = Modifier.fillMaxSize().then(layer),
                    grid = grid,
                    initialDate = anchor,
                    preview = preview
                )
            }
            if (date != null) {
                SideEffect { lastDate = date }
                AgendaPages(date, grid.weeks, day.full, onDaySwiped) { pageDate ->
                    dayContent(pageDate, reveal, with(reveal) { Modifier.weekLayer(weekTop).then(hidden) })
                }
            }
        }
    }
}


/** Keep the current list mounted when folding the week; load neighbouring days only on demand. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun AgendaPages(
    date: LocalDate,
    weeks: List<List<LocalDate>>,
    full: Boolean,
    onDaySwiped: (LocalDate) -> Unit,
    content: @Composable (LocalDate) -> Unit
) {
    val start = weeks.firstOrNull()?.firstOrNull() ?: date
    val count = (weeks.size * 7).coerceAtLeast(1)
    val index = (date.toEpochDay() - start.toEpochDay()).toInt()
    if (index !in 0 until count) {
        content(date)
        return
    }
    val pager = rememberPagerState(initialPage = index) { count }
    val latestSwipe by rememberUpdatedState(onDaySwiped)
    val latestDate by rememberUpdatedState(date)
    val enabled by rememberUpdatedState(full)
    // External date taps and the Today button are not swipes. Never feed them back as taps.
    LaunchedEffect(index) {
        if (pager.settledPage != index) pager.scrollToPage(index)
    }
    LaunchedEffect(pager, start) {
        snapshotFlow { pager.settledPage }.drop(1).collect { page ->
            val target = start.plusDays(page.toLong())
            if (enabled && target != latestDate) latestSwipe(target)
        }
    }
    HorizontalPager(state = pager, userScrollEnabled = full, modifier = Modifier.fillMaxSize()) { page ->
        // A prefetched neighbour must not expose duplicate actions to accessibility services.
        val semantics = if (page == index) Modifier else Modifier.clearAndSetSemantics {}
        Box(Modifier.fillMaxSize().then(semantics)) { content(start.plusDays(page.toLong())) }
    }
}
