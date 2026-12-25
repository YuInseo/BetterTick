package com.bettertick.ui.screens.calendar.components

import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.abs

// Keep gentle releases close to finger speed. Fast flings ease toward a ceiling
// in dp/s so a single flick does not fly through several months on dense screens.
internal fun calendarFlingVelocity(velocity: Float, density: Float): Float =
    velocity / (1f + abs(velocity) / (3600f * density))

private class CalendarFlingBehavior(
    private val delegate: FlingBehavior,
    private val density: Float
) : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float =
        with(delegate) { performFling(calendarFlingVelocity(initialVelocity, density)) }
}

@Composable
fun rememberCalendarFlingBehavior(): FlingBehavior {
    val base = ScrollableDefaults.flingBehavior()
    val density = LocalDensity.current.density
    return remember(base, density) { CalendarFlingBehavior(base, density) }
}
