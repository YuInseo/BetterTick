package com.bettertick.data.repository

import com.bettertick.data.model.Task
import com.bettertick.data.model.TaskMemo
import com.bettertick.data.model.withLeaveToggled
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardShiftTest {
    private val day = LocalDate.of(2026, 12, 28)
    private val key = day.toString()
    private val other = day.plusDays(1).toString()
    private val single = Task(
        id = "shift", title = "야간", durationMinutes = 900,
        dueDate = Timestamp(Date.from(day.atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant()))
    )
    private val series = single.copy(
        repeatRule = "DAILY", dayShifts = mapOf(other to "주"),
        leaves = mapOf(key to "전병가", other to "연차", "legacy" to "휴가")
    )
    private val child = single.copy(
        id = "child", parentId = series.id, title = "수면", repeatRule = "DAILY",
        notes = "공통", memos = listOf(TaskMemo(text = "공통"), TaskMemo(day = other, text = "다른 날")),
        dayNotes = mapOf(other to "기록"), leaves = mapOf(other to "연차"), completedDates = listOf(other)
    )

    @Test fun editsOnlyPatchTheSelectedDateEvenWhenTheDraftLostOtherFields() {
        val saved = series.copy(notes = "공통 메모", durationMinutes = 900)
        val draft = saved.copy(
            dayShifts = mapOf(key to "비"), leaves = mapOf(key to "후반차"),
            dueDate = null, durationMinutes = 0, notes = ""
        )
        assertEquals(mapOf("dayShifts.$key" to "비", "leaves.$key" to "후반차"),
            dashboardShiftFields(saved, draft, day))
        assertTrue(dashboardShiftFields(saved, saved.copy(notes = "다른 메모"), day).isEmpty())
    }

    @Test fun clearDeletesOnlyTheTargetKeysButBlankOverridesSuppressLegacyTitles() {
        val before = series.copy(dayShifts = series.dayShifts + (key to "주"))
        val cleared = before.copy(dayShifts = emptyMap(), leaves = emptyMap())
        val fields = dashboardShiftFields(before, cleared, day)
        assertEquals(setOf("dayShifts.$key", "leaves.$key"), fields.keys)
        assertEquals(FieldValue.delete(), fields["dayShifts.$key"])
        assertEquals(FieldValue.delete(), fields["leaves.$key"])
        val legacy = series.copy(title = "야간 (병가)", leaves = emptyMap())
        assertEquals(mapOf("leaves.$key" to ""),
            dashboardShiftFields(legacy, legacy.copy(leaves = mapOf(key to "")), day))
    }

    @Test fun legacyOneOffCanMigrateItsSuffixWithoutRenamingASeries() {
        val before = single.copy(title = "야간（병가）")
        assertEquals(mapOf("title" to "야간", "leaves.$key" to "전반차"),
            dashboardShiftFields(before, before.withLeaveToggled(day, "전반차"), day))
        assertEquals(mapOf("title" to "야간"),
            dashboardShiftFields(before, before.withLeaveToggled(day, "병가"), day))
        assertThrows(IllegalStateException::class.java) {
            dashboardShiftFields(series, series.copy(title = "휴무"), day)
        }
    }

    @Test fun invalidTargetsAndStaleSchedulesCannotMutateTheSelectedShift() {
        val skipped = series.copy(exceptions = listOf(key))
        assertThrows(IllegalStateException::class.java) { dashboardShiftFields(skipped, skipped, day) }
        assertThrows(IllegalStateException::class.java) { dashboardShiftFields(single, single, day.plusDays(1)) }
        assertThrows(IllegalStateException::class.java) { dashboardShiftFields(series, series.copy(id = "other"), day) }
        assertFalse(skipped.matchesDashboardShift(series, day))
        assertFalse(series.copy(completedDates = listOf("x:$key")).matchesDashboardShift(series, day))
        val child = series.copy(parentId = "parent")
        assertThrows(IllegalStateException::class.java) { dashboardShiftFields(child, child, day) }
        assertFalse(series.copy(repeatRule = null).matchesDashboardShift(series, day))
        assertFalse(series.copy(leaves = mapOf(key to "병가")).matchesDashboardShift(series, day))
        assertTrue(series.copy(notes = "메모", leaves = series.leaves - other).matchesDashboardShift(series, day))
    }

    @Test fun switchingOneOffKindsPreservesAnnotationsAndCannotRewriteThem() {
        for (suffix in listOf(" (병가)", "（후반차）", " (인수인계)", " (병가 기록)")) {
            val saved = single.copy(title = "야간$suffix")
            assertEquals(mapOf("title" to "주간$suffix"),
                dashboardShiftFields(saved, saved.copy(title = "주간$suffix"), day))
            assertThrows(IllegalStateException::class.java) {
                dashboardShiftFields(saved, saved.copy(title = "주간 (추가)"), day)
            }
        }
        val annotated = single.copy(title = "야간 (병가 기록)")
        assertThrows(IllegalStateException::class.java) { dashboardShiftFields(annotated, single, day) }
    }

    @Test fun skippingRemovesOnlyTheTargetDebitWithoutTouchingSharedOrOtherDayNotes() {
        val before = series.copy(notes = "공통", dayNotes = mapOf(other to "다음 날"),
            memos = listOf(TaskMemo(text = "공통 메모"), TaskMemo(day = other, text = "기록")))
        val fields = dashboardSkipFields(before, day)
        assertEquals(setOf("exceptions", "leaves.$key"), fields.keys)
        assertEquals(FieldValue.delete(), fields["leaves.$key"])
        assertEquals(setOf("exceptions"), dashboardSkipFields(before.copy(leaves = emptyMap()), day).keys)
        assertFalse(before.copy(dayNotes = mapOf(key to "보존")).canRemoveDashboardShift(day))
        assertFalse(before.copy(memos = listOf(TaskMemo(day = key, text = "보존"))).canRemoveDashboardShift(day))
        assertFalse(before.copy(parentId = "parent").canRemoveDashboardShift(day))
        assertThrows(IllegalStateException::class.java) { dashboardSkipFields(single, day) }
    }

    @Test fun oneOffDeletionProtectsLinkedContentAndRecordsFromOtherDates() {
        assertTrue(single.copy(title = "야간 (병가)").canRemoveDashboardShift(day))
        assertTrue(single.copy(leaves = mapOf(key to "전반차")).canRemoveDashboardShift(day))
        listOf(
            single.copy(parentId = "parent"), single.copy(notes = "기록"),
            single.copy(memos = listOf(TaskMemo(pageId = "page"))),
            single.copy(attachments = listOf("photo")), single.copy(dayNotes = mapOf(key to "기록")),
            single.copy(notionUrl = "linked"), single.copy(title = "야간 (인수인계)"),
            single.copy(dayShifts = mapOf(other to "주")), single.copy(leaves = mapOf(other to "병가")),
            single.copy(completedDates = listOf(other)), single.copy(isCompleted = true),
            single.copy(title = "운동")
        ).forEach { assertFalse(it.canRemoveDashboardShift(day)) }
    }

    @Test fun descendantsAreCollectedByLevelIncludingAlreadySkippedSiblings() = runBlocking {
        val skipped = child.copy(id = "skipped", exceptions = listOf(key))
        val grandchild = child.copy(id = "grandchild", parentId = child.id)
        val rows = listOf(child, skipped, grandchild)
        val queries = mutableListOf<List<String>>()
        val result = dashboardDescendants(series, day) { parents, limit ->
            queries += parents
            rows.filter { it.parentId in parents }.take(limit)
        }
        assertEquals(rows, result)
        assertEquals(listOf(listOf("shift"), listOf("child", "skipped"), listOf("grandchild")), queries)
        assertTrue(child.canSkipDashboardChild(day))
        assertFalse(child.canSkipDashboardChild(day.plusDays(1)))
        assertTrue(skipped.matchesDashboardChild(skipped, day))
        assertFalse(skipped.matchesDashboardChild(child, day))
    }

    @Test fun childHistoryOrAChangedLinkPreventsTheEntireSkip() {
        val unsafe = listOf(
            child.copy(repeatRule = null), child.copy(dueDate = null), child.copy(parentId = ""),
            child.copy(dayNotes = mapOf(key to "메모")), child.copy(memos = listOf(TaskMemo(day = key))),
            child.copy(completedDates = listOf(key)), child.copy(completedDates = listOf("x:$key")),
            child.copy(checkWholeSeries = true, completedDates = listOf(key)),
            child.copy(checkWholeSeries = true, isCompleted = true),
            child.copy(leaves = mapOf(key to "연차")), child.copy(dayShifts = mapOf(key to "주"))
        )
        unsafe.forEach {
            assertFalse(it.canSkipDashboardChild(day))
            assertFalse(it.matchesDashboardChild(child, day))
        }
        assertFalse(child.copy(parentId = "changed").matchesDashboardChild(child, day))
        assertFalse(child.copy(id = "replacement").matchesDashboardChild(child, day))
        assertFalse(child.copy(repeatRule = "WEEKDAYS").matchesDashboardChild(child, day))
        assertTrue(child.copy(notes = "변경된 공통 메모", leaves = emptyMap()).matchesDashboardChild(child, day))
    }

    @Test fun aSingleUnsafeGrandchildOrOneOffLinkBlocksRemoval() {
        fun blocked(root: Task, rows: List<Task>) {
            assertThrows(IllegalStateException::class.java) {
                runBlocking { dashboardDescendants(root, day) { parents, _ -> rows.filter { it.parentId in parents } } }
            }
        }
        val grandchild = child.copy(id = "grandchild", parentId = child.id)
        blocked(single, listOf(child))
        blocked(series, listOf(child.copy(repeatRule = null)))
        blocked(series, listOf(child, grandchild.copy(completedDates = listOf(key))))
        blocked(series, listOf(child.copy(exceptions = listOf(key)), grandchild))
        blocked(series, listOf(child, child))
    }

    @Test fun oversizedTreesAreRejectedBeforeAnyTruncatedResultCanBeApplied() {
        var calls = 0
        assertThrows(IllegalStateException::class.java) {
            runBlocking {
                dashboardDescendants(series, day) { _, limit ->
                    calls++
                    List(limit) { child.copy(id = "child-$it") }
                }
            }
        }
        assertEquals(1, calls)
    }
}
