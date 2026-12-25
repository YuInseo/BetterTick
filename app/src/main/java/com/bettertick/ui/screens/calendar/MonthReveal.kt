package com.bettertick.ui.screens.calendar

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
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

/** Keep both surfaces at their final size. Only their layers move while the finger is down. */
internal class MonthReveal(
    val threshold: Float,
    private val scope: CoroutineScope,
    private val availableHeight: () -> Int,
    private val onExpanded: () -> Unit
) {
    private var offset by mutableFloatStateOf(0f)
    private val travel get() = availableHeight().coerceAtLeast(1).toFloat()
    private var settling: Job? = null
    private var opening by mutableStateOf(false)
    val visible by derivedStateOf { opening || offset > 0f }
    private val progress get() = (offset / travel).coerceIn(0f, 1f)

    fun pull(distance: Float) {
        if (opening) return
        settling?.cancel()
        offset = distance.coerceAtMost(travel)
    }

    fun release() {
        if (opening || offset == 0f) return
        settling?.cancel()
        settling = scope.launch {
            animate(offset, 0f, animationSpec = tween(180, easing = LinearOutSlowInEasing)) { value, _ ->
                offset = value
            }
        }
    }

    fun expand() {
        if (opening) return
        opening = true
        settling?.cancel()
        settling = scope.launch {
            // Continue from the actual drag, not from the collapsed position.
            animate(progress, 1f, animationSpec = tween(420, easing = CubicBezierEasing(.32f, .1f, .28f, 1f))) { value, _ ->
                offset = travel * value
            }
            onExpanded()
        }
    }

    // The week starts at finger speed, then eases into its place as the agenda travels farther.
    private fun weekY(top: Float): Float {
        if (top <= 0f) return 0f
        return offset / (1f + (travel / top - 1f) * progress)
    }

    fun Modifier.monthLayer(weekTop: Float) = graphicsLayer {
        translationY = weekY(weekTop) - weekTop
        alpha = (offset / threshold).coerceIn(0f, 1f)
    }

    fun Modifier.weekLayer(weekTop: Float) = graphicsLayer {
        translationY = weekY(weekTop)
        // Aligned rows share the same numbers but different time labels. Hand them off
        // together during motion so two versions of an event never show through.
        alpha = if (opening && progress >= .34f) 0f else 1f
    }.background(DarkBackground)

    fun Modifier.agendaLayer() = graphicsLayer {
        translationY = offset
    }.background(DarkBackground).graphicsLayer {
        alpha = if (opening) ((.72f - progress) / .48f).coerceIn(0f, 1f) else 1f
    }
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
    dayContent: @Composable (LocalDate, MonthReveal, Modifier) -> Unit
) {
    val grid = rememberMonthCalendarGrid(months)
    var lastDate by remember { mutableStateOf(date) }
    val density = LocalDensity.current
    val stripHeight = with(density) { weekStripHeight().roundToPx() }
    val latestExpand by rememberUpdatedState(onExpanded)
    var height by remember { mutableIntStateOf(0) }
    val reveal = key(date, density) {
        val scope = rememberCoroutineScope()
        remember { MonthReveal(with(density) { 56.dp.toPx() }, scope, { height - stripHeight }) { latestExpand() } }
    }
    val weekTop = if (date != null) grid.weekTopPx(date, lookup) else 0f
    Box(modifier.clipToBounds().onSizeChanged { height = it.height }) {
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
            dayContent(date, reveal, with(reveal) { Modifier.weekLayer(weekTop) })
        }
    }
}
