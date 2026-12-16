package com.bettertick.recorder

import org.junit.Assert.*
import org.junit.Test

class SplitIntervalTest {
    @Test fun customMinutesAndHoursAreNormalized() {
        assertEquals(1, parseSplitMinutes("1", false))
        assertEquals(90, parseSplitMinutes(" 90 ", false))
        assertEquals(120, parseSplitMinutes("2", true))
        assertEquals(720, parseSplitMinutes("12", true))
        assertEquals(720, parseSplitMinutes("720", false))
        listOf("", "0", "-1", "1.5", "721", "9999999999").forEach {
            assertNull(parseSplitMinutes(it, false))
        }
        assertNull(parseSplitMinutes("13", true))
        assertEquals("안 나눔", splitIntervalLabel(0))
        assertEquals("90분", splitIntervalLabel(90))
        assertEquals("2시간", splitIntervalLabel(120))
    }

    @Test fun countdownStartsAtTheCurrentFileAndUsesActiveTime() {
        val limit = checkNotNull(splitDurationMs(1))
        // The second file starts two minutes into a session. Time spent paused
        // is not included in sessionElapsedMs by RecorderState.Status.
        assertEquals(60_000L, splitRemainingMs(limit, 120_000L, 120_000L))
        assertEquals(20_000L, splitRemainingMs(limit, 120_000L, 160_000L))
        assertEquals(20_000L, splitRemainingMs(limit, 120_000L, 160_000L))
        assertEquals(0L, splitRemainingMs(limit, 120_000L, 180_000L))
        assertEquals(0L, splitRemainingMs(limit, 120_000L, 182_000L))
        assertEquals(43_200_000L, splitDurationMs(720))
        assertNull(splitDurationMs(0))
        assertNull(splitDurationMs(Int.MAX_VALUE))
    }

    @Test fun registrationErrorDoesNotTreatAllStatus8FailuresAsMisconfigured() {
        assertTrue(isDriveClientRegistrationError("8: [8] Unknown error [status=UNREGISTERED_ON_API_CONSOLE]"))
        assertFalse(isDriveClientRegistrationError("8: Unknown error"))
        assertFalse(isDriveClientRegistrationError(null))
    }
}
