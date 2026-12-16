package com.bettertick.recorder

import org.junit.Assert.assertEquals
import org.junit.Test

class TranscriptTimingTest {
    @Test fun highlightUsesHalfOpenIntervalsAndSkipsSilence() {
        val lines = listOf(TranscriptLine(1400, 2800, "첫 부분"), TranscriptLine(4000, 5800, "다음 부분"))
        assertEquals(-1, activeTranscriptLine(lines, 0))
        assertEquals(0, activeTranscriptLine(lines, 1400))
        assertEquals(0, activeTranscriptLine(lines, 2799))
        assertEquals(-1, activeTranscriptLine(lines, 2800))
        assertEquals(1, activeTranscriptLine(lines, 4000))
        assertEquals(-1, activeTranscriptLine(lines, 5800))
    }

    @Test fun normalizationDoesNotReorderSpeechAtOverlappingBoundaries() {
        val rows = normalizeTranscriptLines(listOf(
            TranscriptLine(330, 500, "two"),
            TranscriptLine(0, 350, " one "),
            TranscriptLine(10, 20, " "),
            TranscriptLine(140, 200, "stale"),
        ))
        assertEquals(listOf(TranscriptLine(0, 350, "one"), TranscriptLine(350, 500, "two")), rows)
        assertEquals(1, activeTranscriptLine(rows, 350))
    }

    @Test fun pairingRejectsNonHttpsAndHiddenUrlComponents() {
        val code = "abcABC123_abcABC123_abcABC123_abcABC123"
        assertEquals(null, TranscriptConfig.create("http://example.com", code, false))
        assertEquals(null, TranscriptConfig.create("https://user@example.com", code, false))
        assertEquals(null, TranscriptConfig.create("https://example.com/?forward=1", code, false))
        assertEquals(null, TranscriptConfig.create("https://example.com", "short-token", false))
        assertEquals("https://example.com", TranscriptConfig.create("https://example.com/", code, false)?.server)
    }
}
