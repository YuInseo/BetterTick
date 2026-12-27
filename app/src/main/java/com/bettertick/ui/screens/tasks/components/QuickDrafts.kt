package com.bettertick.ui.screens.tasks.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bettertick.data.model.QuickTaskDraft
import com.bettertick.data.model.Tag
import com.bettertick.data.model.TaskList
import com.bettertick.data.repository.QuickDraftStore
import com.bettertick.ui.navigation.QuickAddDialog
import com.bettertick.ui.screens.tasks.QuickAddDraft
import com.bettertick.ui.screens.tasks.QuickAddViewModel
import com.bettertick.ui.theme.DarkSurface
import com.bettertick.ui.theme.GroupedBackground
import com.bettertick.ui.theme.GroupedCard
import com.bettertick.ui.theme.TextPrimary
import com.bettertick.ui.theme.TextSecondary
import com.bettertick.ui.theme.readableOn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun rememberDraftStore(ownerId: String): QuickDraftStore {
    val app = LocalContext.current.applicationContext
    return remember(ownerId) { QuickDraftStore(app.noBackupFilesDir, ownerId) }
}

@Composable
internal fun DraftQuickAddDialog(
    ownerId: String, initialDate: LocalDate?, contextListId: String, kanbanColumn: String,
    lists: List<TaskList>, tags: List<Tag>, viewModel: QuickAddViewModel,
    draftId: String?, onClose: () -> Unit
) {
    QuickDraftEditor(rememberDraftStore(ownerId), initialDate, contextListId, kanbanColumn, lists, tags,
        draftId, onClose, onCreateTag = viewModel::createTag) { task, base, submissionId ->
        viewModel.submitQuickAdd(ownerId, task, base.contextListId, base.kanbanColumn, submissionId)
    }
}

