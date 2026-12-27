package com.bettertick.ui.screens.tasks.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import com.bettertick.data.model.Task
import com.bettertick.data.model.TaskList
import com.bettertick.ui.screens.lists.AddListViewModel
import com.bettertick.ui.theme.OverdueRed
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.labelFill
import com.bettertick.ui.theme.readableOn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** A list change is a partial edit. Never write a calendar day's check state back to the series. */
internal fun Task.movedToList(target: String): Task =
    copy(listId = target, kanbanColumn = if (target == listId) kanbanColumn else "")
        .also { it.editorOriginal = this }

/** null means a mixed selection. Missing lists, like a blank list id, belong to 기본함. */
@Composable
fun MoveTaskListSheet(
    lists: List<TaskList>,
    currentListId: String?,
    onDismiss: () -> Unit,
    onPick: (listId: String) -> Unit,
    onCreateList: (suspend (TaskList) -> String)? = null,
    onUnnest: (() -> Unit)? = null,
    hasSeries: Boolean = false
) {
    val p = ThemeState.palette
    val accent = ThemeState.accentColor.readableOn(p.surface)
    val secondary = p.textSecondary.readableOn(p.surface)
    var query by rememberSaveable { mutableStateOf("") }
    var creating by rememberSaveable { mutableStateOf(false) }
    val saving = remember { mutableStateOf(false) }
    val term = query.trim()
    val filtered = remember(lists, term) {
        lists.filter { it.name.contains(term, ignoreCase = true) }.sortedByDescending { it.isPinned }
    }
    val showInbox = "기본함".contains(term, ignoreCase = true)
    val selectedId = currentListId?.let { id -> if (lists.any { it.id == id }) id else "" }
    val keyboard = LocalSoftwareKeyboardController.current
    fun close() {
        if (saving.value) return
        if (creating) creating = false else onDismiss()
    }
    fun choose(id: String) {
        keyboard?.hide()
        onPick(id)
        onDismiss()
    }
    Dialog(onDismissRequest = ::close, properties = DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false
    )) {
        Box(Modifier.safeDrawingPadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Surface(Modifier.widthIn(max = 400.dp).fillMaxWidth(), shape = RoundedCornerShape(24.dp),
                color = p.surface, contentColor = p.textPrimary) {
                if (creating) {
                    val create = onCreateList ?: hiltViewModel<AddListViewModel>()::createList
                    NewListForm(
                        initialName = term, lists = lists, busy = saving,
                        onCreate = create, onDismiss = ::close, onPick = ::choose
                    )
                } else {
                    LazyColumn(
                        Modifier.heightIn(max = 560.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                    ) {
                        item {
                            Row(Modifier.padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(if (hasSeries) "목록 이동 · 반복 전체" else "목록 이동", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold, maxLines = 2)
                                IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "닫기", tint = secondary) }
                            }
                            if (hasSeries) Text("반복 일정은 모든 날짜의 목록이 바뀌어요.",
                                Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.bodyMedium, color = secondary)
                            ListNameField(
                                text = query, onChange = { query = it }, search = true,
                                onDone = { keyboard?.hide() }, modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                            )
                        }
                        if (showInbox) item {
                            DestinationRow(null, selectedId == "") { choose("") }
                        }
                        items(filtered, key = { it.id }) { list ->
                            DestinationRow(list, list.id == selectedId) { choose(list.id) }
                        }
                        if (filtered.isEmpty() && !showInbox) item {
                            Text("일치하는 목록이 없어요.", Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
                                style = MaterialTheme.typography.bodyMedium, color = secondary)
                        }
                        item {
                            HorizontalDivider(Modifier.padding(vertical = 6.dp, horizontal = 10.dp),
                                color = secondary.copy(alpha = .16f))
                            Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(14.dp))
                                .clickable(role = Role.Button) { creating = true }.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Add, null, tint = accent)
                                Spacer(Modifier.width(14.dp))
                                Text("목록 추가", color = accent, fontWeight = FontWeight.SemiBold)
                            }
                            if (onUnnest != null) {
                                TextButton(onClick = { onUnnest(); onDismiss() }) {
                                    Icon(Icons.Outlined.LinkOff, null, tint = secondary)
                                    Spacer(Modifier.width(14.dp))
                                    Text("상위 할 일에서 분리", color = secondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DestinationRow(list: TaskList?, active: Boolean, onPick: () -> Unit) {
    val p = ThemeState.palette
    val fill = if (active) p.labelFill(ThemeState.accentColor) else p.surface
    val ink = ThemeState.accentColor.readableOn(fill)
    val tint = remember(list?.color, fill) {
        list?.color?.let { runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() }
            ?.readableOn(fill, 3.2f)
    } ?: ink
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(14.dp))
        .background(fill).semantics { selected = active }.clickable(role = Role.Button, onClick = onPick)
        .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            if (list != null && list.icon.isNotBlank() && list.icon != "folder") {
                val density = LocalDensity.current
                Text(list.icon, maxLines = 1, fontSize = with(density) { 17.dp.toSp() },
                    lineHeight = with(density) { 22.dp.toSp() })
            } else {
                val icon = when {
                    list == null -> Icons.Outlined.Inbox
                    list.viewType == "kanban" -> Icons.Outlined.ViewColumn
                    list.viewType == "timetable" -> Icons.Outlined.Schedule
                    else -> Icons.Outlined.Folder
                }
                Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.width(14.dp))
        Text(list?.name ?: "기본함", Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
            color = if (active) ink else p.textPrimary,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
        if (list?.isPinned == true) Icon(Icons.Outlined.PushPin, "고정됨", tint = p.textSecondary.readableOn(fill),
            modifier = Modifier.size(18.dp))
        if (active) Icon(Icons.Outlined.Check, null, tint = ink, modifier = Modifier.padding(start = 6.dp).size(20.dp))
    }
}

@Composable
private fun ListNameField(
    text: String, onChange: (String) -> Unit, search: Boolean,
    onDone: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true
) {
    val p = ThemeState.palette
    val secondary = p.textSecondary.readableOn(p.surfaceVariant)
    val hint = if (search) "목록 검색" else "목록 이름"
    val keyboard = LocalSoftwareKeyboardController.current
    Row(modifier.fillMaxWidth().heightIn(min = 50.dp).clip(RoundedCornerShape(14.dp))
        .background(p.surfaceVariant).padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (search) {
            Icon(Icons.Outlined.Search, null, tint = secondary, modifier = Modifier.size(21.dp))
            Spacer(Modifier.width(10.dp))
        }
        BasicTextField(
            value = text, onValueChange = onChange, enabled = enabled, singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = p.textPrimary.readableOn(p.surfaceVariant)),
            cursorBrush = SolidColor(ThemeState.accentColor.readableOn(p.surfaceVariant)),
            keyboardOptions = KeyboardOptions(imeAction = if (search) ImeAction.Search else ImeAction.Done),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }, onDone = { onDone() }),
            modifier = Modifier.weight(1f).semantics { contentDescription = hint }.padding(vertical = 12.dp),
            decorationBox = { inner ->
                Box {
                    if (text.isEmpty()) Text(hint, color = secondary, style = MaterialTheme.typography.bodyLarge)
                    inner()
                }
            }
        )
        if (text.isNotEmpty()) IconButton(onClick = { onChange("") }, enabled = enabled) {
            Icon(Icons.Outlined.Close, if (search) "검색어 지우기" else "이름 지우기",
                tint = secondary, modifier = Modifier.size(18.dp))
        } else Spacer(Modifier.width(12.dp))
    }
}

@Composable
private fun NewListForm(
    initialName: String,
    lists: List<TaskList>,
    busy: MutableState<Boolean>,
    onCreate: suspend (TaskList) -> String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit
) {
    val p = ThemeState.palette
    val accent = ThemeState.accentColor.readableOn(p.surface)
    var saving by busy
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    var name by rememberSaveable { mutableStateOf(initialName) }
    var error by remember { mutableStateOf(false) }
    val trimmed = name.trim()
    val duplicate = trimmed == "기본함" || lists.any { it.name.trim().equals(trimmed, ignoreCase = true) }
    val valid = trimmed.isNotEmpty() && !duplicate && trimmed.length <= 512
    fun save() {
        if (!valid || saving) return
        saving = true
        error = false
        scope.launch {
            val id = try {
                onCreate(TaskList(name = trimmed, sortOrder = System.currentTimeMillis()))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ""
            }
            saving = false
            if (id.isBlank()) error = true else onPick(id)
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("목록 추가", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        ListNameField(name, { name = it; error = false }, search = false,
            onDone = ::save, modifier = Modifier.focusRequester(focus), enabled = !saving)
        val message = when {
            error -> "저장하지 못했어요. 다시 시도해 주세요."
            duplicate -> "이미 있는 목록 이름이에요."
            trimmed.length > 512 -> "목록 이름은 512자까지 입력할 수 있어요."
            else -> null
        }
        if (message != null) Text(message, Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.bodyMedium, color = OverdueRed.readableOn(p.surface))
        Spacer(Modifier.height(16.dp))
        Row(Modifier.align(Alignment.End)) {
            TextButton(onClick = onDismiss, enabled = !saving) {
                Text("취소", color = p.textSecondary.readableOn(p.surface))
            }
            TextButton(onClick = ::save, enabled = valid && !saving,
                colors = ButtonDefaults.textButtonColors(contentColor = accent)) {
                Text(if (saving) "저장 중" else "추가", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
