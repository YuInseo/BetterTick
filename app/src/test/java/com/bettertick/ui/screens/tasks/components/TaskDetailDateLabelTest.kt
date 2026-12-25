package com.bettertick.ui.screens.tasks.components

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class TaskDetailDateLabelTest {
    private val clock: (LocalTime) -> String = { it.toString() }

    @Test fun durationsKeepMinutesEvenForShortAndOvernightEvents() {
        assertEquals("30분", durationLabel(30))
        assertEquals("1시간", durationLabel(60))
        assertEquals("1시간 30분", durationLabel(90))
        assertEquals("12시간 45분", durationLabel(765))
    }

    @Test fun laterOccurrenceIsNotTheSeriesStart() {
        val first = LocalDate.of(2026, 12, 30)
        val day = LocalDate.of(2027, 1, 3)
        assertEquals(first, scheduleStart(first, day, day, removingRepeat = false))
        assertEquals(day.plusDays(1), scheduleStart(first, day, day.plusDays(1), removingRepeat = false))
        assertEquals(day, scheduleStart(first, day, day, removingRepeat = true))
        assertEquals(day, scheduleStart(null, day, day, removingRepeat = false))
    }

    @Test fun olderShiftRulesUseTheSameUnitAsNewRotations() {
        val choice = RepeatChoice.Custom(CustomRepeatType.ByDueDate, 4, CustomRepeatUnit.Day)
        assertEquals(choice, parseRepeatRule("CUSTOM|ByDueDate|4|DAY||"))
        assertEquals(choice, parseRepeatRule(choice.toRule()))
    }

    @Test fun selectedRepetitionUsesSelectedDayAndSeriesTime() {
        val anchor = LocalDateTime.of(2026, 10, 5, 19, 0)
        assertEquals("11월 14일 (토) · 19:00–20:00", formatTaskDateLabel(
            anchor, 60, LocalDate.of(2026, 11, 14), clock))
        assertEquals(LocalDateTime.of(2026, 10, 5, 19, 0), anchor)
    }

    @Test fun normalTaskKeepsItsScheduledDate() {
        assertEquals("10월 5일 (월) · 19:00", formatTaskDateLabel(
            LocalDateTime.of(2026, 10, 5, 19, 0), 0, formatTime = clock))
    }

    @Test fun overnightEndMakesNextDayExplicit() {
        assertEquals("11월 14일 (토) · 21:00–03:00 (+1일)", formatTaskDateLabel(
            LocalDateTime.of(2026, 11, 14, 21, 0), 360, formatTime = clock))
    }

    @Test fun allDayAndUnscheduledLabelsOmitTimes() {
        assertEquals("날짜 설정", formatTaskDateLabel(null, 60, formatTime = clock))
        assertEquals("11월 14일 (토)", formatTaskDateLabel(
            LocalDateTime.of(2026, 11, 14, 0, 0), 0, formatTime = clock))
    }
}
