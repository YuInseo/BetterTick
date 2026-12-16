package com.bettertick.recorder

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ReplayBufferTest {
    @Test fun wrapRetainsLatestSamplesInChronologicalOrder() {
        val ring = ReplayBuffer(5)
        ring.append(shortArrayOf(1, 2, 3), 3)
        ring.append(shortArrayOf(4, 5, 6, 7, 99), 4)
        assertArrayEquals(shortArrayOf(3, 4, 5, 6, 7), ring.snapshot())
        assertEquals(5, ring.size())
    }

    @Test fun snapshotsStayIndependentDuringCapture() {
        val ring = ReplayBuffer(3)
        ring.append(shortArrayOf(1, 2), 2)
        val saved = ring.snapshot()
        ring.append(shortArrayOf(3, 4, 5, 6, 7), 5)
        assertArrayEquals(shortArrayOf(1, 2), saved)
        assertArrayEquals(shortArrayOf(5, 6, 7), ring.snapshot())
        ring.clear()
        assertEquals(0, ring.size())
        ring.append(shortArrayOf(8), 1)
        assertArrayEquals(shortArrayOf(8), ring.snapshot())
    }

    @Test fun fullThirtySecondsHasNoPreviousSamples() {
        val size = 30 * 16_000
        val ring = ReplayBuffer(size)
        val input = ShortArray(size + 1729) { it.toShort() }
        for (from in input.indices step 800) {
            val chunk = input.copyOfRange(from, minOf(from + 800, input.size))
            ring.append(chunk, chunk.size)
        }
        assertArrayEquals(input.copyOfRange(1729, input.size), ring.snapshot())
    }

    @Test fun wavHeaderAndPcmArePlayableLayout() {
        val pcm = shortArrayOf(-32768, -1, 0, 1, 32767)
        val out = ByteArrayOutputStream()
        writeReplayWav(out, pcm, 16000)
        val bytes = out.toByteArray()
        val le = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(bytes, 8, 4, Charsets.US_ASCII))
        assertEquals("data", String(bytes, 36, 4, Charsets.US_ASCII))
        assertEquals(bytes.size - 8, le.getInt(4))
        assertEquals(16000, le.getInt(24))
        assertEquals(10, le.getInt(40))
        assertArrayEquals(pcm, ShortArray(5) { le.getShort(44 + it * 2) })
        assertTrue(isReplayWav("replay_20261217_052001_test.wav"))
        assertFalse(isReplayWav("replay_20261217_052001_test.wav.part"))
        assertFalse(isReplayWav("rec_20261217_052001_test.m4a"))
    }
}
