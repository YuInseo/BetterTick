package com.bettertick.ui.screens.tasks.components

import com.bettertick.data.model.Task
import com.bettertick.data.model.leaveEntries
import com.bettertick.data.model.leaveOn
import com.bettertick.util.DateUtils.toTimestamp
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class ShiftLeavePickerTest {
    private val start = LocalDate.of(2026, 12, 31)
    private val day = start.plusDays(1)
    private val prior = mapOf(start.toString() to "후병가")
    private val series = Task(id = "shift", title = "주간", dueDate = start.toTimestamp(), repeatRule = "DAILY",
        notes = "보존할 메모", leaves = prior, dayShifts = mapOf(day.toString() to "야간"))

    @Test fun allHalfDaysReplaceOnlyTheSelectedOccurrenceAndCanBeCleared() {
        var draft = series
        for (type in listOf("전병가", "후병가", "전반차", "후반차", "병가", "연차", "지휴", "특휴")) {
            draft = draft.withShiftLeave(day, type)
            assertEquals(series.copy(leaves = prior + (day.toString() to type)), draft)
            assertSame(draft, draft.withShiftLeave(day, type))
        }
        assertEquals(series, draft.withShiftLeave(day, null))
        assertSame(series, series.withShiftLeave(day, "아무거나"))
    }

    @Test fun onlyRealWorkOccurrencesGetThePicker() {
        assertNull(series.leaveEditorDay(null))
        assertEquals(day, series.leaveEditorDay(day))
        for (invalid in listOf(
            series.copy(dueDate = null), series.copy(title = "영화"), series.copy(parentId = "parent"),
            series.copy(exceptions = listOf(day.toString())), series.copy(repeatEnd = "DATE:$start"),
            series.copy(dayShifts = mapOf(day.toString() to "비번")),
            series.copy(completedDates = listOf("x:$day"))
        )) {
            assertNull(invalid.leaveEditorDay(day))
            assertSame(invalid, invalid.withShiftLeave(day, "전반차"))
        }
    }

    @Test fun legacyOneOffTitleIsConvertedOnlyAfterAnExplicitChange() {
        val legacy = Task(title = "일근 (후반차)", dueDate = start.toTimestamp())
        assertEquals(start, legacy.leaveEditorDay(null))
        assertSame(legacy, legacy.withShiftLeave(start, "후반차"))
        assertSame(legacy, legacy.withShiftLeave(day, "전병가"))
        val replaced = legacy.withShiftLeave(start, "전병가")
        assertEquals("일근", replaced.title)
        assertEquals(listOf(start to "전병가"), replaced.leaveEntries())
        assertNull(legacy.withShiftLeave(start, null).leaveOn(start))
    }

    @Test fun aLegacySuffixOnARepeatingTitleDoesNotChangeOtherDates() {
        val legacy = series.copy(title = "주간 (병가)")
        val chosen = legacy.withShiftLeave(day, "병가")
        assertEquals(prior + (day.toString() to "병가"), chosen.leaves)
        val cleared = chosen.withShiftLeave(day, null)
        assertEquals(legacy.title, cleared.title)
        assertEquals(legacy.leaveEntries(), cleared.leaveEntries())
        assertEquals("후병가", cleared.leaveOn(start))
        assertEquals("병가", cleared.leaveOn(day.plusDays(1)))
        assertNull(cleared.leaveOn(day))
    }
}
