package com.bettertick.ui.screens.tasks

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class QuickAddParserTest {
    private val today = LocalDate.of(2026, 12, 20)
    private val picked = today.plusDays(3)

    @Test fun clockAndRepeatsUseSelectedDay() {
        val timed = QuickAddParser.parse("식사 오후 3시", today, picked)
        assertEquals(picked, timed.date)
        assertEquals(LocalTime.of(15, 0), timed.time)
        assertEquals("식사", timed.title)
        assertEquals("WEEKLY:WEDNESDAY", QuickAddParser.parse("매주 운동", today, picked).repeatRule)
        assertEquals("MONTHLY:23", QuickAddParser.parse("매달 운동", today, picked).repeatRule)
        assertEquals("YEARLY:12:23", QuickAddParser.parse("매년 운동", today, picked).repeatRule)
    }

    @Test fun explicitRelativeDatesStillUseCalendarToday() {
        assertEquals(today, QuickAddParser.parse("오늘 15:00 산책", today, picked).date)
        assertEquals(today.plusDays(1), QuickAddParser.parse("내일 산책", today, picked).date)
        assertEquals(today, QuickAddParser.parse("15:00 산책", today).date)
    }
}