@Composable
internal fun QuickDraftEditor(
    store: QuickDraftStore, initialDate: LocalDate?, contextListId: String, kanbanColumn: String,
    lists: List<TaskList>, tags: List<Tag>, draftId: String?, onClose: () -> Unit,
    onCreateTag: suspend (String) -> String = { "" },
    submit: suspend (QuickAddDraft, QuickTaskDraft, String) -> Unit
) {
    val context = LocalContext.current
    fun message(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    val drafts: List<QuickTaskDraft>? by store.drafts.collectAsState(initial = null)
    var selected by remember(store, draftId) {
        mutableStateOf(if (draftId != null) null else QuickTaskDraft(
            initialDate = initialDate?.toString(), recognitionDay = LocalDate.now().toString(),
            smartRecognition = context.quickRecognitionEnabled(), contextListId = contextListId,
            kanbanColumn = kanbanColumn
        ))
    }
    LaunchedEffect(drafts) {
        if (selected == null && drafts != null) {
            selected = drafts?.find { it.id == draftId }
            if (selected == null) {
                withContext(Dispatchers.Main.immediate) {
                    message("임시 저장한 할 일을 찾지 못했어요.")
                    onClose()
                }
            }
        }
    }
    val base = selected ?: return
    val state = remember(base) { QuickAddEditorState(base) }
    val submissionId = remember(base) { UUID.randomUUID().toString() }
    var picking by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Read the editor at gesture completion, not on disposal (also runs on submit / tab switches).
    fun leave(next: QuickTaskDraft?) {
        if (busy) return
        val snapshot = state.snapshot(base)
        busy = true
        // IO may resume on a worker under a custom composition dispatcher. Toast and
        // navigation callbacks must run on Android's UI thread after persistence.
        scope.launch(Dispatchers.Main.immediate) {
            if (snapshot != base && snapshot.hasInput()) {
                try {
                    withContext(NonCancellable + Dispatchers.IO) { store.save(snapshot) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    busy = false
                    message("임시 저장하지 못했어요. 저장 공간을 확인하고 다시 시도해 주세요.")
                    return@launch
                }
                if (next == null) message("임시 저장했어요.")
            }
            if (next == null) onClose() else {
                selected = next
                picking = false
                busy = false
            }
        }
    }

    fun send(task: QuickAddDraft) {
        if (busy) return
        val snapshot = state.snapshot(base)
        busy = true
        scope.launch(Dispatchers.Main.immediate) {
            try {
                submit(task, base, submissionId)
            } catch (e: CancellationException) {
                // The hosting screen may have gone away while waiting for the cache acknowledgement.
                if (snapshot != base && snapshot.hasInput()) {
                    withContext(NonCancellable + Dispatchers.IO) {
                        runCatching { store.save(snapshot) }.onFailure { e.addSuppressed(it) }
                    }
                }
                busy = false
                throw e
            } catch (_: Exception) {
                busy = false
                message("할 일을 추가하지 못했어요. 입력한 내용을 확인하고 다시 시도해 주세요.")
                return@launch
            }
            // A cleanup failure must never invite the user to submit a second task.
            if (base.revision.isNotEmpty()) {
                val removed = withContext(NonCancellable + Dispatchers.IO) {
                    runCatching { store.remove(base) }.getOrDefault(false)
                }
                if (!removed) message("할 일을 추가했어요. 기존 임시 저장본은 남아 있어요.")
            }
            onClose()
        }
    }

    QuickAddDialog(onDismiss = { if (picking) picking = false else leave(null) }) {
        when {
            busy -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(24.dp))
            picking -> QuickDraftList(store, drafts, currentId = base.id, onBack = { picking = false },
                onPick = { if (it.id == base.id) picking = false else leave(it) })
            else -> TaskInputSheet(
                onAddTask = ::send, onDismiss = { leave(null) },
                initialDate = base.initialDate?.let { LocalDate.parse(it) },
                lists = lists, tags = tags, contextListId = base.contextListId, editorState = state,
                onOpenDrafts = if (drafts.isNullOrEmpty()) null else ({ picking = true }),
                onCreateTag = onCreateTag
            )
        }
    }
}

@Composable
internal fun QuickDraftsScreen(ownerId: String, onPick: (String) -> Unit, onBack: () -> Unit) = key(ownerId) {
    val store = rememberDraftStore(ownerId)
    val drafts: List<QuickTaskDraft>? by store.drafts.collectAsState(initial = null)
    Column(Modifier.fillMaxSize().background(GroupedBackground)) {
        QuickDraftList(store, drafts, currentId = null, onBack = onBack, onPick = { onPick(it.id) })
    }
}

private val draftTime = DateTimeFormatter.ofPattern("yyyy.M.d HH:mm")
private val QuickTaskDraft.label: String get() = text.trim().ifEmpty {
    blocks.firstOrNull { it.text.isNotBlank() }?.text?.trim() ?: "제목 없는 할 일"
}

@Composable
private fun QuickDraftList(
    store: QuickDraftStore, drafts: List<QuickTaskDraft>?, currentId: String?,
    onBack: () -> Unit, onPick: (QuickTaskDraft) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var deleting by remember { mutableStateOf<QuickTaskDraft?>(null) }
    val background = if (currentId == null) GroupedBackground else DarkSurface
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로", tint = TextPrimary)
            }
            Text("임시 저장한 할 일", color = TextPrimary, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (currentId == null) com.bettertick.ui.header.HeaderActions("options", emptyList())
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(if (drafts?.isEmpty() == true) "임시 저장한 할 일이 없어요." else "이 기기에만 저장돼요. 눌러서 이어 쓰세요.",
                    style = MaterialTheme.typography.bodyMedium, color = TextSecondary.readableOn(background))
            }
            items(drafts.orEmpty(), key = { it.id }) { draft ->
                val current = draft.id == currentId
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(GroupedCard),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).heightIn(min = 64.dp)
                        .clickable(onClickLabel = "이어서 작성") { onPick(draft) }.padding(16.dp)) {
                        Text(draft.label, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                        val time = Instant.ofEpochMilli(draft.savedAt).atZone(ZoneId.systemDefault()).format(draftTime)
                        Text(if (current) "작성 중 · $time" else time, style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary.readableOn(GroupedCard))
                    }
                    if (!current) IconButton(onClick = { deleting = draft }) {
                        Icon(Icons.Outlined.DeleteOutline, "${draft.label.take(32)} 임시 저장 삭제",
                            tint = TextSecondary.readableOn(GroupedCard))
                    }
                }
            }
        }
    }
    deleting?.let { target ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("임시 저장한 할 일을 삭제할까요?") },
            text = { Text(target.label, maxLines = 3, overflow = TextOverflow.Ellipsis) },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    scope.launch(Dispatchers.Main.immediate) {
                        val removed = withContext(Dispatchers.IO) {
                            runCatching { store.remove(target) }.getOrDefault(false)
                        }
                        if (!removed) Toast.makeText(context, "삭제하지 못했어요. 목록을 확인해 주세요.", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("삭제", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("취소") } }
        )
    }
}
