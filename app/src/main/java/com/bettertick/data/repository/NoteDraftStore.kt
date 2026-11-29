package com.bettertick.data.repository

import android.content.SharedPreferences
import com.bettertick.data.model.NoteDraft
import com.bettertick.data.model.TaskMemo
import com.bettertick.data.model.mergeNoteBlocks
import com.google.gson.Gson
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Keys are full owner-scoped document paths; one compact draft is kept per task. */
internal class NoteDraftStore(private val prefs: SharedPreferences) {
    private val gson = Gson()
    private val entries = MutableStateFlow(prefs.all.mapNotNull { (path, json) ->
        (json as? String)?.let { path to gson.fromJson(it, NoteDraft::class.java) }
    }.toMap())
    val drafts = entries.asStateFlow()

    @Synchronized
    fun save(path: String, base: List<TaskMemo>, draft: List<TaskMemo>) {
        val previous = entries.value[path]
        val next = NoteDraft(UUID.randomUUID().toString(), previous?.base ?: base,
            if (previous == null) draft else mergeNoteBlocks(base, draft, previous.draft))
        check(prefs.edit().putString(path, gson.toJson(next)).commit()) { "노트 편집을 기기에 저장하지 못했습니다." }
        entries.value = entries.value + (path to next)
    }

    @Synchronized
    fun acknowledge(path: String, revision: String) {
        if (entries.value[path]?.revision != revision) return
        if (prefs.edit().remove(path).commit()) entries.value = entries.value - path
    }
}
