package com.bettertick.recorder

import org.junit.Assert.*
import org.junit.Test

class PlaybackProgressTest {
    @Test fun progressUsesActualMillisecondsIncludingLongClips() {
        assertEquals(0.25f, playbackFraction(53_000, 212_000), 0.0001f)
        assertEquals(53_000L, playbackOffset(0.25f, 212_000))
        assertEquals(1_800_000L, playbackOffset(0.5f, 3_600_000))
        assertEquals(1f, playbackFraction(3_600_000, 3_600_000), 0f)
    }

    @Test fun sliderAndNativeSeekHaveSafeBounds() {
        assertEquals(0f, playbackFraction(5_000, 0), 0f)
        assertEquals(0L, playbackOffset(Float.NaN, 10_000))
        assertEquals(0L, playbackOffset(-1f, 10_000))
        assertEquals(10_000L, playbackOffset(2f, 10_000))
        assertEquals(9_999L, clampPlaybackOffset(10_000, 10_000))
        assertEquals(0L, clampPlaybackOffset(-100, 10_000))
        assertEquals(0L, clampPlaybackOffset(100, 0))
    }

    @Test fun rapidSeekKeepsOnlyTheLatestQueuedTarget() {
        val queue = PlaybackSeekQueue()
        assertTrue(queue.request(100))
        assertFalse(queue.request(200))
        assertFalse(queue.request(300))
        assertEquals(300L, queue.displayOffset)
        assertEquals(300L, queue.complete())
        assertEquals(300L, queue.pending)
        assertNull(queue.complete())
        assertNull(queue.displayOffset)
    }

    @Test fun switchingOrStoppingClearsOldSeekState() {
        val queue = PlaybackSeekQueue()
        queue.request(100)
        queue.request(200)
        queue.clear()
        assertNull(queue.pending)
        assertNull(queue.displayOffset)
        assertTrue(queue.request(500))
    }
}
