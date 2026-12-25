package com.bettertick.ui.screens.calendar

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Unlike the generic transform detector, a one-finger pan is not a candidate
 * here. Let the lazy calendar/list own its drag from the first movement.
 */
internal suspend fun PointerInputScope.detectCalendarPinch(onZoom: (Float) -> Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var accumulated = 1f
        var accepted = false
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val pointers = event.changes.count { it.pressed && it.previousPressed }
            if (pointers >= 2) {
                val zoom = event.calculateZoom()
                if (zoom != 1f) {
                    if (accepted) onZoom(zoom)
                    else {
                        accumulated *= zoom
                        if (abs(accumulated - 1f) >= .04f) {
                            accepted = true
                            onZoom(accumulated)
                        }
                    }
                }
                if (accepted) event.changes.forEach { it.consume() }
            } else if (!accepted) accumulated = 1f
        } while (event.changes.any { it.pressed })
    }
}

/** The week strip, day heading and list all open the month during the drag. */
@Composable
internal fun Modifier.expandMonthOnDrag(onExpand: () -> Unit): Modifier {
    val threshold = with(LocalDensity.current) { 32.dp.toPx() }
    val latestExpand by rememberUpdatedState(onExpand)
    val drag = remember(threshold) { MonthDrag(threshold) { latestExpand() } }
    return nestedScroll(drag).pointerInput(drag) {
        awaitEachGesture {
            // Reset even when a child takes the gesture or the previous drag was cancelled.
            val down = awaitFirstDown(requireUnconsumed = false)
            drag.reset()
            // A scrolling child handles its own pointer stream. Only its unused motion
            // reaches onPostScroll. This path covers the strip, heading and blank space.
            val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, overSlop ->
                change.consume()
                drag.move(overSlop)
            } ?: return@awaitEachGesture
            verticalDrag(start.id) { change ->
                drag.move(change.positionChange().y)
                change.consume()
            }
        }
    }
}

internal class MonthDrag(private val threshold: Float, private val onExpand: () -> Unit) : NestedScrollConnection {
    private var distance = 0f
    private var opened = false

    fun reset() {
        distance = 0f
        opened = false
    }

    fun move(delta: Float) {
        if (opened) return
        distance = (distance + delta).coerceAtLeast(0f)
        if (distance >= threshold) {
            opened = true
            onExpand()
        }
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.Drag) return Offset.Zero
        if (consumed.y != 0f) distance = 0f
        move(available.y)
        return Offset(0f, available.y.coerceAtLeast(0f))
    }
}
