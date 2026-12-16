package com.bettertick.recorder

internal enum class BookmarkKind(val label: String) {
    MANUAL("직접 추가"), SHAKE("흔들기"), SCREEN("화면 켜짐"),
}

internal data class RecordingBookmark(val offsetMs: Long, val atMs: Long, val kind: BookmarkKind)
internal data class ReplayBookmark(val atFrame: Long, val atMs: Long, val kind: BookmarkKind)

internal fun bookmarkOffset(sessionElapsedMs: Long, fileStartMs: Long, listening: Boolean): Long? =
    (sessionElapsedMs - fileStartMs).takeIf { listening && it >= 0 }

internal fun replayBookmarksFor(
    marks: List<ReplayBookmark>, endFrame: Long, frameCount: Int, rate: Int,
): List<RecordingBookmark> {
    val first = endFrame - frameCount
    return marks.filter { it.atFrame in first until endFrame }.map {
        RecordingBookmark((it.atFrame - first) * 1_000 / rate, it.atMs, it.kind)
    }
}

/** Two distinct strong peaks prevent a single bump from creating a bookmark. */
internal class ShakeDetector {
    private var peak = Long.MIN_VALUE
    private var ready = true

    fun onMagnitude(g: Float, atMs: Long): Boolean {
        if (g <= 1.5f) ready = true
        if (g < 2.4f || !ready) return false
        ready = false
        if (peak == Long.MIN_VALUE || atMs - peak > 650 || atMs < peak) {
            peak = atMs
            return false
        }
        if (atMs - peak < 100) return false
        peak = Long.MIN_VALUE
        return true
    }

    fun reset() {
        peak = Long.MIN_VALUE
        ready = true
    }
}

internal class BookmarkGate {
    private var previous: Long? = null

    fun allow(atMs: Long): Boolean {
        if (previous?.let { atMs >= it && atMs - it < 1_500 } == true) return false
        previous = atMs
        return true
    }
}
