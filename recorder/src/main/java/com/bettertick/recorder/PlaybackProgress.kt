package com.bettertick.recorder

import kotlin.math.roundToLong

/** All values are milliseconds from the beginning of the active file. */
internal data class PlaybackUiState(
    val fileName: String? = null,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val isPlaying: Boolean = false,
)

internal fun clampPlaybackOffset(offsetMs: Long, durationMs: Long): Long =
    if (durationMs <= 0L) 0L else offsetMs.coerceIn(0L, durationMs - 1L)

internal fun playbackFraction(positionMs: Long, durationMs: Long): Float =
    if (durationMs <= 0L) 0f
    else (positionMs.coerceIn(0L, durationMs).toDouble() / durationMs).toFloat()

/** The slider can display the exact end; the MediaPlayer target is clamped separately. */
internal fun playbackOffset(fraction: Float, durationMs: Long): Long {
    if (durationMs <= 0L || !fraction.isFinite()) return 0L
    return (fraction.coerceIn(0f, 1f).toDouble() * durationMs).roundToLong()
        .coerceIn(0L, durationMs)
}

/** Accept one in-flight native seek and retain the latest requested position. */
internal class PlaybackSeekQueue {
    var pending: Long? = null
        private set
    private var queued: Long? = null
    val displayOffset: Long? get() = queued ?: pending

    /** Returns true when the caller should issue a native seek immediately. */
    fun request(offset: Long): Boolean {
        if (pending != null) {
            queued = offset
            return false
        }
        pending = offset
        return true
    }

    /** On native completion, return the queued target, if any. */
    fun complete(): Long? {
        pending = queued
        queued = null
        return pending
    }

    fun clear() {
        pending = null
        queued = null
    }
}
