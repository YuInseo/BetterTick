package com.bettertick.ui.screens.pages

import com.bettertick.ui.header.HeaderAction
import com.bettertick.ui.header.HeaderActions
import com.bettertick.ui.header.HeaderTool
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettertick.data.model.*
import com.bettertick.ui.screens.tasks.components.BottomToolbar
import com.bettertick.ui.screens.tasks.components.NoteEditingState
import com.bettertick.ui.screens.tasks.components.NoteEditingToolbar
import com.bettertick.ui.screens.tasks.components.NoteWorkspace
import com.bettertick.ui.screens.tasks.components.TaskNoteEditor
import com.bettertick.ui.theme.*

private const val BLOCK_LIMIT = 1000
private const val UNTITLED = "제목 없음"

private fun TaskMemo.withLinkedTitle(titles: Map<String, String>): TaskMemo {
    if (kind != NoteBlockKind.PAGE && kind != NoteBlockKind.PAGE_LINK) return this
    val label = titles[pageId] ?: return this
    return if (text == label) this else copy(text = label)
}

private class MemoDraft(page: Task, titles: Map<String, String>) {
    var title by mutableStateOf(page.title)
    val blocks = page.noteBlocks().map { it.withLinkedTitle(titles) }.toMutableStateList()
    var active = true
    private var lastTitle = title
    private var lastBlocks = blocks.savedNoteBlocks()
    private var lastTitles = titles

    fun changes(page: Task, titles: Map<String, String>): Task? {
        // The shared editor displays links using block.text. Refresh the comparison
        // copy too so opening a parent or receiving a child rename never writes it.
        if (titles != lastTitles) {
            lastBlocks = lastBlocks.map { it.withLinkedTitle(titles) }
            lastTitles = titles
        }
        for (i in blocks.indices) {
            val block = blocks[i]
            val updated = block.withLinkedTitle(titles)
            if (updated !== block) blocks[i] = updated
        }
        val document = blocks.savedNoteBlocks()
        if (lastTitle == title && lastBlocks == document) return null
        lastTitle = title
        lastBlocks = document
        return page.copy(title = title, memos = document, notes = document.commonNoteText(),
            attachments = document.noteAttachments())
    }
}

