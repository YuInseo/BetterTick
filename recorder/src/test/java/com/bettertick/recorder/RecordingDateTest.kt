package com.bettertick.recorder

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecordingDateTest {
    private val kst = ZoneId.of("Asia/Seoul")
    private val today = LocalDate.of(2026, 12, 21)
    private val yesterday = today.minusDays(1)
    private val modifiedToday = Instant.parse("2026-12-21T07:00:00Z").toEpochMilli()

    @Test fun usesCaptureDateNotModificationTime() {
        assertEquals(yesterday, recordingDate("rec_20261220_235959_1234.m4a", modifiedToday, kst))
        assertEquals(today, recordingDate("rec_20261221_000000_5678_df.m4a", 0, kst))
    }

    @Test fun supportsReplayAndRegularFiles() {
        val files = listOf("rec_20261220_235959_1234.m4a", "replay_20261221_010000_abcd.wav",
            "rec_20261221_160000_xyz.m4a", "rec_20261222_010000_abcd.m4a")
        assertEquals(files.subList(1, 3), files.filter { recordingDate(it, 0, kst) == today })
    }

    @Test fun usesLocalModificationDateForLegacyFiles() {
        val midnight = Instant.parse("2026-12-20T15:00:00Z").toEpochMilli()
        assertEquals(yesterday, recordingDate("legacy.m4a", midnight - 1, kst))
        assertEquals(today, recordingDate("legacy.m4a", midnight, kst))
    }

    @Test fun rejectsInvalidDatesWithoutFallback() {
        assertNull(recordingDate("rec_20260230_180000_id.m4a", 0, kst))
        assertNull(recordingDate("unknown.m4a", 0, kst))
    }
}
