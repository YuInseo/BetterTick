package com.bettertick.data.model

import org.junit.Assert.*
import org.junit.Test

class NoteDataTest {
    private val columns = listOf(NoteProperty("n", "물고기"), NoteProperty("h", "서식지", "select"), NoteProperty("v", "수량", "number"))
    private val grid = NoteGrid(columns, listOf(
        NoteRecord("a", mapOf("n" to "배스", "h" to "강", "v" to "10"), "관찰 기록"),
        NoteRecord("b", mapOf("n" to "잉어", "h" to "강", "v" to "2")),
        NoteRecord("c", mapOf("n" to "고등어", "h" to "바다", "v" to "3"))
    ))

    @Test fun sortFilterAndChartsUseStablePropertyKeys() {
        val view = NoteView(sort = "v", filter = "h", match = "강")
        assertEquals(listOf("b","a"), grid.records(view).map { it.id })
        assertEquals(listOf("a"), grid.records(view, "관찰").map { it.id })
        assertEquals(mapOf("강" to 12.0), grid.chartValues(grid.records(view), "h", "v"))
        assertEquals(mapOf("강" to 2.0, "바다" to 1.0), grid.chartValues(grid.rows, "h", ""))
        val changed = grid.put(grid.rows.first().copy(values = grid.rows.first().values + ("v" to "-5")))
        assertEquals(-3.0, changed.chartValues(changed.rows, "h", "v")["강"]!!, 0.0)
        assertTrue(changed.removeColumn("h").rows.all { "h" !in it.values })
    }

    @Test fun concurrentEditsPreserveCellsViewsAndRemoteDeletion() {
        val base = TaskMemo(id = "fish", kind = "database", grid = grid)
        val local = base.copy(grid = grid.put(grid.rows[0].copy(values = grid.rows[0].values + ("n" to "배스 (bass)"))))
        val changed = grid.rows[0].copy(values = grid.rows[0].values + ("v" to "12"))
        val remote = base.copy(view = NoteView(chart = "donut"), grid = grid.copy(rows = listOf(changed, grid.rows[2])))
        val result = mergeNoteBlocks(listOf(base), listOf(local), listOf(remote)).single()
        assertEquals("donut", result.view?.chart)
        assertEquals(listOf("a", "c"), result.grid!!.rows.map { it.id })
        assertEquals("12", result.grid.rows[0].values["v"])
        assertEquals("배스 (bass)", result.grid.rows[0].values["n"])
        assertTrue(mergeNoteBlocks(listOf(base), listOf(local), emptyList()).isEmpty())
    }

    @Test fun legacyAndNewBlocksSurviveTheSameSaveAndReopenPath() {
        val data = TaskMemo(kind = NoteBlockKind.DATABASE, text = "강 물고기", grid = grid)
        val chart = TaskMemo(kind = NoteBlockKind.CHART, sourceId = data.id, view = NoteView(group = "h", metric = "v"))
        val table = TaskMemo(kind = NoteBlockKind.TABLE, day = "2026-11-29")
        val blocks = listOf(TaskMemo(kind = "text", text = "설명"), data, chart, table)
        val saved = Task(memos = blocks.savedNoteBlocks(), notes = blocks.commonNoteText())
        assertEquals(blocks, saved.noteBlocks())
        assertTrue(saved.notes.contains("배스 | 강 | 10"))
        assertEquals("기존 메모", Task(notes = "기존 메모").noteBlocks().single().text)
    }
}
