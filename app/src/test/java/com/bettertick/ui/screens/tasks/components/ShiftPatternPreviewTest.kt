package com.bettertick.ui.screens.tasks.components

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class ShiftPatternPreviewTest {
    private val start = LocalDate.of(2027, 12, 31)
    private val pattern = listOf("주", "야", "", "당직")

    @Test fun stopsAtTheEarlierInclusiveBoundaryAcrossNewYear() {
        val boundary = start.plusDays(3)
        val preview = previewShiftPattern(start, pattern, start.plusMonths(1), boundary, setOf(start))
        assertEquals(boundary, preview.end)
        assertEquals(pattern, preview.days.map { it.kind })
        assertEquals(listOf(true, false, false, false), preview.days.map { it.existing })
        assertEquals(LocalDate.of(2028, 1, 3), preview.days.last().date)
        assertNull(preview.error)
        val oneDay = previewShiftPattern(start, pattern, start, boundary, emptySet())
        assertEquals(start, oneDay.end)
        assertEquals("주", oneDay.days.single().kind)
        assertNull(oneDay.error)
    }

    @Test fun noExpiryStillRespectsEmploymentAndManualDates() {
        val preview = previewShiftPattern(start, pattern, null, start.plusDays(2), setOf(start, start.plusDays(1)))
        assertEquals(3, preview.days.size)
        assertNotNull(preview.error)
        val future = previewShiftPattern(start, pattern, null, null, setOf(start), firstSlot = 1)
        assertNull(future.end)
        assertNull(future.error)
        assertEquals(14, future.days.size)
        assertEquals(listOf("야", "", "당직", "주"), future.days.take(4).map { it.kind })
    }

    @Test fun validatesAllCyclesEvenWhenTheFirstTwoWeeksAreEmpty() {
        val sparse = List(30) { "" } + "야"
        val occupied = setOf(start.plusDays(30))
        assertNotNull(previewShiftPattern(start, sparse, start.plusDays(60), null, occupied).error)
        assertNull(previewShiftPattern(start, sparse, start.plusDays(61), null, occupied).error)
    }

    @Test fun invalidDatesAndBlankPatternsCannotBeApplied() {
        val invalid = previewShiftPattern(start, pattern, start.minusDays(1), null, emptySet())
        assertTrue(invalid.days.isEmpty())
        assertNotNull(invalid.error)
        assertNotNull(previewShiftPattern(start, listOf(""), null, null, emptySet()).error)
        assertNotNull(previewShiftPattern(start, emptyList(), null, null, emptySet()).error)
    }
}