@Composable
internal fun MemoPageEditor(
    page: Task,
    pages: List<Task>,
    ancestors: List<Task>,
    onChange: (Task) -> Unit,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onCreate: (database: Boolean, insert: (Task) -> Unit) -> Unit,
    saveLabel: String
) = key(page.id) {
    val context = LocalContext.current
    val palette = ThemeState.palette
    val latestPage by rememberUpdatedState(page)
    val latestChange by rememberUpdatedState(onChange)
    val sources by rememberUpdatedState(remember(pages, page.listId) {
        pages.filter { it.listId == page.listId && it.id.isNotBlank() && it.id != page.id && !it.isAbandoned }
    })
    val titles by rememberUpdatedState(remember(sources) {
        sources.associate { it.id to it.title.ifBlank { UNTITLED } }
    })
    val workspace = remember { NoteWorkspace(setOf(page.id)) { snapshotFlow { sources } } }
    val draft = remember { MemoDraft(page, titles) }
    val blocks = draft.blocks
    val editing = remember { NoteEditingState() }
    var focusId by remember { mutableStateOf<String?>(null) }
    var manage by remember { mutableStateOf(false) }
    var attach by remember { mutableStateOf(false) }

    fun message(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    fun flush() {
        draft.changes(latestPage, titles)?.let(latestChange)
    }
    LaunchedEffect(draft) {
        snapshotFlow { Triple(draft.title, blocks.toList(), titles) }.collect { flush() }
    }
    DisposableEffect(draft) {
        onDispose {
            draft.active = false
            flush()
        }
    }
    fun back() {
        flush()
        onBack()
    }
    BackHandler { back() }

    fun open(id: String) {
        if (id !in titles) {
            message("페이지를 찾을 수 없어요")
            return
        }
        flush()
        onOpen(id)
    }

    fun hasSpace(): Boolean {
        if (blocks.size < BLOCK_LIMIT) return true
        message("블록은 최대 1,000개까지 추가할 수 있어요")
        return false
    }
    fun addText() {
        if (!hasSpace()) return
        val block = TaskMemo(kind = NoteBlockKind.TEXT)
        blocks.add(block)
        focusId = block.id
    }
    fun createPage(replaceId: String?, database: Boolean) {
        fun canReplace(block: TaskMemo?) = block != null && block.text.isEmpty() &&
            block.attachment.isBlank() && !NoteBlockKind.isStatic(block.kind)
        if (!canReplace(blocks.find { it.id == replaceId }) && !hasSpace()) return
        flush()
        onCreate(database) insert@{ child ->
            if (!draft.active) return@insert
            val at = blocks.indexOfFirst { it.id == replaceId }
            val current = blocks.getOrNull(at)
            val link = TaskMemo(kind = NoteBlockKind.PAGE, pageId = child.id,
                text = child.title, indent = current?.indent ?: 0)
            if (canReplace(current)) {
                blocks[at] = link
            } else {
                if (!hasSpace()) return@insert
                var next = if (at < 0) blocks.size else at + 1
                while (next < blocks.size && blocks[next].indent > link.indent) next++
                blocks.add(next, link)
            }
            flush()
        }
    }

    Column(Modifier.fillMaxSize().background(palette.background).imePadding()) {
        MemoPageHeader(ancestors.isEmpty(), saveLabel, manage, ::back,
            onCreate = { createPage(null, false) }, onManage = { manage = !manage })
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 80.dp)) {
            if (ancestors.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState(), reverseScrolling = true),
                    verticalAlignment = Alignment.CenterVertically) {
                    ancestors.forEach { parent ->
                        Text(parent.title.ifBlank { UNTITLED }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = palette.textSecondary.readableOn(palette.background), fontSize = 14.sp,
                            modifier = Modifier.widthIn(max = 160.dp).clickable(role = Role.Button) { open(parent.id) }
                                .padding(vertical = 14.dp))
                        Icon(Icons.Outlined.ChevronRight, null, tint = palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp).size(16.dp))
                    }
                }
            }
            val titleStyle = TextStyle(fontSize = 28.sp, lineHeight = 36.sp,
                fontWeight = FontWeight.Bold, color = palette.textPrimary)
            BasicTextField(
                value = draft.title,
                onValueChange = {
                    if (it.length <= 512 || it.length < draft.title.length) draft.title = it
                    else message("페이지 제목은 512자까지 입력할 수 있어요")
                },
                modifier = Modifier.fillMaxWidth().testTag("memo-page-title")
                    .semantics { contentDescription = "페이지 제목" }
                    .onFocusChanged { if (it.isFocused) { focusId = null; editing.clear() } }
                    .padding(vertical = 8.dp),
                textStyle = titleStyle,
                cursorBrush = SolidColor(ThemeState.accentColor),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = {
                    val first = blocks.firstOrNull()
                    if (first != null && first.attachment.isBlank() && !NoteBlockKind.isStatic(first.kind))
                        focusId = first.id
                    else addText()
                }),
                decorationBox = { field ->
                    Box {
                        if (draft.title.isEmpty()) Text(UNTITLED, style = titleStyle,
                            color = palette.textTertiary.controlOn(palette.background))
                        field()
                    }
                }
            )
            HorizontalDivider(Modifier.padding(vertical = 10.dp), color = palette.divider)
            TaskNoteEditor(
                blocks = blocks, day = null, focusId = focusId, showBlockActions = manage,
                pagePath = listOf("메모") + ancestors.map { it.title.ifBlank { UNTITLED } } + draft.title.ifBlank { UNTITLED },
                pageChoices = { titles.toList() }, workspace = workspace,
                onAdd = { _, _ -> addText() }, onAttach = { attach = true },
                onFocusBlock = { focusId = it }, onActiveBlock = editing::onFocus,
                formatRequest = editing.formatRequest, formatTick = editing.formatTick,
                onCreatePage = ::createPage, onOpenPage = ::open
            )
            if (blocks.lastOrNull()?.let { NoteBlockKind.isStatic(it.kind) || it.attachment.isNotBlank() } == true) {
                TextButton(onClick = ::addText) {
                    Icon(Icons.Outlined.Add, null, modifier = Modifier.size(18.dp))
                    Text("내용 추가", modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
        NoteEditingToolbar(
            state = editing, blocks = blocks, sidePadding = 0.dp, onFocusBlock = { focusId = it },
            onAttach = { attach = true }, onCreatePage = ::createPage
        )
        BottomToolbar(
            onTagClick = {}, onListClick = {}, onDone = ::back,
            requestAttachment = attach, onAttachmentRequestHandled = { attach = false },
            onAttachmentPicked = { entry ->
                val attachments = blocks.noteAttachments()
                if (attachments.size >= 100 && entry !in attachments) {
                    message("첨부 파일은 최대 100개까지 추가할 수 있어요")
                } else if (hasSpace()) {
                    blocks.add(attachmentNoteBlock(entry))
                }
            }
        )
    }
}

@Composable
private fun MemoPageHeader(
    root: Boolean, saveLabel: String, manage: Boolean, onBack: () -> Unit,
    onCreate: () -> Unit, onManage: () -> Unit
) {
    val palette = ThemeState.palette
    val accent = ThemeState.accentColor
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, if (root) "페이지 목록으로" else "이전 페이지로",
                tint = palette.textPrimary)
        }
        Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Text("메모", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
            if (saveLabel.isNotBlank()) Text(saveLabel, fontSize = 12.sp,
                color = palette.textSecondary.readableOn(palette.background), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        // Exiting a transient editing mode is never hidden behind user preferences.
        if (manage) IconButton(onClick = onManage) {
            Icon(Icons.Outlined.Done, "블록 관리 종료", tint = accent.controlOn(palette.background))
        } else HeaderActions("page_editor", listOf(
            HeaderAction(HeaderTool.CHILD, glyph = {
                val fill = palette.labelFill(accent)
                Icon(Icons.AutoMirrored.Outlined.NoteAdd, "하위 페이지 추가", tint = accent.controlOn(fill),
                    modifier = Modifier.background(fill, RoundedCornerShape(10.dp)).padding(7.dp).size(21.dp))
            }, onClick = onCreate),
            HeaderAction(HeaderTool.BLOCKS, onClick = onManage)
        ), tint = palette.textSecondary.readableOn(palette.background))
    }
}
