package com.bettertick.data.repository

import com.bettertick.data.model.Task
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class OccurrenceUndoTest {
    private val date = LocalDate.of(2026, 12, 31)
    private val key = date.toString()
    private val other = date.minusDays(4).toString()
    private val original = Task("shift", "주간", repeatRule = "DAILY",
        leaves = mapOf(key to "전반차", other to "병가"))
    private val detached = original.copy(id = "one-off", repeatRule = null,
        leaves = mapOf(date.plusDays(1).toString() to "전반차"))
    private val after = original.copy(exceptions = listOf(key), leaves = mapOf(other to "병가"))

    @Test fun moveUndoPreservesUnrelatedSourceChangesButProtectsEditedCopies() {
        val change = listOf(OccurrenceChange(original, detached))
        fun can(source: Task?, copy: Task?) =
            canRestoreOccurrence(date, change, mapOf(original.id to source, detached.id to copy))
        assertTrue(can(after.copy(exceptions = listOf(key, other), notes = "새 메모"), detached))
        assertFalse(can(after, detached.copy(notes = "옮긴 뒤 편집")))
        assertFalse(can(after, detached.copy(isCompleted = true)))
        assertFalse(can(after, null))
        assertFalse(can(null, detached))
        assertFalse(can(after.copy(leaves = after.leaves + (key to "후반차")), detached))
        assertFalse(can(after.copy(repeatRule = "WEEKLY:THURSDAY"), detached))
    }

    @Test fun skipUndoOnlyConfirmsAnExistingExceptionOnTheSameSeries() {
        val change = listOf(OccurrenceChange(original))
        assertTrue(canRestoreOccurrence(date, change,
            mapOf(original.id to original.copy(exceptions = listOf(other, key)))))
        assertFalse(canRestoreOccurrence(date, change,
            mapOf(original.id to original.copy(exceptions = listOf(other)))))
        assertFalse(canRestoreOccurrence(date, change,
            mapOf(original.id to original.copy(exceptions = listOf(key), parentId = "different"))))
    }
}
