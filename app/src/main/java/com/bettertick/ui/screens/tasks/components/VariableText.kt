package com.bettertick.ui.screens.tasks.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.bettertick.data.model.*
import com.bettertick.ui.components.MarkdownText
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.readableOn
import java.time.LocalDate

internal const val NOTE_VARIABLE_TAG = "note-variable"

// getOffsetForPosition returns the closest caret, even when tapping outside the text.
// Check the actual glyph, including the character left of a trailing caret.
private fun TextLayoutResult.variableAt(point: Offset): Int? {
    val text = layoutInput.text
    val caret = getOffsetForPosition(point)
    for (index in caret downTo caret - 1) {
        if (index !in text.indices || !getBoundingBox(index).contains(point)) continue
        val line = getLineForOffset(index)
        if (line >= lineCount || index >= getLineEnd(line, visibleEnd = true)) continue
        return text.getStringAnnotations(NOTE_VARIABLE_TAG, index, index + 1).firstOrNull()?.item?.toIntOrNull()
    }
    return null
}

/** Observe only taps on rendered variables. Leave selection, long press and scrolling to the parent. */
@Composable
internal fun Modifier.variableTaps(
    raw: String, values: NoteValues, layout: () -> TextLayoutResult?,
    sentinelLength: Int = 0, onTap: (NoteReplacement) -> Unit
): Modifier {
    val choices = remember(raw, values) { values.resolve(raw).associateBy { it.range.first } }
    if (choices.isEmpty()) return this
    val tap by rememberUpdatedState(onTap)
    return semantics {
        customActions = choices.values.mapIndexed { index, match ->
            CustomAccessibilityAction("${index + 1}번째 ${raw.substring(match.range)} 값 수정") {
                tap(match)
                true
            }
        }
    }.pointerInput(choices, raw) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val start = layout()?.variableAt(down.position) ?: return@awaitEachGesture
            val match = choices[start - sentinelLength] ?: return@awaitEachGesture
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.singleOrNull() ?: break
                if (change.id != down.id || change.isConsumed ||
                    change.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis ||
                    (change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                if (!change.pressed) {
                    if (layout()?.variableAt(change.position) == start) {
                        change.consume()
                        tap(match)
                    }
                    break
                }
            }
        }
    }
}

@Composable
internal fun VariableValueDialog(
    raw: String, match: NoteReplacement, day: LocalDate, shared: Boolean,
    onDismiss: () -> Unit, onReplace: (String) -> Unit
) {
    val token = raw.substring(match.range)
    val name = token.drop(1).removeSurrounding("{", "}").lowercase()
    val store = NoteVariables.current
    val entry = store.entries.find { name in it.names }
    var defining by rememberSaveable(store, token) { mutableStateOf(false) }
    var draft by rememberSaveable(token, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(match.value, selection = TextRange(0, match.value.length)))
    }
    val input = remember { FocusRequester() }
    val p = ThemeState.palette
    val accent = ThemeState.accentColor.readableOn(p.surface)
    if (defining && entry != null) {
        VariableDialog(store, entry, entry.name, day, onDismiss = { defining = false }, onSaved = { onDismiss() })
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = p.surface,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        modifier = Modifier.systemBarsPadding().imePadding().padding(horizontal = 20.dp),
        title = { Text("표시된 값 수정") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(token, color = accent, style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(draft, { draft = it }, singleLine = true, label = { Text("표시할 값") },
                    modifier = Modifier.fillMaxWidth().focusRequester(input).testTag("variable-replacement"))
                LaunchedEffect(input) { input.requestFocus() }
                Text("이 부분은 일반 텍스트로 동기화되고 더 이상 자동으로 바뀌지 않아요." +
                    if (shared) " 공통 메모라 모든 반복 일정에 표시돼요." else "",
                    style = MaterialTheme.typography.bodyMedium, color = p.textSecondary.readableOn(p.surface))
                if (entry != null) TextButton(onClick = { defining = true }) {
                    Text("모든 메모에서 이 변수 편집", color = accent)
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } },
        confirmButton = {
            TextButton(enabled = draft.text.isNotBlank() && draft.text != match.value, onClick = { onReplace(draft.text) }) {
                Text("저장")
            }
        }
    )
}

/** Update the source block (including old plain-text and per-day notes) via the same merge path
 * as TaskDetailSheet. Never write a projected summary over the structured document. */
