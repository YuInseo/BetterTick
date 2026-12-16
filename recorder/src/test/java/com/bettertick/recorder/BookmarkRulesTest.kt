package com.bettertick.recorder

import org.junit.Assert.*
import org.junit.Test

class BookmarkRulesTest {
    @Test fun bookmarkTimeUsesCurrentSplitAndRejectsPausedOrStoppedCapture() {
        assertEquals(7000L, bookmarkOffset(37_000, 30_000, true))
        assertEquals(0L, bookmarkOffset(30_000, 30_000, true))
        assertNull(bookmarkOffset(29_999, 30_000, true))
        assertNull(bookmarkOffset(42_000, 30_000, false))
    }

    @Test fun replayOnlyPersistsMarkersInsideTheSelectedAudioSnapshot() {
        val markers = listOf(
            ReplayBookmark(159_999, 1, BookmarkKind.SHAKE),
            ReplayBookmark(160_000, 2, BookmarkKind.SCREEN),
            ReplayBookmark(168_000, 3, BookmarkKind.MANUAL),
            ReplayBookmark(176_000, 4, BookmarkKind.SCREEN),
        )
        val ring = ReplayBuffer(16_000)
        val samples = ShortArray(176_000)
        ring.append(samples, samples.size)
        val (end, snapshot) = ring.capture()
        ring.append(ShortArray(16_000), 16_000)
        assertEquals(
            listOf(RecordingBookmark(0, 2, BookmarkKind.SCREEN), RecordingBookmark(500, 3, BookmarkKind.MANUAL)),
            replayBookmarksFor(markers, end, snapshot.size, 16_000),
        )
    }

    @Test fun shakeRequiresTwoSeparatelyRearmedPeaks() {
        val d = ShakeDetector()
        assertFalse(d.onMagnitude(1.0f, 0))
        assertFalse(d.onMagnitude(2.6f, 50))
        assertFalse(d.onMagnitude(2.7f, 180))
        assertFalse(d.onMagnitude(1.1f, 210))
        assertTrue(d.onMagnitude(2.6f, 300))
        d.reset()
        assertFalse(d.onMagnitude(2.7f, 2000))
        assertFalse(d.onMagnitude(1.1f, 2050))
        assertFalse(d.onMagnitude(2.7f, 3000))
    }

    @Test fun repeatedWakeAndShakeWithinOneGestureOnlyAddOneBookmark() {
        val gate = BookmarkGate()
        assertTrue(gate.allow(0))
        assertFalse(gate.allow(400))
        assertFalse(gate.allow(1499))
        assertTrue(gate.allow(1500))
    }
}
