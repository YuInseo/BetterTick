package com.bettertick.ui.screens.tasks.components

import java.time.LocalDate

internal data class ShiftPreviewDay(val date: LocalDate, val kind: String, val existing: Boolean)

internal data class ShiftPatternPreview(
    val end: LocalDate?,
    val days: List<ShiftPreviewDay>,
    val error: String?
)

/** Keep the original cadence when a manual shift takes precedence or a slot is empty. */
internal fun previewShiftPattern(
    from: LocalDate,
    pattern: List<String>,
    requestedEnd: LocalDate?,
    workplaceEnd: LocalDate?,
    existingDays: Set<LocalDate>,
    firstSlot: Int = 0
): ShiftPatternPreview {
    val end = listOfNotNull(requestedEnd, workplaceEnd).minOrNull()
    if (end != null && end < from) {
        return ShiftPatternPreview(end, emptyList(), "종료일은 시작일과 같거나 더 늦어야 해요.")
    }
    if (pattern.all { it.isBlank() }) {
        return ShiftPatternPreview(end, emptyList(), "근무 종류를 한 칸 이상 선택해 주세요.")
    }

    fun kind(offset: Int) = pattern[(firstSlot + offset) % pattern.size]
    val days = (0 until 14).mapNotNull { offset ->
        val date = from.plusDays(offset.toLong())
        if (end != null && date > end) null else ShiftPreviewDay(date, kind(offset), date in existingDays)
    }
    // A long pattern may first produce a new shift beyond the two-week preview.
    // Check only occupied slots, stepping over existing dates one cycle at a time.
    val hasNewDay = end == null || pattern.indices.any { offset ->
        if (kind(offset).isBlank()) return@any false
        var day = from.plusDays(offset.toLong())
        while (day <= end && day in existingDays) day = day.plusDays(pattern.size.toLong())
        day <= end
    }
    return ShiftPatternPreview(end, days, if (hasNewDay) null else "선택한 기간에 새로 등록할 근무가 없어요.")
}
