package com.bettertick.ui.screens.tasks.components

import com.bettertick.data.model.NoteBlockKind
import com.bettertick.data.model.NoteGrid
import com.bettertick.data.model.NoteRecord
import com.bettertick.data.model.QuickTaskDraft
import com.bettertick.data.model.TaskMemo
import com.bettertick.ui.screens.tasks.QuickAddParser
import com.google.gson.Gson
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickTaskDraftTest {
    private val fresh = QuickTaskDraft(initialDate = "2032-02-29", recognitionDay = "2032-02-27",
        contextListId = "garden", kanbanColumn = "정리")
    private val gson = Gson()

    @Test fun contextualDefaultsAndFocusAreNotUserContent() {
        assertFalse(fresh.hasInput())
        assertFalse(fresh.copy(text = "  ", blocks = listOf(TaskMemo(kind = NoteBlockKind.TEXT))).hasInput())
        assertTrue(fresh.copy(blocks = listOf(TaskMemo(text = "씨앗"))).hasInput())
        assertTrue(fresh.copy(blocks = listOf(TaskMemo(kind = NoteBlockKind.TABLE))).hasInput())
        assertTrue(fresh.copy(dateTouched = true).hasInput())
        assertTrue(fresh.copy(reminders = emptyList()).hasInput())
        assertTrue(fresh.copy(manualListId = "").hasInput())
    }

    @Test fun preservesRawTokensRichBlocksOverridesAndExplicitlyEmptySelections() {
        val saved = fresh.copy(text = "  내일! 물 주기 #화분  ", blocks = listOf(
            TaskMemo(kind = NoteBlockKind.TODO, text = "**흙**", checked = true, indent = 1),
            TaskMemo(kind = NoteBlockKind.TABLE, grid = NoteGrid(rows = listOf(NoteRecord("sample")))),
            TaskMemo(kind = NoteBlockKind.TEXT)
        ), dateTouched = true, manualDate = "2032-03-03", manualTime = "09:05", duration = 80,
            repeat = "DAILY", repeatEnd = "2032-10-10", reminders = listOf(-5, 30), priority = 0,
            tagIds = listOf("plants"), manualListId = "", smartRecognition = false)
        for (draft in listOf(saved, saved.copy(manualDate = null, manualTime = null, reminders = emptyList()),
            saved.copy(reminders = null, priority = null, manualListId = null))) {
            val restored = gson.fromJson(gson.toJson(draft), QuickTaskDraft::class.java)
            assertEquals(draft, restored)
            assertEquals(draft, QuickAddEditorState(restored).snapshot(fresh))
        }
    }

    @Test fun relativeTokensKeepTheirOriginalReferenceDayAndCalendarFallback() {
        val state = QuickAddEditorState(fresh)
        val anchor = requireNotNull(state.recognitionDay)
        val initial = LocalDate.parse(requireNotNull(fresh.initialDate))
        assertEquals(LocalDate.of(2032, 2, 28), QuickAddParser.parse("내일 물 주기", anchor, initial).date)
        assertEquals(initial, QuickAddParser.parse("물 주기 15:00", anchor, initial).date)
    }
}
