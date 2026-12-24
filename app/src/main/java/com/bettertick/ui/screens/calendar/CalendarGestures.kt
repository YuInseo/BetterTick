package com.bettertick.ui.screens.calendar

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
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

internal fun shouldOpenMonthFromPull(pull: Float, velocity: Float, distance: Float, fling: Float): Boolean =
    pull > 0f && (pull > distance || velocity > fling)
