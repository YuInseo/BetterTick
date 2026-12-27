package com.bettertick.data.model

import java.util.UUID

/** Local editor snapshot. Preserve raw tokens and picked overrides separately from a submitted task. */
internal data class QuickTaskDraft(
    val id: String = UUID.randomUUID().toString(),
    val revision: String = "",
    val savedAt: Long = 0,
    val text: String = "",
    val blocks: List<TaskMemo> = emptyList(),
    val initialDate: String? = null,
    val recognitionDay: String = "",
    val smartRecognition: Boolean = true,
    val dateTouched: Boolean = false,
    val manualDate: String? = null,
    val manualTime: String? = null,
    val duration: Int = 60,
    val repeat: String? = null,
    val repeatEnd: String? = null,
    val reminders: List<Int>? = null,
    val priority: Int? = null,
    val tagIds: List<String> = emptyList(),
    val manualListId: String? = null,
    val contextListId: String = "",
    val kanbanColumn: String = ""
) {
    // Opening + and focusing the empty memo do not count as edits.
    fun hasInput() = text.isNotBlank() || blocks.savedNoteBlocks().isNotEmpty() ||
        dateTouched || reminders != null || priority != null || tagIds.isNotEmpty() || manualListId != null
}
