package com.bettertick.ui.screens.pages

import com.bettertick.ui.header.HeaderAction
import com.bettertick.ui.header.HeaderActions
import com.bettertick.ui.header.HeaderTool
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import com.bettertick.data.model.NoteBlockKind
import com.bettertick.data.model.Task
import com.bettertick.ui.theme.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun MemoPagesScreen(
    ownerId: String,
    onBack: () -> Unit,
    onEditing: (Boolean) -> Unit,
    model: MemoPagesViewModel = hiltViewModel(key = "pages/$ownerId")
) {
    val repo = model.repository
    val writes = remember(ownerId, model) { model.writes(ownerId) }
    var attempt by remember { mutableIntStateOf(0) }
    var unavailable by remember { mutableStateOf(false) }
    val feed = remember(ownerId, attempt) {
        repo.observeMemoPages(ownerId).catch { unavailable = true }
    }
    val pages by feed.collectAsStateWithLifecycle(initialValue = null)
    val pending by writes.pending.collectAsStateWithLifecycle()
    val error by writes.error.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { writes.persistRemaining() }
    DisposableEffect(writes) { onDispose { writes.persistRemaining() } }
    if (pages == null || unavailable) {
        Box(Modifier.fillMaxSize().background(GroupedBackground), contentAlignment = Alignment.Center) {
            if (unavailable) TextButton(onClick = { unavailable = false; attempt++ }) {
                Text("페이지 다시 불러오기")
            } else CircularProgressIndicator()
        }
        return
    }
    MemoPages(
        pages = pages.orEmpty(), pending = pending, saveError = error,
        onChange = writes::changed, flush = writes::flush,
        create = { repo.createMemoPage(ownerId, it) },
        pin = { repo.setMemoPagePinned(ownerId, it, !it.isPinned) },
        archive = { repo.setMemoPageArchived(ownerId, it, !it.isAbandoned) },
        onBack = onBack, onEditing = onEditing
    )
}

