package com.bettertick.ui.screens.pages

import com.bettertick.data.model.Task
import com.bettertick.data.model.TaskMemo
import com.bettertick.data.repository.newMemoPage
import com.google.firebase.Timestamp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test

class MemoPagesTest {
    @Test fun searchKeepsPinsFirstAndExcludesArchivedPages() {
        val first = newMemoPage(false, Timestamp(1, 0)).copy(title = "My PLAN", isPinned = true)
        val second = newMemoPage(false, Timestamp(2, 0)).copy(memos = listOf(TaskMemo(text = "Travel plan")))
        val third = newMemoPage(false, Timestamp(3, 0)).copy(title = "plan", isAbandoned = true)
        val sample = listOf(third, second, first)
        assertEquals(listOf(first, second), findPages(sample, false, " Plan "))
        assertEquals(listOf(third), findPages(sample, true, ""))
        assertTrue(findPages(sample, false, "missing").isEmpty())
    }

    @Test fun linkedPagesReturnToOpenAncestorWithoutCycles() {
        val path = listOf("one", "two")
        assertEquals(listOf("one"), pageTrail(path, "one"))
        assertEquals(path + "three", pageTrail(path, "three"))
        assertEquals(path, pageTrail(path, "two"))
    }

    @Test fun slowWriteFollowedByRevertKeepsLatestEditAndSeparateChild() = runBlocking {
        withTimeout(5000) {
            val saves = mutableListOf<Pair<Task,Task>>()
            val started = CompletableDeferred<Unit>()
            val proceed = CompletableDeferred<Unit>()
            val writes = PageWrites(this) { old, new ->
                saves.add(old to new)
                started.complete(Unit)
                proceed.await()
            }
            val a = newMemoPage(false)
            val b = a.copy(title = "Title")
            val c = newMemoPage(false)
            val d = c.copy(title = "Child")
            writes.changed(a, b)
            val first = launch { assertTrue(writes.flush()) }
            started.await()
            writes.changed(b, a)
            writes.changed(c, d)
            proceed.complete(Unit)
            first.join()
            assertTrue(writes.pending.value.isEmpty())
            assertEquals(listOf(a to b, b to a, c to d), saves)
        }
    }

    @Test fun failedSavePreservesBlocksForManualRetry() = runBlocking {
        var fail = true
        val writes = PageWrites(this) { _, _ -> check(!fail) }
        val page = newMemoPage(false)
        val edit = page.copy(memos = listOf(TaskMemo(text = "draft")))
        writes.changed(page, edit)
        assertFalse(writes.flush())
        assertNotNull(writes.error.value)
        assertEquals(edit, writes.pending.value[page.id]?.after)
        fail = false
        assertTrue(writes.flush())
        assertTrue(writes.pending.value.isEmpty())
        assertNull(writes.error.value)
    }
}
