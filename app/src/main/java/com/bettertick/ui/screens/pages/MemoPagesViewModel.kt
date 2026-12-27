package com.bettertick.ui.screens.pages

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bettertick.data.model.Task
import com.bettertick.data.repository.TaskRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@HiltViewModel
internal class MemoPagesViewModel @Inject constructor(val repository: TaskRepository) : ViewModel() {
    private var editor: PageWrites? = null

    fun writes(owner: String): PageWrites = editor ?: PageWrites(viewModelScope) { before, after ->
        repository.saveMemoPage(owner, before, after)
    }.also { editor = it }

    override fun onCleared() {
        editor?.persistRemaining()
    }
}

internal data class PageEdit(val before: Task, val after: Task)

/** Confined to Main. Key edits by id so that typing on a child can't cancel its parent's save. */
internal class PageWrites(
    private val scope: CoroutineScope,
    private val save: suspend (Task, Task) -> Unit
) {
    private val edits = MutableStateFlow<Map<String, PageEdit>>(emptyMap())
    val pending = edits.asStateFlow()
    private val failed = MutableStateFlow<String?>(null)
    val error = failed.asStateFlow()
    private var timer: Job? = null
    private val writes = Mutex()

    fun changed(previous: Task, latest: Task) {
        require(previous.id == latest.id)
        if (previous.title == latest.title && previous.memos == latest.memos) return
        val base = edits.value[latest.id]?.before ?: previous
        edits.value = edits.value + (latest.id to PageEdit(base, latest))
        timer?.cancel()
        timer = scope.launch { delay(900); flush() }
    }

    /** A write already in flight finishes even if the owning navigation entry is popped.
     * Rebase any keystrokes received while waiting for its local-cache acknowledgement. */
    suspend fun flush(): Boolean = withContext(NonCancellable) {
        writes.withLock {
            try {
                while (edits.value.isNotEmpty()) {
                    val (id, change) = edits.value.entries.first()
                    save(change.before, change.after)
                    val latest = edits.value.getValue(id)
                    edits.value = if (latest === change) edits.value - id
                        else edits.value + (id to latest.copy(before = change.after))
                }
                failed.value = null
                true
            } catch (error: Exception) {
                failed.value = if (error is IllegalArgumentException || error is IllegalStateException)
                    error.message?.takeIf { it.isNotEmpty() && it.first() in '가'..'힣' } else null
                if (failed.value == null) failed.value = "기기에 저장하지 못했어요. 다시 시도해 주세요."
                false
            }
        }
    }

    fun persistRemaining() {
        if (edits.value.isNotEmpty()) scope.launch(start = CoroutineStart.UNDISPATCHED) { flush() }
    }
}

internal fun pageTrail(path: List<String>, id: String): List<String> {
    val at = path.indexOf(id)
    return if (at < 0) path + id else path.take(at + 1)
}

internal fun findPages(pages: List<Task>, archived: Boolean, query: String): List<Task> {
    val filter = query.trim()
    return pages.asSequence().filter { it.isAbandoned == archived }.filter { page ->
        filter.isEmpty() || page.title.contains(filter, ignoreCase = true) ||
            page.memos.any { it.text.contains(filter, ignoreCase = true) }
    }.sortedWith(compareByDescending<Task> { it.isPinned }.thenByDescending { it.updatedAt }
        .thenBy { it.id }).toList()
}
