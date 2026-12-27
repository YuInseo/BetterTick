package com.bettertick.data.model

import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskRecurrenceCountTest {
    private fun series(start: LocalDate, rule: String, cap: Int) = Task(
        dueDate = Timestamp(Date.from(start.atStartOfDay(ZoneId.systemDefault()).toInstant())),
        repeatRule = rule,
        repeatEnd = "COUNT:$cap"
    )

    @Test fun regularRulesMatchTheFirstCountedDatesRegardlessOfStartWeekday() {
        val monday = LocalDate.of(2026, 12, 14)
        val rules = listOf("DAILY", "WEEKLY:MONDAY", "WEEKLY:FRIDAY", "WEEKDAYS",
            "CUSTOM|ByDueDate|4|Day||")
        for (offset in 0L..6L) {
            val start = monday.plusDays(offset)
            val dates = (-1L..40L).map(start::plusDays)
            for (rule in rules) {
                for (cap in listOf(0, 1, 2, 5, 6, 9)) {
                    val task = series(start, rule, cap)
                    val unrestricted = task.copy(repeatEnd = null)
                    val expected = dates.filter(unrestricted::occursOn).take(cap)
                    assertEquals("start=$start rule=$rule cap=$cap", expected, dates.filter(task::occursOn))
                }
            }
        }
    }

    @Test fun skippingAnOccurrenceStillConsumesItsSlot() {
        val start = LocalDate.of(2026, 12, 14)
        val task = series(start, "DAILY", 2).copy(exceptions = listOf(start.toString()))
        assertFalse(task.occursOn(start))
        assertTrue(task.occursOn(start.plusDays(1)))
        assertFalse(task.occursOn(start.plusDays(2)))
    }

    @Test fun explicitDatesAndMonthlyRulesKeepTheirOriginalCountSemantics() {
        val start = LocalDate.of(2026, 12, 14)
        val first = start.plusDays(22)
        val second = start.plusDays(31)
        val explicit = series(start, "CUSTOM|ByDueDate|4|Day||$first,$second", 1)
        val monthly = series(start, "MONTHLY:3", 1)
        assertTrue(explicit.occursOn(first))
        assertFalse(explicit.occursOn(second))
        assertTrue(monthly.occursOn(LocalDate.of(2027, 1, 3)))
        assertFalse(monthly.occursOn(LocalDate.of(2027, 2, 3)))
    }
}
