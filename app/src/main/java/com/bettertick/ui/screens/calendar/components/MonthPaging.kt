package com.bettertick.ui.screens.calendar.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.YearMonth
import kotlin.math.abs

/** Keep a single continuous vertical calendar. The adjacent month is a preview only during a swipe. */
@Composable
internal fun MonthPages(
    months: List<YearMonth>,
    current: YearMonth,
    grid: MonthCalendarGrid,
    state: LazyListState,
    preview: Boolean,
    onLanding: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (LazyListState, Boolean, Modifier) -> Unit
) {
    var width by remember { mutableIntStateOf(0) }
    var x by remember { mutableFloatStateOf(0f) }
    var target by remember { mutableStateOf<YearMonth?>(null) }
    var origin by remember { mutableStateOf(current) }
    var animation by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val distance = with(LocalDensity.current) { 56.dp.toPx() }
    val drag = rememberDraggableState { dx ->
        val next = (x + dx).coerceIn(-width.toFloat(), width.toFloat())
        val month = if (next < 0f) origin.plusMonths(1) else origin.minusMonths(1)
        target = month.takeIf { next != 0f && it in months }
        x = if (target == null) 0f else next
    }
    Box(modifier.clipToBounds().onSizeChanged { width = it.width }.draggable(
        state = drag, orientation = Orientation.Horizontal, enabled = !preview,
        onDragStarted = {
            animation?.cancel()
            state.stopScroll()
            if (x == 0f) origin = current
        },
        onDragStopped = { velocity ->
            val next = target
            val advance = next != null && (abs(x) >= distance || (abs(velocity) > 1200f && velocity * x > 0f))
            val end = if (!advance) 0f else if (x < 0) -width.toFloat() else width.toFloat()
            animation = scope.launch {
                animate(x, end, animationSpec = tween(190)) { value, _ -> x = value }
                if (advance) {
                    state.scrollToItem(grid.startIndex(next, null))
                    onLanding(next)
                }
                x = 0f
                target = null
            }
        }
    )) {
        content(state, preview, Modifier.fillMaxSize().graphicsLayer { translationX = x })
        target?.let { month ->
            key(month) {
                val adjacent = rememberLazyListState(grid.startIndex(month, null))
                content(adjacent, true, Modifier.fillMaxSize().graphicsLayer {
                    translationX = x + (if (month > origin) width else -width)
                }.clearAndSetSemantics {})
            }
        }
    }
}
