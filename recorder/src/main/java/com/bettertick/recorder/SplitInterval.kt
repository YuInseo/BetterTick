package com.bettertick.recorder

internal const val MAX_SPLIT_MINUTES = 12 * 60

internal fun parseSplitMinutes(input: String, hours: Boolean): Int? {
    val number = input.trim().toIntOrNull() ?: return null
    return if (hours) {
        if (number in 1..12) number * 60 else null
    } else {
        number.takeIf { it in 1..MAX_SPLIT_MINUTES }
    }
}

internal fun splitDurationMs(minutes: Int): Long? =
    minutes.takeIf { it in 1..MAX_SPLIT_MINUTES }?.times(60_000L)

internal fun splitRemainingMs(limit: Long, segmentStartMs: Long, sessionElapsedMs: Long): Long =
    (limit - (sessionElapsedMs - segmentStartMs).coerceAtLeast(0)).coerceAtLeast(0)

internal fun splitIntervalLabel(minutes: Int): String = when {
    splitDurationMs(minutes) == null -> "안 나눔"
    minutes % 60 == 0 -> "${minutes / 60}시간"
    else -> "${minutes}분"
}
