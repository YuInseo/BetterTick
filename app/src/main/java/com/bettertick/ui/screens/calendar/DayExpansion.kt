package com.bettertick.ui.screens.calendar

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.offset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** A single gesture moves between two adjacent views, even if the finger travels farther. */
internal class DayExpansion(
    private val scope: CoroutineScope,
    private val threshold: Float,
    val travel: () -> Float
) {
    var full by mutableStateOf(false)
        private set
    private var progress by mutableFloatStateOf(0f)
    val folded by derivedStateOf { progress == 1f }
    private var settling: Job? = null

    // Slide the weekday labels and week off together. Give every freed pixel to the same
    // agenda list so the last card remains reachable and the scroll position survives.
    fun Modifier.dayViewport() = clipToBounds().layout { measurable, constraints ->
        val hidden = (travel() * progress).roundToInt()
        val child = measurable.measure(constraints.offset(vertical = hidden))
        layout(child.width, child.height - hidden) { child.placeRelative(0, -hidden) }
    }

    fun hold(): Float {
        settling?.cancel()
        return (1f - progress) * travel()
    }

    fun showWeekPixels(visible: Float) {
        progress = (1f - visible / travel()).coerceIn(0f, 1f)
    }

    fun release() {
        val distance = (if (full) 1f - progress else progress) * travel()
        settle(if (distance >= minOf(threshold, travel() / 2)) !full else full)
    }

    fun showWeek() = settle(false)
    fun showDay() = settle(true)

    private fun settle(expand: Boolean) {
        settling?.cancel()
        full = expand
        val target = if (expand) 1f else 0f
        val remaining = abs(target - progress)
        if (remaining == 0f) return
        settling = scope.launch {
            animate(progress, target, animationSpec = tween((100 + 145 * remaining).roundToInt())) { value, _ ->
                progress = value
            }
        }
    }
}

// In week view only the heading can start an upward pull. A downward start is
// deliberately left to the parent, which also handles pulls from a scrolled list.
internal fun Modifier.expandDayOnDrag(reveal: MonthReveal): Modifier {
    val day = reveal.day
    if (day.full) return this
    return semantics {
        expand("하루 일정 펼치기") {
            day.showDay()
            true
        }
    }.pointerInput(reveal) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (reveal.visible) return@awaitEachGesture
            val drag = MonthDrag(day.travel, day::showWeekPixels, null)
            val visible = day.hold()
            drag.reset(visible)
            var openingMonth = false
            try {
                val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, overSlop ->
                    // Slop can be crossed again on reversal. The first direction owns the gesture.
                    if (visible == day.travel() && overSlop >= 0f) openingMonth = true
                    if (!openingMonth) {
                        change.consume()
                        drag.move(overSlop)
                    }
                }
                if (start != null) {
                    verticalDrag(start.id) { change ->
                        drag.move(change.positionChange().y)
                        change.consume()
                    }
                }
            } finally {
                // The arrow may have just started the expansion on this same pointer-up.
                if (!day.full) day.release()
            }
        }
    }
}
