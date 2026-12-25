package com.bettertick.ui.screens.calendar.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.pageLeft
import androidx.compose.ui.semantics.pageRight
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Move whole layers during a swipe. The selected day or month changes only on landing.
 * A month page owns its vertical list state, while an agenda is keyed by its date.
 */
@Composable
internal fun <K : Any, P : Any> CalendarPages(
    current: K,
    previous: K?,
    next: K?,
    page: P,
    enabled: Boolean,
    preloadDelayMillis: Long?,
    createPage: (K) -> P,
    onLanding: (K, P) -> Unit,
    modifier: Modifier = Modifier,
    onDragStart: suspend () -> Unit = {},
    content: @Composable (P, Boolean, Modifier) -> Unit
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val width = size.width
    var x by remember(current, enabled) { mutableFloatStateOf(0f) }
    var animation by remember(current, enabled) { mutableStateOf<Job?>(null) }
    val scope = key(current, enabled) { rememberCoroutineScope() }
    val density = LocalDensity.current.density
    val neighbours = remember { mutableStateMapOf<K, P>() }
    fun prepare(key: K?) {
        if (key != null && key !in neighbours) neighbours[key] = createPage(key)
    }
    // Do not build more calendars while the week is folding or a list is flinging.
    LaunchedEffect(current, previous, next, enabled, preloadDelayMillis) {
        neighbours.keys.toList().filter { !enabled || (it != previous && it != next) }
            .forEach { neighbours.remove(it) }
        if (!enabled || preloadDelayMillis == null) return@LaunchedEffect
        // Small agendas can be made ready as soon as the week disappears.
        // Stagger the much larger month grids when vertical scrolling stops.
        delay(preloadDelayMillis)
        if (x == 0f) prepare(next)
        if (preloadDelayMillis > 0) delay(110)
        if (x == 0f) prepare(previous)
    }
    fun land(target: K) {
        val destination = neighbours[target] ?: createPage(target)
        neighbours[current] = page
        onLanding(target, destination)
    }
    val drag = rememberDraggableState { dx ->
        val position = (x + dx).coerceIn(-width.toFloat(), width.toFloat())
        val target = if (position < 0f) next else previous
        if (position != 0f) prepare(target)
        x = if (target == null) 0f else position
    }
    val actions = if (!enabled) Modifier else Modifier.semantics {
        if (previous != null) pageLeft { land(previous); true }
        if (next != null) pageRight { land(next); true }
    }
    Box(modifier.clipToBounds().onSizeChanged { size = it }.then(actions).draggable(
        state = drag, orientation = Orientation.Horizontal, enabled = enabled,
        onDragStarted = {
            animation?.cancel()
            onDragStart()
        },
        onDragStopped = { velocity ->
            val target = if (x < 0f) next else previous
            val advance = shouldTurnPage(x, velocity, density)
            val end = if (!advance) 0f else if (x < 0f) -width.toFloat() else width.toFloat()
            // Carry momentum into the settle without overshooting either edge.
            val remaining = end - x
            val limit = 20f * abs(remaining)
            val speed = if (velocity * remaining > 0f) velocity.coerceIn(-limit, limit) else 0f
            animation = scope.launch {
                animate(x, end, initialVelocity = speed,
                    animationSpec = spring(stiffness = 700f, visibilityThreshold = 1f)
                ) { value, _ -> x = value }
                if (advance && target != null) land(target)
                x = 0f
            }
        }
    )) {
        val pages = buildList {
            add(0 to page)
            if (enabled && previous != null) neighbours[previous]?.let { add(-1 to it) }
            if (enabled && next != null) neighbours[next]?.let { add(1 to it) }
        }
        for ((side, item) in pages) {
            // Keep the very same composition and list position as a neighbour becomes active.
            key(item) {
                val active = side == 0
                val hidden = if (active) Modifier else Modifier.clearAndSetSemantics {}
                content(item, active, Modifier.fillMaxSize().graphicsLayer {
                    translationX = x + side * width
                    alpha = if (active || side * x < 0f) 1f else 0f
                }.prepareRows(active, size.height) { side * x < 0f }.then(hidden))
            }
        }
    }
}

/** Ignore a tiny twitch, respect a deliberate change of direction just before release. */
internal fun shouldTurnPage(offset: Float, velocity: Float, density: Float): Boolean {
    if (abs(offset) < 12f * density) return false
    if (abs(velocity) >= 600f * density) return offset * velocity > 0f
    return abs(offset) >= 56f * density
}

/**
 * Let an offscreen lazy list compose a few rows per frame. A drag always gets
 * the full viewport immediately, even if preparation is still in progress.
 */
@Composable
private fun Modifier.prepareRows(active: Boolean, height: Int, entering: () -> Boolean): Modifier {
    val step = with(LocalDensity.current) { 128.dp.roundToPx() }
    var prepared by remember { mutableIntStateOf(if (active) Int.MAX_VALUE else step) }
    val visible by remember(active, entering) { derivedStateOf { active || entering() } }
    LaunchedEffect(active, height) {
        if (!active) {
            while (prepared < height) {
                withFrameNanos { prepared += step }
            }
        }
        prepared = Int.MAX_VALUE
    }
    return layout { measurable, constraints ->
        val limit = if (prepared >= constraints.maxHeight || visible) constraints.maxHeight else prepared
        val child = measurable.measure(constraints.copy(minHeight = limit, maxHeight = limit))
        layout(child.width, constraints.maxHeight) { child.placeRelative(0, 0) }
    }
}
