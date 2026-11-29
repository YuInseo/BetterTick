package com.bettertick.ui.screens.tasks.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bettertick.data.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch

/** Open the owner's cache listener only while a cross-page reference is being used. */
internal class NoteWorkspace(val excluded: Set<String>, val observe: () -> Flow<List<Task>>)

@Composable
internal fun sourcePages(workspace: NoteWorkspace?, enabled: Boolean): List<Task> {
    if (workspace == null || !enabled) return emptyList()
    val flow = remember(workspace) { workspace.observe().catch { emit(emptyList()) } }
    val tasks by flow.collectAsState(initial = emptyList())
    return remember(tasks, workspace) { tasks.filterNot { it.id in workspace.excluded } }
}

@Composable
internal fun PageSourceList(pages: List<Task>, kind: String, pick: (Task, TaskMemo) -> Unit) {
    var query by remember { mutableStateOf("") }
    val sources = remember(pages, kind, query) {
        pages.flatMap { page -> page.memos.filter { memo ->
            memo.kind == kind && memo.day.isBlank() && memo.sourceId.isBlank() &&
                (page.title.contains(query, true) || memo.text.contains(query, true))
        }.map { page to it } }
    }
    Column {
        OutlinedTextField(query, { query = it }, label = { Text("원본 검색") }, singleLine = true)
        if (sources.isEmpty()) Text("연결할 원본이 없어요.")
        LazyColumn(Modifier.heightIn(max = 250.dp)) {
            items(sources) { (page, memo) ->
                TextButton({ pick(page, memo) }) { Text(page.title.ifBlank { "제목 없음" } + " › " + memo.text.ifBlank { "제목 없음" }) }
            }
        }
    }
}
