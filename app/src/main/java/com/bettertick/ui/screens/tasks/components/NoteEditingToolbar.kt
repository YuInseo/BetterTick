package com.bettertick.ui.screens.tasks.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bettertick.data.model.NoteBlockKind
import com.bettertick.data.model.TaskMemo
import com.bettertick.ui.theme.DarkSurfaceVariant
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first

/** Focus requests and actual focus differ when the user taps an existing block. */
internal class NoteEditingState {
    var activeId by mutableStateOf<String?>(null)
        private set
    var panel by mutableStateOf(NotePanel.NONE)
    var returningToIme by mutableStateOf(false)
    val panelOpen get() = panel != NotePanel.NONE
    val visible get() = activeId != null || panelOpen
    var formatRequest by mutableStateOf<Pair<String, InlineMark>?>(null)
        private set
    var formatTick by mutableIntStateOf(0)
        private set

    fun onFocus(id: String, focused: Boolean) {
        if (focused) activeId = id
        else if (activeId == id && !panelOpen) activeId = null
    }

    fun format(mark: InlineMark) {
        activeId?.let {
            formatRequest = it to mark
            formatTick++
        }
    }

    fun clearFormat() {
        formatRequest = null
    }

    fun clear() {
        activeId = null
        panel = NotePanel.NONE
        returningToIme = false
        formatRequest = null
    }
}

