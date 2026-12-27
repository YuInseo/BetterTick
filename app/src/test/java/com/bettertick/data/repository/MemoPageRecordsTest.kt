package com.bettertick.data.repository

import android.content.SharedPreferences
import com.bettertick.data.model.NoteBlockKind
import com.bettertick.data.model.TaskMemo
import com.google.firebase.Timestamp
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoPageRecordsTest {
    private val now = Timestamp(1_800_000_000L, 0)
    private val page = newMemoPage(database = false, now)

    @Test fun onlyExplicitSparsePagesAreAcceptedAndNeverEnterOrderedTaskQueries() {
        val database = newMemoPage(database = true, now)
        assertNotEquals(page.id, database.id)
        assertTrue(page.title.isEmpty() && page.memos.isEmpty())
        assertEquals(NoteBlockKind.DATABASE, database.memos.single().kind)
        for (row in listOf(page, database)) {
            val fields = row.memoPageFields()
            assertTrue(isMemoPageRecord(row.id, fields["id"], fields["listId"], false))
            assertEquals(setOf("id", "title", "listId", "memos", "createdAt", "updatedAt"), fields.keys)
            assertFalse(isMemoPageRecord(row.id, row.id, "inbox", false))
            assertFalse(isMemoPageRecord(row.id, null, MEMO_PAGE_LIST, false))
            assertFalse(isMemoPageRecord(row.id, row.id, MEMO_PAGE_LIST, true))
        }
        for (id in listOf("", "task", "memo-page-", "memo-page-invalid", "${page.id}/child")) {
            assertFalse(isMemoPageRecord(id, id, MEMO_PAGE_LIST, false))
        }
    }

    @Test fun editingRejectsDifferentOwnersTargetsOrExistingTasks() {
        requireMemoOwner("alice", "users/alice/tasks")
        for (owner in listOf("", "bob", "alice/tasks")) {
            assertThrows(IllegalStateException::class.java) { requireMemoOwner(owner, "users/alice/tasks") }
        }
        for (invalid in listOf(
            page.copy(id = newMemoPage(false, now).id), page.copy(listId = "ordinary"),
            page.copy(parentId = "parent"), page.copy(dueDate = now)
        )) {
            assertThrows(IllegalStateException::class.java) { page.memoTitlePatch(page, invalid, now) }
            assertThrows(IllegalStateException::class.java) { invalid.memoTitlePatch(page, page, now) }
        }
        assertThrows(IllegalStateException::class.java) {
            page.copy(isAbandoned = true).memoTitlePatch(page, page.copy(title = "편집"), now)
        }
    }

    @Test fun editorNeverReplacesFlagsOrBlocksWhenRenamingOrOverwritesAnUnseenTitle() {
        val renamed = page.copy(title = "자료", isPinned = true, memos = listOf(TaskMemo(text = "간단한 메모")))
        assertEquals(mapOf("title" to "자료", "updatedAt" to now), page.memoTitlePatch(page, renamed, now))
        assertTrue(renamed.memoTitlePatch(page, renamed, now).isEmpty())
        val remote = page.copy(title = "다른 기기에서 변경")
        assertTrue(remote.memoTitlePatch(page, page.copy(memos = renamed.memos), now).isEmpty())
        assertThrows(IllegalStateException::class.java) { remote.memoTitlePatch(page, renamed, now) }
        assertThrows(IllegalArgumentException::class.java) {
            page.memoTitlePatch(page, page.copy(title = "a".repeat(513)), now)
        }
        assertThrows(IllegalArgumentException::class.java) {
            page.memoTitlePatch(page, page.copy(memos = List(1001) { TaskMemo(id = it.toString()) }), now)
        }
    }

    @Test fun pinAndArchiveAreIndependentReversiblePatches() {
        assertEquals(mapOf("pinned" to true, "updatedAt" to now), memoPinPatch(true, now))
        assertEquals(mapOf("abandoned" to true, "abandonedAt" to now, "updatedAt" to now),
            memoArchivePatch(true, now))
        assertEquals(mapOf("abandoned" to false, "abandonedAt" to null, "updatedAt" to now),
            memoArchivePatch(false, now))
    }

    @Test fun offlineReopenMergesOtherDevicesBlocksAndOldAcknowledgementCannotClearNewEdit() {
        val preferences = memoryPreferences()
        val store = NoteDraftStore(preferences)
        val path = "users/alice/tasks/${page.id}"
        val other = "users/bob/tasks/${page.id}"
        val original = TaskMemo(id = "line", kind = NoteBlockKind.TEXT, text = "시작")
        val draft = original.copy(text = "초안")
        val updated = draft.copy(text = "최종")
        val link = TaskMemo(id = "link", kind = NoteBlockKind.PAGE, pageId = newMemoPage(false, now).id)
        store.save(path, listOf(original), listOf(draft))
        val oldRevision = store.drafts.value.getValue(path).revision
        store.save(other, emptyList(), listOf(original))
        store.save(path, listOf(draft), listOf(updated, link))
        store.acknowledge(path, oldRevision)

        val reopened = NoteDraftStore(preferences)
        val pending = reopened.drafts.value.getValue(path)
        val extra = TaskMemo(id = "image", kind = NoteBlockKind.IMAGE, attachment = "image|local|sample")
        val remote = page.copy(title = "다른 기기", isPinned = true, memos = listOf(original, extra))
        val merged = pending.applyTo(remote)
        assertEquals(setOf(updated, link, extra), merged.memos.toSet())
        assertEquals(listOf(extra.attachment), merged.attachments)
        assertTrue(merged.isPinned && merged.title == remote.title && merged.parentId.isEmpty())
        reopened.acknowledge(path, pending.revision)
        assertEquals(listOf(original), NoteDraftStore(preferences).drafts.value.getValue(other).draft)
        assertEquals(setOf(other), reopened.drafts.value.keys)
    }

    /** Only the Android persistence boundary is faked. Use the real JSON, merge and revision logic. */
    private fun memoryPreferences(): SharedPreferences {
        val values = mutableMapOf<String, String>()
        val loader = javaClass.classLoader
        val editor = Proxy.newProxyInstance(loader, arrayOf(SharedPreferences.Editor::class.java)) { self, method, args ->
            when (method.name) {
                "putString" -> { values[args[0] as String] = args[1] as String; self }
                "remove" -> { values.remove(args[0] as String); self }
                "commit" -> true
                else -> error(method.name)
            }
        }
        return Proxy.newProxyInstance(loader, arrayOf(SharedPreferences::class.java)) { _, method, _ ->
            when (method.name) {
                "getAll" -> values.toMap()
                "edit" -> editor
                else -> error(method.name)
            }
        } as SharedPreferences
    }
}
