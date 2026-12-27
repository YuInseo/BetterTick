package com.bettertick.data.model

/**
 * Retired from the Android planner. Keep stored rule, leave, shift, and workplace
 * fields readable for legacy records and payroll compatibility; do not migrate
 * or rewrite those records just because their editors are no longer offered.
 */
internal object LegacyWorkFeatures {
    const val ENABLED = false
}

internal fun Task.usesWorkPresentation(): Boolean = LegacyWorkFeatures.ENABLED && isShiftTask()