/** Shared by quick add and task details. The host owns the IME inset and the draft. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NoteEditingToolbar(
    state: NoteEditingState,
    blocks: SnapshotStateList<TaskMemo>,
    onFocusBlock: (String) -> Unit,
    sidePadding: Dp,
    dayKey: String? = null,
    onAttach: ((String) -> Unit)? = null,
    onCreatePage: ((String?, Boolean) -> Unit)? = null
) {
    val context = LocalContext.current
    // 실행 취소 / 다시 실행: snapshots of the document, taken after typing pauses.
    val undoStack = remember(state) { mutableStateListOf<List<TaskMemo>>() }
    val redoStack = remember(state) { mutableStateListOf<List<TaskMemo>>() }
    var lastSnapshot by remember(state) { mutableStateOf(blocks.toList()) }
    fun checkpoint() {
        val now = blocks.toList()
        if (now == lastSnapshot) return
        undoStack.add(lastSnapshot)
        if (undoStack.size > 100) undoStack.removeAt(0)
        redoStack.clear()
        lastSnapshot = now
    }
    LaunchedEffect(state) {
        snapshotFlow { blocks.toList() }.collectLatest {
            kotlinx.coroutines.delay(500)
            checkpoint()
        }
    }
    fun restoreDocument(from: MutableList<List<TaskMemo>>, to: MutableList<List<TaskMemo>>) {
        checkpoint()
        val target = from.removeLastOrNull() ?: return
        val active = blocks.firstOrNull { it.id == state.activeId }
        to.add(blocks.toList())
        // Undoing the very first edit must not remove the field and its Redo button.
        val restored = if (target.isEmpty() && active != null) {
            listOf(TaskMemo(id = active.id, day = active.day, kind = NoteBlockKind.TEXT))
        } else target
        state.clearFormat()
        lastSnapshot = restored
        blocks.clear()
        blocks.addAll(restored)
        if (active != null && restored.none { it.id == active.id }) {
            restored.lastOrNull {
                (it.day.isBlank() || dayKey == null || it.day == dayKey) &&
                    it.attachment.isBlank() && !NoteBlockKind.isStatic(it.kind)
            }?.let { onFocusBlock(it.id) }
        }
    }
    /** Notion-style: an empty block becomes [kind]; otherwise [kind] goes right below it. */
    fun applyBlockKind(kind: String) {
        checkpoint()
        val at = blocks.indexOfFirst { it.id == state.activeId }
        val current = blocks.getOrNull(at)
        val day = current?.day ?: dayKey.orEmpty()
        val static = NoteBlockKind.isStatic(kind)
        if (current != null && current.text.isEmpty() && current.attachment.isBlank() &&
            !NoteBlockKind.isStatic(current.kind) && !static) {
            blocks[at] = current.copy(kind = kind, checked = NoteBlockKind.isToggle(kind))
            return
        }
        if (blocks.size + (if (static) 2 else 1) > 1000) {
            android.widget.Toast.makeText(context, "블록은 최대 1,000개까지 추가할 수 있어요", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        val indent = current?.indent ?: 0
        val block = TaskMemo(kind = kind, day = day, indent = indent, checked = NoteBlockKind.isToggle(kind))
        var insertAt = if (at >= 0) at + 1 else blocks.size
        if (at >= 0) while (insertAt < blocks.size && blocks[insertAt].indent > indent) insertAt++
        blocks.add(insertAt, block)
        if (static) {
            val after = TaskMemo(kind = NoteBlockKind.TEXT, day = day, indent = indent)
            blocks.add(insertAt + 1, after)
            onFocusBlock(after.id)
        } else onFocusBlock(block.id)
    }
    /** Aa: the edited block becomes [kind], text kept. */
    fun turnActiveInto(kind: String) {
        checkpoint()
        val at = blocks.indexOfFirst { it.id == state.activeId }
        val current = blocks.getOrNull(at) ?: return
        if (current.attachment.isNotBlank() || NoteBlockKind.isStatic(current.kind)) return
        blocks[at] = current.copy(kind = kind, checked = if (NoteBlockKind.isToggle(kind)) true else
            current.checked && kind == NoteBlockKind.TODO)
        onFocusBlock(current.id)
    }
    // Like Notion, the panel takes exactly the keyboard's place: while the
    // keyboard slides away the panel grows by the same amount (and the
    // other way round), so the bar never jumps.
    val keyboard = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val navInsets = WindowInsets.navigationBars
    val targetInsets = WindowInsets.imeAnimationTarget
    fun heightAboveNavigation(insets: WindowInsets): Int =
        (insets.getBottom(density) - navInsets.getBottom(density)).coerceAtLeast(0)

    val configuration = LocalConfiguration.current
    var panelPx by remember(state, configuration.screenWidthDp, configuration.screenHeightDp, density) {
        mutableIntStateOf(with(density) { 280.dp.roundToPx() })
    }

    // Keep the picker mounted until the IME actually occupies its space.
    // A field tap can also reopen the IME without a toolbar action.
    LaunchedEffect(state.panelOpen, state.returningToIme, imeInsets, targetInsets) {
        if (!state.panelOpen) return@LaunchedEffect
        if (!state.returningToIme) {
            snapshotFlow { heightAboveNavigation(imeInsets) }.first { it == 0 }
            snapshotFlow { heightAboveNavigation(imeInsets) }.first { it > 0 }
            state.returningToIme = true
        } else {
            // An attached hardware keyboard or floating IME may never claim a bottom inset.
            kotlinx.coroutines.withTimeoutOrNull(2_000) {
                snapshotFlow {
                    heightAboveNavigation(targetInsets) > 0 && heightAboveNavigation(imeInsets) > 0
                }.first { it }
            }?.let {
                snapshotFlow {
                    val target = heightAboveNavigation(targetInsets)
                    val current = heightAboveNavigation(imeInsets)
                    current == 0 || (target > 0 && current >= target)
                }.first { it }
            }
            state.panel = NotePanel.NONE
            state.returningToIme = false
        }
    }
    if (!state.visible) return
    val focusManager = LocalFocusManager.current
    fun done() {
        state.clear()
        focusManager.clearFocus()
        keyboard?.hide()
    }
    fun closePanel() {
        state.returningToIme = state.panelOpen
        keyboard?.show()
    }
    BackHandler(enabled = state.panelOpen) { closePanel() }
    fun pickAttachment() {
        onAttach?.invoke(blocks.firstOrNull { it.id == state.activeId }?.day ?: dayKey.orEmpty())
        state.panel = NotePanel.NONE
        state.returningToIme = false
    }
    // Full-bleed (past the sheet's side padding) and flush with the keyboard.
    Column(Modifier.layout { measurable, constraints ->
        val extra = 2 * sidePadding.roundToPx()
        val width = constraints.maxWidth + extra
        val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
        layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
    }.background(DarkSurfaceVariant.copy(alpha = 0.35f))) {
        BlockKeyboardBar(
            panel = state.panel,
            canUndo = undoStack.isNotEmpty() || blocks.toList() != lastSnapshot,
            canRedo = redoStack.isNotEmpty() && blocks.toList() == lastSnapshot,
            onPanel = { p ->
                if (state.panel == p) closePanel()
                else {
                    if (!state.panelOpen) {
                        val measured = heightAboveNavigation(imeInsets)
                        panelPx = measured.takeIf { it > 0 } ?: with(density) { 280.dp.roundToPx() }
                    }
                    state.returningToIme = false
                    state.panel = p
                    keyboard?.hide()
                }
            },
            // Undo immediately after formatting should remove the mark, not the word.
            onFormat = { mark -> checkpoint(); state.format(mark) },
            onIndent = { delta ->
                state.activeId?.let { id ->
                    shiftNoteIndent(blocks.toList(), id, delta)?.let { blocks.clear(); blocks.addAll(it) }
                }
            },
            onUndo = { restoreDocument(undoStack, redoStack) },
            onRedo = { restoreDocument(redoStack, undoStack) },
            onQuick = { kind -> applyBlockKind(kind); closePanel() },
            onImage = if (onAttach != null) ::pickAttachment else null,
            onDone = ::done
        )
        if (state.panelOpen) {
            // The parent applies imePadding during measurement. Read the same frame's
            // insets here so the toolbar never counts a keyboard frame twice.
            Box(Modifier.fillMaxWidth().clipToBounds().layout { measurable, constraints ->
                val ime = heightAboveNavigation(imeInsets)
                val target = if (state.returningToIme) heightAboveNavigation(targetInsets) else 0
                val visible = remainingPanelHeight(panelPx, ime, target).coerceIn(0, constraints.maxHeight)
                val picker = measurable.measure(constraints.copy(minHeight = visible, maxHeight = visible))
                layout(picker.width, visible) { picker.place(0, 0) }
            }) {
                Box(Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true)
                    .height(with(density) { panelPx.toDp() }).padding(horizontal = 12.dp)) {
                    when (state.panel) {
                        NotePanel.ADD -> BlockPickerPanel(turnInto = false,
                            allowPages = onCreatePage != null, allowAttachments = onAttach != null,
                            onPick = { kind ->
                                if (kind == NoteBlockKind.PAGE || kind == NoteBlockKind.DATABASE_PAGE) {
                                    state.returningToIme = false
                                    state.panel = NotePanel.NONE
                                    onCreatePage?.invoke(state.activeId, kind == NoteBlockKind.DATABASE_PAGE)
                                }
                                else { applyBlockKind(kind); closePanel() }
                            }, onAttach = ::pickAttachment)
                        NotePanel.TURN -> BlockPickerPanel(turnInto = true,
                            onPick = { kind -> turnActiveInto(kind); closePanel() }, onAttach = ::pickAttachment)
                        NotePanel.COLOR -> BlockColorPanel(
                            current = blocks.firstOrNull { it.id == state.activeId }?.color.orEmpty(),
                            onPick = { color ->
                                val at = blocks.indexOfFirst { it.id == state.activeId }
                                if (at >= 0) blocks[at] = blocks[at].copy(color = color)
                            })
                        NotePanel.NONE -> Unit
                    }
                }
            }
        }
    }
}