internal fun Task.replaceDisplayedVariable(
    memo: TaskMemo?, range: IntRange, replacement: String
): Task? {
    val original = (memo?.text ?: notes).trim()
    if (range.first < 0 || range.last !in original.indices || original[range.first] != '$') return null
    val blocks = noteBlocks().toMutableList()
    fun finish(document: List<TaskMemo>) = copy(
        notes = document.commonNoteText(), memos = document, dayNotes = emptyMap()
    ).also { it.editorOriginal = this }
    fun edit(index: Int, offset: Int): Task? {
        val block = blocks.getOrNull(index) ?: return null
        val token = original.substring(range)
        if (block.attachment.isNotBlank() || NoteBlockKind.isStatic(block.kind) ||
            !block.text.startsWith(token, offset)) return null
        blocks[index] = block.copy(text = block.text.replaceRange(offset, offset + token.length, replacement))
        return finish(blocks)
    }
    if (memo != null) {
        val id = if (memo.id == "day-${memo.day}" && dayNotes[memo.day] == memo.text && memo !in memos)
            "legacy-day-${memo.day}" else memo.id
        val index = blocks.indices.singleOrNull { i ->
            blocks[i].id == id && blocks[i].day == memo.day && blocks[i].text == memo.text
        } ?: return null
        return edit(index, memo.text.indexOf(original) + range.first)
    }
    if (memos.none { it.kind.isNotBlank() }) {
        val offset = notes.indexOf(original)
        return finish(copy(notes = notes.replaceRange(offset + range.first, offset + range.last + 1, replacement)).noteBlocks())
    }
    val projection = blocks.commonNoteText()
    if (projection.trim() != original) return null
    var position = projection.indexOf(original) + range.first
    for ((index, block) in blocks.withIndex()) {
        if (block.day.isNotBlank() || block.kind in listOf(NoteBlockKind.IMAGE, NoteBlockKind.FILE, NoteBlockKind.TOC)) continue
        val part = listOf(block).commonNoteText()
        if (position < part.length) {
            val prefix = part.indexOf(block.text)
            return if (prefix < 0) null else edit(index, position - prefix)
        }
        position -= part.length + 1
    }
    return null
}

@Composable
internal fun VariablePreview(
    task: Task, memo: TaskMemo?, date: LocalDate?, color: Color, maxLines: Int,
    modifier: Modifier, onUpdate: ((Task) -> Unit)?, onOpen: () -> Unit, firstLineOnly: Boolean = false
) {
    val source = (memo?.text ?: task.notes).trim()
    val raw = if (firstLineOnly) source.lineSequence().first() else source
    val size = if (firstLineOnly) 12.sp else 13.sp
    val prefix = if (memo == null) "" else "· "
    val day = memo?.variableDate(date) ?: date ?: LocalDate.now()
    val breaks = if (memo != null) LineBreak.Heading else MaterialTheme.typography.bodyLarge.lineBreak
    val values = if ('$' in raw && memo?.kind != NoteBlockKind.CODE && memo?.kind != NoteBlockKind.EMBED)
        noteValues(day, text = raw) else NoteValues()
    if (onUpdate == null || values.resolve(raw).none()) {
        if (firstLineOnly) {
            Text(values.render(raw), modifier, color = color, fontSize = size, maxLines = 1)
            return
        }
        MarkdownText(prefix + values.render(raw), modifier, color, fontSize = size, maxLines = maxLines,
            overflow = TextOverflow.Ellipsis, lineBreak = breaks)
        return
    }
    val accent = MaterialTheme.colorScheme.primary
    val displayed = remember(raw, prefix, accent, values) {
        AnnotatedString(prefix) + InlineFormatTransformation(accent, Color(0x33888888), Color(0x55CA9849), values)
            .filter(AnnotatedString(raw)).text
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var editing by remember(task.id, memo?.id, raw, day) { mutableStateOf<NoteReplacement?>(null) }
    Text(displayed, modifier = modifier.variableTaps(raw, values, { layout }) { editing = it },
        color = color, fontSize = size, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.bodyLarge.copy(lineBreak = breaks), onTextLayout = { layout = it })
    editing?.let { match ->
        VariableValueDialog(raw, match, day, !task.repeatRule.isNullOrBlank() && memo?.day.isNullOrBlank(),
            onDismiss = { editing = null }) { value ->
            editing = null
            val updated = task.replaceDisplayedVariable(memo, match.range, value)
            if (updated != null) onUpdate(updated) else onOpen()
        }
    }
}
