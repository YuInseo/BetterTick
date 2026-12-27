package com.bettertick.ui.screens.tasks

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bettertick.data.model.Tag
import com.bettertick.data.model.Task
import com.bettertick.data.model.TaskList
import com.bettertick.data.repository.ListRepository
import com.bettertick.data.repository.TagRepository
import com.bettertick.data.repository.TaskRepository
import com.bettertick.widget.calendar.ReminderWidget
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Date
import javax.inject.Inject

/** Everything the quick-add sheet can set on a new task. */
data class QuickAddDraft(
    val title: String,
    val notes: String = "",
    /** null = 날짜 없음. */
    val date: LocalDate? = LocalDate.now(),
    /** null = 종일 (all-day). */
    val time: LocalTime? = null,
    val durationMinutes: Int = 60,
    val repeatRule: String? = null,
    val repeatEnd: String? = null,
    val reminders: List<Int> = emptyList(),
    val priority: Int = 0,
    val tagIds: List<String> = emptyList(),
    /** Tag names typed as #tag that may not exist yet. */
    val newTagNames: List<String> = emptyList(),
    /** null = use the screen's context list. */
    val listId: String? = null,
    /** 노트 블록 typed in the quick-add sheet (stored like the task page's blocks). */
    val memos: List<com.bettertick.data.model.TaskMemo> = emptyList()
)

/** The task a quick-add draft becomes (shared by the app sheet and the widget overlay). */
fun QuickAddDraft.toTask(tagIds: List<String>, contextListId: String = "", kanbanColumn: String = ""): Task {
    // A date without a time is an all-day task (midnight), like TickTick.
    val dueTimestamp = date?.let { d ->
        Timestamp(Date.from(d.atTime(time ?: LocalTime.MIDNIGHT).atZone(ZoneId.systemDefault()).toInstant()))
    }
    return Task(
        title = title.trim(),
        notes = notes.trim(),
        memos = memos,
        dueDate = dueTimestamp,
        durationMinutes = durationMinutes,
        repeatRule = repeatRule,
        repeatEnd = repeatEnd,
        reminders = reminders,
        priority = priority,
        tagIds = tagIds.distinct(),
        listId = listId ?: contextListId,
        // A column belongs to the board that opened the sheet, never a newly chosen list.
        kanbanColumn = if (listId == null || listId == contextListId) kanbanColumn else "",
        // 설정 > 일반 > 새 할일을 맨 위에 추가
        sortOrder = if (com.bettertick.ui.theme.AppPrefs.newTaskOnTop) -System.currentTimeMillis()
            else System.currentTimeMillis()
    )
}

@HiltViewModel
class QuickAddViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val auth: FirebaseAuth,
    private val taskRepository: TaskRepository,
    private val listRepository: ListRepository,
    private val tagRepository: TagRepository
) : ViewModel() {

    val lists: StateFlow<List<TaskList>> = listRepository.observeLists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tags: StateFlow<List<Tag>> = tagRepository.observeTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    suspend fun createTag(name: String): String {
        val trimmed = name.trim().removePrefix("#")
        if (trimmed.isBlank()) return ""
        tags.value.firstOrNull { it.name.equals(trimmed, ignoreCase = true) }?.let { return it.id }
        return tagRepository.addTag(Tag(name = trimmed))
    }

    /** Last deleted task (with its delete time) for the 실행 취소 bar. */
    val recentlyDeleted = taskRepository.recentlyDeleted

    fun undoDelete() {
        viewModelScope.launch { taskRepository.undoDelete() }
    }

    fun dismissDeleted() = taskRepository.clearRecentlyDeleted()

    internal fun taskSyncStatus(userId: String) = taskRepository.observeTaskSyncStatus(userId)

    internal val recentOccurrence = taskRepository.recentOccurrence

    internal fun dismissOccurrence(ticket: com.bettertick.data.repository.OccurrenceUndo) =
        taskRepository.dismissOccurrence(ticket)

    internal fun undoOccurrence(ticket: com.bettertick.data.repository.OccurrenceUndo) {
        viewModelScope.launch {
            val restored = taskRepository.undoOccurrence(ticket)
            android.widget.Toast.makeText(context,
                if (restored) "원래 일정으로 되돌렸어요."
                else "되돌리지 못했어요. 연결 상태와 다른 기기의 변경을 확인해 주세요.",
                android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    /** CSV 가져오기: adds every task as new. */
    fun importTasks(tasks: List<Task>) {
        viewModelScope.launch {
            tasks.forEach { taskRepository.addTask(it) }
            runCatching { ReminderWidget().updateAll(context) }
        }
    }

    fun addTask(
        title: String,
        date: LocalDate? = LocalDate.now(),
        listId: String = "",
        kanbanColumn: String = ""
    ) = addDraft(QuickAddDraft(title = title, date = date), contextListId = listId, kanbanColumn = kanbanColumn)

    enum class OverlaySave { IDLE, SAVING, SAVED, FAILED }

    private val _overlaySave = MutableStateFlow(OverlaySave.IDLE)
    val overlaySave: StateFlow<OverlaySave> = _overlaySave
    private val overlayId by lazy { java.util.UUID.randomUUID().toString() }

    private suspend fun prepareTask(draft: QuickAddDraft, contextListId: String = "", kanbanColumn: String = ""): Task {
        val ids = draft.newTagNames.map { createTag(it) }.filter { it.isNotBlank() }
        return draft.toTask(draft.tagIds + ids, contextListId, kanbanColumn)
    }

    // One task per overlay. Repeated taps and retries must not create duplicate documents.
    fun saveFromOverlay(draft: QuickAddDraft) {
        if (draft.title.isBlank() || _overlaySave.value == OverlaySave.SAVING ||
            _overlaySave.value == OverlaySave.SAVED) return
        _overlaySave.value = OverlaySave.SAVING
        viewModelScope.launch {
            try {
                taskRepository.saveOverlayTask(prepareTask(draft), overlayId)
                _overlaySave.value = OverlaySave.SAVED
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _overlaySave.value = OverlaySave.FAILED
            }
        }
    }

    /** Reuse the local-cache acknowledgement before the editor can retire its saved draft.
     * The id is generated per open editor, independent of both the draft id and the widget. */
    internal suspend fun submitQuickAdd(
        ownerId: String, draft: QuickAddDraft, contextListId: String, kanbanColumn: String, submissionId: String
    ) {
        check(auth.currentUser?.uid == ownerId)
        val task = prepareTask(draft, contextListId, kanbanColumn)
        check(auth.currentUser?.uid == ownerId)
        taskRepository.saveOverlayTask(task, submissionId)
    }

    fun addDraft(
        draft: QuickAddDraft,
        contextListId: String = "",
        kanbanColumn: String = ""
    ) {
        if (draft.title.isBlank()) return
        viewModelScope.launch {
            taskRepository.addTask(prepareTask(draft, contextListId, kanbanColumn))
            runCatching { ReminderWidget().updateAll(context) }
        }
    }
}
