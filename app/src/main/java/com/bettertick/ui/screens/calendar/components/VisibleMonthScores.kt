package com.bettertick.ui.screens.calendar.components

import java.time.LocalDate
import java.time.YearMonth

/** Precomputed day counts per week; one reusable score buffer for a calendar's scroll observer. */
internal class VisibleMonthScores(weeks: List<List<LocalDate>>) {
    private val months = weeks.asSequence().flatten().map { YearMonth.from(it) }.distinct().sorted().toList()
    private val countsByWeek: List<List<MonthCount>> = weeks.map { days ->
        days.groupingBy { YearMonth.from(it) }.eachCount().map { (month, count) ->
            MonthCount(months.binarySearch(month), count)
        }
    }
    private val scores = LongArray(months.size)
    private var firstTouched = months.size
    private var lastTouched = -1

    fun clear() {
        if (firstTouched <= lastTouched) scores.fill(0L, firstTouched, lastTouched + 1)
        firstTouched = months.size
        lastTouched = -1
    }

    fun add(weekIndex: Int, pixels: Int) {
        if (pixels <= 0 || weekIndex !in countsByWeek.indices) return
        val counts = countsByWeek[weekIndex]
        for (i in counts.indices) {
            val (monthIndex, count) = counts[i]
            scores[monthIndex] += pixels.toLong() * count
            firstTouched = minOf(firstTouched, monthIndex)
            lastTouched = maxOf(lastTouched, monthIndex)
        }
    }

    fun dominantMonth(): YearMonth? {
        var best = -1
        var bestScore = 0L
        for (i in firstTouched..lastTouched) {
            // On equal coverage, keep the first (earlier) visible month.
            if (scores[i] > bestScore) {
                best = i
                bestScore = scores[i]
            }
        }
        return months.getOrNull(best)
    }

    private data class MonthCount(val monthIndex: Int, val days: Int)
}
