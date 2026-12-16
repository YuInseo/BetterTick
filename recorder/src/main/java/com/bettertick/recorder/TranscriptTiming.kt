package com.bettertick.recorder

internal data class TranscriptLine(val startMs: Long, val endMs: Long, val text: String)

/** Lines are in playback order, nonoverlapping; silence highlights nothing. */
internal fun activeTranscriptLine(lines: List<TranscriptLine>, positionMs: Long): Int {
    var lo = 0
    var hi = lines.lastIndex
    while (lo <= hi) {
        val mid = (lo + hi).ushr(1)
        val line = lines[mid]
        when {
            positionMs < line.startMs -> hi = mid - 1
            positionMs >= line.endMs -> lo = mid + 1
            else -> return mid
        }
    }
    return -1
}

internal fun normalizeTranscriptLines(lines: List<TranscriptLine>): List<TranscriptLine> {
    val clean = mutableListOf<TranscriptLine>()
    for (line in lines.sortedBy { it.startMs }) {
        val begin = maxOf(0L, line.startMs, clean.lastOrNull()?.endMs ?: 0L)
        if (line.endMs > begin && line.text.isNotBlank()) {
            clean += TranscriptLine(begin, line.endMs, line.text.trim().take(5_000))
        }
    }
    return clean
}
