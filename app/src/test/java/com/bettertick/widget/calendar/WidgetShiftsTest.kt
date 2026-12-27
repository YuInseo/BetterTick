package com.bettertick.widget.calendar

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.datastore.preferences.core.mutablePreferencesOf
import com.bettertick.data.model.Task
import com.bettertick.data.model.abandonedKey
import com.bettertick.data.model.buildShiftTasks
import com.bettertick.ui.screens.tasks.LeavePrefs
import com.bettertick.ui.theme.StyleSkin
import com.bettertick.ui.theme.TickBlue
import com.bettertick.ui.theme.readableOn
import com.bettertick.ui.theme.workShiftColor
import com.bettertick.ui.theme.workShiftDefault
import com.bettertick.widget.WidgetServiceLocator.ReminderSettings
import com.bettertick.widget.theme.WidgetPalette
import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetShiftsTest {
    private val start = LocalDate.of(2026, 12, 30)
    private fun task(title: String) = Task(
        id = title, title = title,
        dueDate = Timestamp(Date.from(start.atStartOfDay(ZoneId.systemDefault()).toInstant()))
    )

    @Test fun navigatingOneWeekDoesNotMoveOtherWidgetsAndTodayFollowsTheNextWeek() {
        val first = mutablePreferencesOf()
        val other = mutablePreferencesOf(WeeklyCalendarWidget.ANCHOR_DATE_KEY to start.minusWeeks(1).toString())
        selectWeek(first, start.plusWeeks(1).toString())
        assertEquals(start.plusWeeks(1), WeeklyCalendarWidget.displayedWeek(first, start))
        assertEquals(start.minusWeeks(1), WeeklyCalendarWidget.displayedWeek(other, start))
        selectWeek(first, "not a date")
        assertEquals(start.plusWeeks(1), WeeklyCalendarWidget.displayedWeek(first, start))
        selectWeek(first, TODAY_WEEK)
        assertNull(first[WeeklyCalendarWidget.ANCHOR_DATE_KEY])
        assertEquals(start, WeeklyCalendarWidget.displayedWeek(first, start))
        assertEquals(start.plusDays(4), WeeklyCalendarWidget.displayedWeek(first, start.plusDays(4)))
        assertEquals(start.minusWeeks(1), WeeklyCalendarWidget.displayedWeek(other, start.plusDays(4)))
    }

    @Test fun headerShowsTheMonthsOfBothEndsOfTheWeekAndMalformedDatesFallBack() {
        assertEquals("12월–1월", weekMonthLabel(start))
        assertEquals("12월–1월", weekMonthLabel(start.plusDays(3)))
        assertEquals("1월", weekMonthLabel(start.plusDays(4)))
        val malformed = mutablePreferencesOf(WeeklyCalendarWidget.ANCHOR_DATE_KEY to "2027-02-29")
        assertEquals(start, WeeklyCalendarWidget.displayedWeek(malformed, start))
    }

    @Test fun generatedRotationIncludesBothRestDaysAcrossNewYearAndStopsAtEnd() {
        val series = buildShiftTasks(start, listOf("주간", "야간", "비번", "휴무"),
            start, start.plusDays(7), emptyMap(), emptyMap())
        val actual = (-1L..8L).map { offset ->
            val day = start.plusDays(offset)
            weeklyWidgetTasks(series, day, showRotation = true).singleOrNull()?.widgetShiftKind(day)
        }
        assertEquals(listOf(null, "주", "야", "비", "휴", "주", "야", "비", "휴", null), actual)
    }

    @Test fun dateOverridesAcceptShortAndFullLabelsAndPreserveLegacyNotes() {
        val row = task("주간 (전병가)").copy(repeatRule = "DAILY", dayShifts = mapOf(
            start.toString() to "야간", start.plusDays(1).toString() to "휴",
            start.plusDays(2).toString() to "알 수 없음"
        ))
        assertEquals("야", row.widgetShiftKind(start))
        assertEquals("야간 (전병가)", row.widgetShiftTitle(requireNotNull(row.widgetShiftKind(start))))
        assertEquals("휴", row.widgetShiftKind(start.plusDays(1)))
        assertEquals("주", row.widgetShiftKind(start.plusDays(2)))
        assertEquals("주", row.widgetShiftKind(start.plusDays(3)))
        assertEquals("주간 (전병가)", row.title)
    }

    @Test fun skippedCancelledAndCompletedOccurrencesStayOutOfTheWeeklyGrid() {
        val duty = task("당직").copy(repeatRule = "DAILY",
            exceptions = listOf(start.toString()),
            completedDates = listOf(abandonedKey(start.plusDays(1)), start.plusDays(2).toString()))
        assertNull(duty.widgetShiftKind(start))
        assertNull(duty.widgetShiftKind(start.plusDays(1)))
        for (offset in 0L..2L) assertTrue(weeklyWidgetTasks(listOf(duty), start.plusDays(offset), false).isEmpty())
        assertEquals("당직", weeklyWidgetTasks(listOf(duty), start.plusDays(3), false).single().widgetShiftKind(start.plusDays(3)))
    }

    @Test fun busyDayKeepsTheShiftAndFirstTwoTasksWithoutPromotingSubtasks() {
        val plain = listOf(task("운동"), task("독서"), task("야간").copy(parentId = "운동"))
        val duty = task("일근")
        assertEquals(listOf(duty, plain[0], plain[1]), weeklyWidgetTasks(plain + duty, start, showRotation = false))
        assertNull(plain.last().widgetShiftKind(start))
        assertNull(task("주").copy(dueDate = null).widgetShiftKind(start))
        assertNull(task("휴무일 계획").widgetShiftKind(start))
        assertNull(duty.widgetShiftKind(start.plusDays(1)))
    }

    @Test fun rotationWinsTheOnlyReminderChipAndSurvivesWeeklyOverflowAheadOfOtherDuties() {
        val duty = task("당직")
        val regular = task("일근")
        val rows = listOf(task("산책"), duty, regular, task("독서"), duty.copy(id = "late"))
        for ((label, code) in listOf("주간" to "주", "야간" to "야", "비번" to "비", "휴무" to "휴")) {
            val switched = regular.copy(id = "rotation", repeatRule = "DAILY",
                dayShifts = mapOf(start.toString() to label))
            val busy = rows + switched
            assertEquals(code, reminderShiftKind(busy, start))
            assertEquals(listOf(switched, duty, regular), weeklyWidgetTasks(busy, start, showRotation = true))
            assertEquals(listOf(duty, regular, rows.last()), weeklyWidgetTasks(busy, start, showRotation = false))
            assertEquals("당직", reminderShiftKind(rows + switched.copy(exceptions = listOf(start.toString())), start))
        }
    }

    @Test fun hidingRotationFreesAllThreeWeeklySlotsWithoutDroppingOrdinaryTasksAndChildren() {
        val plans = listOf(task("휴무일 준비"), task("야간").copy(parentId = "work"), task("산책"))
        for (label in listOf("주", "야간", "비번", "휴")) {
            val shift = task(label).copy(id = "work")
            val rows = plans + shift
            assertEquals(plans, weeklyWidgetTasks(rows, start, showRotation = false))
            assertEquals(listOf(shift) + plans.take(2), weeklyWidgetTasks(rows, start, showRotation = true))
            assertEquals(plans + shift, rows)
        }
    }

    @Test fun changingOneOccurrenceAffectsOnlyThatDatesReminderRowsAndChip() {
        val tomorrow = start.plusDays(1)
        val day = task("주간").copy(repeatRule = "DAILY", dayShifts = mapOf(tomorrow.toString() to "일근"))
        val duty = task("당직").copy(repeatRule = "DAILY", dayShifts = mapOf(tomorrow.toString() to "휴무"))
        val tasks = listOf(day, duty)
        val now = widgetTasksOnDay(tasks, start, showRotation = false, showCompleted = true)
        val next = widgetTasksOnDay(tasks, tomorrow, showRotation = false, showCompleted = true)
        assertEquals(listOf(duty), now)
        assertEquals("당직", reminderShiftKind(now, start))
        assertEquals(listOf(day), next)
        assertEquals("일근", reminderShiftKind(next, tomorrow))
        assertEquals("휴", reminderShiftKind(widgetTasksOnDay(tasks, tomorrow, true, true), tomorrow))
    }

    @Test fun rotationOptInStillRespectsReminderFiltersAndPerDayCompletion() {
        val settings = ReminderSettings(lists = setOf("work"), tags = setOf("team"), minPriority = 2, showCompleted = false)
        val shift = task("야간").copy(listId = "work", tagIds = listOf("team"), priority = 2,
            repeatRule = "DAILY", completedDates = listOf(start.toString()))
        val tasks = listOf(shift, shift.copy(listId = "other"), shift.copy(tagIds = emptyList()), shift.copy(priority = 1))
        val filtered = tasks.filter(settings::accepts)
        val next = start.plusDays(1)
        assertTrue(widgetTasksOnDay(filtered, start, true, settings.showCompleted).isEmpty())
        assertTrue(widgetTasksOnDay(filtered, start, true, showCompleted = true).single().isCompleted)
        val hidden = widgetTasksOnDay(filtered, next, false, settings.showCompleted)
        assertTrue(hidden.isEmpty())
        assertNull(reminderShiftKind(hidden, next))
        val shown = widgetTasksOnDay(filtered, next, true, settings.showCompleted)
        assertEquals(listOf(shift), shown)
        assertEquals("야", reminderShiftKind(shown, next))
    }

    @Test fun allSixShiftTintsAreDistinctAndFollowTheWidgetsOwnSurface() {
        val codes = listOf("주", "야", "비", "휴", "일근", "당직")
        for (dark in listOf(false, true)) {
            val defaults = codes.map { requireNotNull(workShiftDefault(it, dark)) }
            assertEquals(codes.size, defaults.distinct().size)
            assertFalse(defaults.any { it.alpha < 1f })
            for (skin in StyleSkin.entries) {
                val palette = WidgetPalette.resolve(if (dark) "black" else "white", skin, !dark, TickBlue)
                for ((index, kind) in codes.withIndex()) {
                    val tint = palette.shiftTint(kind)
                    assertEquals(defaults[index], tint)
                    val fill = tint.copy(alpha = .24f).compositeOver(palette.background)
                    val ink = tint.readableOn(fill, 4.6f)
                    val high = maxOf(ink.luminance(), fill.luminance())
                    val low = minOf(ink.luminance(), fill.luminance())
                    assertTrue("$skin / $kind on dark=$dark", (high + .05f) / (low + .05f) >= 4.5f)
                }
            }
        }
        assertNull(workShiftColor("점심", false))
    }

    @Test fun savedSwatchOverridesLightAndDarkDefaultsForBothLongAndShortNames() {
        val original = LeavePrefs.shiftColors["야"]
        val custom = 0xFF246E71.toInt()
        try {
            LeavePrefs.updateShiftColor("야", custom)
            for (dark in listOf(false, true)) {
                val palette = WidgetPalette.resolve("app", StyleSkin.PEACH, dark, TickBlue)
                assertEquals(Color(custom), palette.shiftTint("야"))
                assertEquals(Color(custom), workShiftColor("야간", dark))
            }
        } finally {
            LeavePrefs.updateShiftColor("야", original)
        }
        assertEquals(original, LeavePrefs.shiftColors["야"])
    }
}
