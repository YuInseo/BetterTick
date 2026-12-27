package com.bettertick.widget.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetCalendarLayoutTest {
    private fun reminder(height: Int, scale: Float, shifts: Boolean = true, week: Boolean = true) =
        ReminderLayout(height.toFloat(), scale, showWeek = week, showDetail = true,
            shifts = shifts, hasMarks = true, fitted = true, taskCount = 7)

    @Test fun minimumHeightStillFitsDatesShiftDividerAndAWholeCheckbox() {
        for (scale in listOf(.88f, 1f, 1.15f, 1.5f, 2f)) {
            val layout = reminder(110, scale)
            assertTrue(layout.short)
            assertEquals(32 + STACKED_DATE_HEIGHT + SHIFT_CHIP_HEIGHT + 1 + 2 * layout.dividerGap,
                layout.header)
            assertTrue(layout.available >= 28)
            assertTrue(layout.inlineTime)
            assertEquals(1, layout.rows)
        }
    }

    @Test fun mediumAndFullSizesPreserveWholeRowsWithAndWithoutRotation() {
        for (shifts in listOf(true, false)) {
            for (scale in listOf(.88f, 1f, 1.15f, 1.5f)) {
                for (height in listOf(190, 286)) {
                    val layout = reminder(height, scale, shifts)
                    assertTrue(layout.rows >= 2)
                    for (density in listOf(1f, 2.625f, 3.5f)) {
                        val extraPixels = (layout.rowHeight(density) * layout.rows - layout.available) * density
                        assertTrue(extraPixels >= -.001f && extraPixels <= layout.rows + .001f)
                    }
                }
            }
        }
        assertEquals(3, reminder(286, 1f).rows)
        assertFalse(reminder(190, 1f).inlineTime)
        assertTrue(reminder(190, 1.5f).inlineTime)
        assertEquals(reminder(190, 1f, week = false).header,
            reminder(190, 1f, shifts = false, week = false).header)
    }

    @Test fun weeklyGridRetainsTaskNamesBeforeTimesAndNeverLosesARowWhenEnlarged() {
        var previous = 0
        for (height in 110..300) {
            val grid = WeeklyGridLayout(height.toFloat())
            assertTrue(grid.rows in 1..3 && grid.rows >= previous)
            previous = grid.rows
            for (shown in 1..grid.rows) {
                val dates = 2 * grid.edge + 28 + grid.headerGap + grid.weekday + grid.date + 2 * grid.dividerGap + 1
                val chips = shown * 20 + (shown - 1) * 2 + 15 * grid.clockLines(shown)
                assertTrue("Height $height cannot fit $shown rows", dates + chips <= height)
            }
        }
        assertEquals(1, WeeklyGridLayout(110f).rows)
        assertEquals(3, WeeklyGridLayout(190f).rows)
        assertEquals(1, WeeklyGridLayout(190f).clockLines(3))
        assertEquals(3, WeeklyGridLayout(300f).clockLines(3))
    }
}
