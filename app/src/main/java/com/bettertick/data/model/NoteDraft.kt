package com.bettertick.data.model

/** A pending device edit. The base lets it replay against newer PC cells on reconnect. */
data class NoteDraft(
    val revision: String = "",
    val base: List<TaskMemo> = emptyList(),
    val draft: List<TaskMemo> = emptyList()
) {
    fun applyTo(task: Task): Task {
        val merged = mergeNoteBlocks(base, draft, task.noteBlocks())
        return task.copy(memos = merged, notes = merged.commonNoteText(),
            attachments = merged.noteAttachments(), dayNotes = emptyMap())
    }
}
