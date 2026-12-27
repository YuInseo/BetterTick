package com.bettertick.data.repository

import com.bettertick.data.model.NoteBlockKind
import com.bettertick.data.model.Task
import com.bettertick.data.model.TaskMemo
import com.bettertick.data.model.noteAttachments
import com.google.firebase.Timestamp
import java.util.UUID

// Existing owner rules allow these sparse documents. Never serialize a whole Task here:
// sortOrder (even zero) would include pages in the ordinary task, widget and reminder feeds.
internal const val MEMO_PAGE_LIST = "daydrift:memo-page:v1"
private const val PAGE_PREFIX = "memo-page-"
private val pageId = Regex("${PAGE_PREFIX}[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}")

internal fun isMemoPageId(id: String) = id.startsWith(PAGE_PREFIX) && pageId.matches(id)

internal fun isMemoPageRecord(id: String, storedId: Any?, listId: Any?, hasTaskFields: Boolean) =
    listId == MEMO_PAGE_LIST && storedId == id && isMemoPageId(id) && !hasTaskFields

internal fun requireMemoOwner(ownerId: String, path: String) {
    check(ownerId.isNotBlank() && '/' !in ownerId && path == "users/$ownerId/tasks") {
        "계정이 바뀌었어요. 페이지를 다시 열어 주세요."
    }
}

internal fun newMemoPage(database: Boolean, now: Timestamp = Timestamp.now()) = Task(
    id = PAGE_PREFIX + UUID.randomUUID(),
    listId = MEMO_PAGE_LIST,
    title = if (database) "데이터베이스" else "",
    memos = if (database) listOf(TaskMemo(kind = NoteBlockKind.DATABASE)) else emptyList(),
    createdAt = now,
    updatedAt = now
)

internal fun Task.requireMemoPage(expectedId: String = id) {
    check(isMemoPageRecord(expectedId, id, listId, dueDate != null || parentId.isNotEmpty())) {
        "메모 페이지를 다시 확인해 주세요."
    }
}

internal fun Task.memoPageFields(): Map<String, Any> {
    requireMemoPage()
    return mapOf(
        "id" to id, "listId" to listId, "title" to title, "memos" to memos,
        "createdAt" to createdAt, "updatedAt" to updatedAt
    )
}

/** Block changes are replayed by NoteDraftStore, never queued as a stale array update. */
internal fun Task.memoTitlePatch(before: Task, after: Task, now: Timestamp): Map<String, Any> {
    requireMemoPage()
    before.requireMemoPage(id)
    after.requireMemoPage(id)
    check(!isAbandoned && !before.isAbandoned) { "보관한 페이지를 복원한 뒤 편집해 주세요." }
    require(after.title.length <= 512) { "페이지 제목은 512자까지 입력할 수 있어요." }
    require(after.memos.size <= 1000 && after.memos.noteAttachments().size <= 100) {
        "한 페이지에는 블록 1,000개, 첨부 파일 100개까지 저장할 수 있어요."
    }
    if (before.title == after.title || title == after.title) return emptyMap()
    check(title == before.title) { "다른 곳에서 페이지 제목이 바뀌었어요. 다시 확인해 주세요." }
    return mapOf("title" to after.title, "updatedAt" to now)
}

internal fun memoPinPatch(pinned: Boolean, now: Timestamp) =
    mapOf("pinned" to pinned, "updatedAt" to now)

internal fun memoArchivePatch(archived: Boolean, now: Timestamp) = mapOf(
    "abandoned" to archived, "abandonedAt" to now.takeIf { archived }, "updatedAt" to now
)
