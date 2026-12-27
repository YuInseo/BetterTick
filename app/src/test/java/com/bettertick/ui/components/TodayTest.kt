package com.bettertick.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZonedDateTime

class TodayTest {
    @Test fun localMidnightDoesNotSpinOrAssumeEveryDayHas24Hours() {
        fun remaining(date: String) = untilNextDay(ZonedDateTime.parse(date))
        assertEquals(1L, remaining("2031-12-31T23:59:59.999999+09:00[Asia/Seoul]"))
        assertEquals(86_400_000L, remaining("2032-02-29T00:00+09:00[Asia/Seoul]"))
        assertEquals(23 * 3_600_000L, remaining("2024-03-10T00:00-05:00[America/New_York]"))
        assertEquals(25 * 3_600_000L, remaining("2024-11-03T00:00-04:00[America/New_York]"))
    }
}