@Composable
internal fun MemoPages(
    pages: List<Task>,
    pending: Map<String, PageEdit>,
    saveError: String?,
    onChange: (Task, Task) -> Unit,
    flush: suspend () -> Boolean,
    create: suspend (Boolean) -> Task,
    pin: suspend (Task) -> Unit,
    archive: suspend (Task) -> Unit,
    onBack: () -> Unit,
    onEditing: (Boolean) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var path by rememberSaveable { mutableStateOf(listOf<String>()) }
    var query by rememberSaveable { mutableStateOf("") }
    var archived by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberLazyListState()
    // A newly created page may be returned just before its first listener snapshot.
    var created by remember { mutableStateOf<Task?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val byId = remember(pages) { pages.associateBy { it.id } }
    LaunchedEffect(byId, created) { if (created?.id in byId) created = null }
    fun resolve(id: String): Task? = pending[id]?.after ?: byId[id] ?: created?.takeIf { it.id == id }
    val current = path.lastOrNull()?.let(::resolve)
    val editing = current != null
    if (editing || busy || pending.isNotEmpty()) com.bettertick.update.ProtectEditFromUpdate()
    DisposableEffect(editing) {
        onEditing(editing)
        onDispose { if (editing) onEditing(false) }
    }
    fun perform(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failure = "페이지를 변경하지 못했어요. 다시 시도해 주세요."
            } finally { busy = false }
        }
    }
    fun exit() = perform {
        if (flush()) {
            if (path.isEmpty()) onBack() else path = path.dropLast(1)
        }
    }
    fun add(database: Boolean, insert: (Task) -> Unit = {}) = perform {
        if (!flush()) return@perform
        val page = create(database)
        created = page
        insert(page)
        if (flush()) path = path + page.id
    }
    fun open(id: String) = perform {
        val target = resolve(id)
        if (target == null || target.isAbandoned) {
            failure = "연결된 페이지를 찾지 못했어요. 보관함을 확인해 주세요."
        } else if (flush()) path = pageTrail(path, id)
    }
    BackHandler(enabled = !editing) {
        when {
            query.isNotEmpty() -> query = ""
            archived -> archived = false
            path.isNotEmpty() -> path = emptyList()
            else -> exit()
        }
    }
    Column(Modifier.fillMaxSize().background(GroupedBackground)) {
        if (saveError != null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(saveError, Modifier.weight(1f), color = OverdueRed.readableOn(GroupedBackground))
                TextButton(onClick = { perform { flush() } }) { Text("다시 저장") }
            }
        }
        if (current != null) {
            key(current.id) {
                // Keep the editor's baseline stable when the cache emits a concurrent change.
                var previous by remember { mutableStateOf(current) }
                MemoPageEditor(
                    page = previous, pages = pages.filterNot { it.isAbandoned },
                    ancestors = path.dropLast(1).mapNotNull(::resolve),
                    onChange = { next -> onChange(previous, next); previous = next },
                    onBack = ::exit, onOpen = ::open, onCreate = ::add,
                    saveLabel = when {
                        saveError != null -> "저장 대기"
                        current.id in pending -> "저장 중"
                        else -> "기기에 저장됨"
                    }
                )
            }
        } else {
            val visible = remember(pages, query, archived) { findPages(pages, archived, query) }
            val accent = ThemeState.accentColor.readableOn(GroupedBackground)
            val secondary = TextSecondary.readableOn(GroupedBackground)
            Row(Modifier.fillMaxWidth().skinHeader().padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (archived) { archived = false; query = "" } else exit() }) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "뒤로 가기", tint = SkinHeaderInk)
                }
                PlannerTitle(if (archived) "보관함" else "메모", Modifier.weight(1f))
                HeaderActions("pages", if (archived) emptyList() else listOf(
                    HeaderAction(HeaderTool.ARCHIVE) { archived = true; query = "" },
                    HeaderAction(HeaderTool.NEW_PAGE, enabled = !busy) { add(false) }
                ))
            }
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).testTag("memo-search"),
                shape = RoundedCornerShape(18.dp),
                placeholder = { Text("제목과 내용 검색", color = secondary) },
                leadingIcon = { Icon(Icons.Outlined.Search, null, tint = secondary) },
                trailingIcon = if (query.isEmpty()) null else {
                    { IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, "검색어 지우기") } }
                }
            )
            LaunchedEffect(query, archived) { if (visible.isNotEmpty()) scroll.scrollToItem(0) }
            if (visible.isEmpty()) {
                Column(Modifier.weight(1f).fillMaxWidth().imePadding().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Outlined.Description, null, Modifier.size(44.dp), tint = accent)
                    Spacer(Modifier.height(12.dp))
                    Text(when {
                        query.isNotBlank() -> "검색 결과가 없어요"
                        archived -> "보관한 페이지가 없어요"
                        else -> "어떤 생각을 남길까요?"
                    }, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    if (!archived && query.isBlank()) {
                        Text("제목과 블록으로 나만의 노트를 만들어요.", color = secondary,
                            style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { add(false) }, enabled = !busy) { Text("첫 페이지 만들기") }
                    }
                }
            } else {
                LazyColumn(Modifier.weight(1f).fillMaxWidth().imePadding(), state = scroll,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    visible.groupBy { it.isPinned && !archived }.forEach { (pinned, rows) ->
                        item("section-$pinned") {
                            Text(if (pinned) "고정한 페이지" else if (archived) "보관한 페이지" else "최근 편집",
                                Modifier.padding(vertical = 4.dp).semantics { heading() }, color = secondary,
                                style = MaterialTheme.typography.labelLarge)
                        }
                        items(rows, key = { it.id }) { page ->
                            PageRow(page, open = { open(page.id) }, pin = { perform { pin(page) } },
                                archive = { perform { if (flush()) archive(page) } })
                        }
                    }
                }
            }
        }
    }
    failure?.let { message ->
        AlertDialog(onDismissRequest = { failure = null }, text = { Text(message) },
            confirmButton = { TextButton(onClick = { failure = null }) { Text("확인") } })
    }
}

private val modified = DateTimeFormatter.ofPattern("yyyy. M. d")

@Composable
private fun PageRow(page: Task, open: () -> Unit, pin: () -> Unit, archive: () -> Unit) {
    val ink = ThemeState.accentColor.readableOn(GroupedCard)
    val secondary = TextSecondary.readableOn(GroupedCard)
    val title = page.title.ifBlank { "제목 없음" }
    val preview = remember(page.memos) {
        page.memos.firstOrNull { it.text.isNotBlank() && it.attachment.isBlank() &&
            it.kind != NoteBlockKind.PAGE }?.text?.trim()
    }
    val date = remember(page.updatedAt) {
        modified.format(page.updatedAt.toDate().toInstant().atZone(ZoneId.systemDefault()))
    }
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(GroupedCard)
        .then(if (page.isAbandoned) Modifier else Modifier.clickable(role = Role.Button, onClick = open))
        .padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(if (page.isPinned) Icons.Filled.PushPin else Icons.Outlined.Description,
            if (page.isPinned) "고정됨" else null, tint = ink, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary,
                fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (preview != null) Text(preview, color = secondary, maxLines = 2,
                overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            Text(date, color = secondary, style = MaterialTheme.typography.labelMedium)
        }
        if (page.isAbandoned) {
            TextButton(onClick = archive) { Text("복원", color = ink) }
        } else {
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreHoriz, "$title 옵션", tint = secondary) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(if (page.isPinned) "고정 해제" else "상단 고정") },
                        onClick = { menu = false; pin() })
                    DropdownMenuItem(text = { Text("보관함으로 이동") },
                        onClick = { menu = false; archive() })
                }
            }
        }
    }
}
