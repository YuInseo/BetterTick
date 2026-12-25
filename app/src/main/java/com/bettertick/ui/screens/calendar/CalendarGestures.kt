package com.bettertick.ui.screens.calendar

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.Velocity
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

/** The list owns its drag until it reaches the top. The strip and heading drag directly. */
@Composable
internal fun Modifier.expandMonthOnDrag(reveal: MonthReveal, enabled: Boolean = true): Modifier {
    if (!enabled) return this
    val day = reveal.day
    val fromDay = day.full
    val drag = remember(reveal, fromDay) {
        if (fromDay) MonthDrag(day.travel, day::showWeekPixels, null)
        else MonthDrag({ reveal.travel }, reveal::pull, reveal::expand)
    }
    return nestedScroll(drag).pointerInput(drag) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            drag.reset(if (fromDay) day.hold() else reveal.hold())
            try {
                val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, overSlop ->
                    change.consume()
                    drag.move(overSlop)
                }
                if (start != null) {
                    verticalDrag(start.id) { change ->
                        drag.move(change.positionChange().y)
                        change.consume()
                    }
                }
                // When a child consumes slop, its nested scroll is still in progress.
                while (currentEvent.changes.any { it.pressed }) {
                    awaitPointerEvent(PointerEventPass.Final)
                }
            } finally {
                if (fromDay) {
                    if (day.full) day.release()
                } else reveal.release()
            }
        }
    }
}

internal class MonthDrag(
    private val travel: () -> Float,
    private val onPull: (Float) -> Unit,
    private val onExpand: (() -> Unit)?
) : NestedScrollConnection {
    private var distance = 0f
    private var opened = false

    fun reset(start: Float = 0f) {
        distance = start
        opened = false
    }

    fun move(delta: Float) {
        if (opened) return
        val end = travel()
        val next = (distance + delta).coerceIn(0f, end)
        if (next == distance) return
        distance = next
        onPull(distance)
        if (distance >= end && onExpand != null) {
            opened = true
            onExpand()
        }
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.Drag || distance == 0f || available.y >= 0f || opened) return Offset.Zero
        // Undo the exposed portion before handing the rest of an upward drag to the agenda.
        val consumed = available.y.coerceAtLeast(-distance)
        move(consumed)
        return Offset(0f, consumed)
    }

    // Velocity sampled inside the moving agenda can point upward when the finger lifts.
    override suspend fun onPreFling(available: Velocity): Velocity =
        if (distance > 0f) Velocity(0f, available.y) else Velocity.Zero

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.Drag) return Offset.Zero
        if (consumed.y != 0f && distance > 0f) move(-distance)
        move(available.y)
        return Offset(0f, available.y.coerceAtLeast(0f))
    }
}
