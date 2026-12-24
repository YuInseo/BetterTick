package com.bettertick.ui.screens.calendar.components

/** Count each row's contiguous deeper descendants in display order, in one reverse pass. */
internal fun descendantCounts(depths: IntArray): IntArray {
    val counts = IntArray(depths.size)
    for (row in depths.lastIndex downTo 0) {
        var next = row + 1
        while (next < depths.size && depths[next] > depths[row]) {
            next += counts[next] + 1
        }
        counts[row] = next - row - 1
    }
    return counts
}
