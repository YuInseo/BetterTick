package com.bettertick.ui.screens.calendar.components

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalendarScrollWorkTest {
    @Test fun visibleMonthMatchesWeightedReferenceThroughLongFling() {
        val start = LocalDate.of(2024, 12, 29)
        val weeks = List(108) { i -> List(7) { j -> start.plusDays((i * 7 + j).toLong()) } }
        val fast = VisibleMonthScores(weeks)
        for (frame in 0..1000) {
            val first = (frame / 10) % (weeks.size - 4)
            val position = frame % 10 * 10
            val reference = linkedMapOf<YearMonth, Long>()
            fast.clear()
            for (i in first..first + 4) {
                val pixels = when (i) {
                    first -> 100 - position
                    first + 4 -> position
                    else -> 100
                }
                fast.add(i, pixels)
                if (pixels > 0) for (date in weeks[i]) {
                    val month = YearMonth.from(date)
                    reference[month] = (reference[month] ?: 0) + pixels.toLong()
                }
            }
            assertEquals("frame $frame", reference.maxByOrNull { it.value }?.key, fast.dominantMonth())
        }
        fast.clear()
        fast.add(0, 0)
        fast.add(1000, 50)
        assertNull(fast.dominantMonth())
    }

    @Test fun descendantIndexPreservesContiguousRowsForNestAndCollapse() {
        val levels = intArrayOf(0, 1, 2, 2, 1, 0, 1, 0, 0, 1, 2, 3)
        assertArrayEquals(intArrayOf(4, 2, 0, 0, 0, 1, 0, 0, 3, 2, 1, 0), descendantCounts(levels))
        assertArrayEquals(IntArray(0), descendantCounts(IntArray(0)))
        val manyRoots = IntArray(10_000) { it % 5 }
        assertArrayEquals(IntArray(manyRoots.size) { 4 - it % 5 }, descendantCounts(manyRoots))
    }
}
