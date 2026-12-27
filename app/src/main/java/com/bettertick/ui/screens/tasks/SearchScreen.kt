package com.bettertick.ui.screens.tasks

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bettertick.data.model.Tag
import com.bettertick.data.model.Task
import com.bettertick.data.model.TaskList
import com.bettertick.ui.screens.tasks.components.TaskDetailSheet
import com.bettertick.ui.screens.tasks.components.TaskItem
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.controlOn
import com.bettertick.ui.theme.labelFill
import com.bettertick.ui.theme.readableOn
import com.bettertick.ui.theme.skinHeader
import java.time.LocalDate

private const val SEARCH_PREFS = "search_prefs"

internal data class TaskSearchMatch(val task: Task, val memoDate: LocalDate? = null)

/** A match found only in an occurrence memo should open that date, not the shared note. */
internal fun Task.searchMatch(term: String, tagIdsForTerm: Set<String>): TaskSearchMatch? {
    if (term.isBlank()) return null
    fun String.matches() = contains(term, ignoreCase = true)
    if (title.matches() || notes.matches() || tagIds.any { it in tagIdsForTerm }) return TaskSearchMatch(this)
    if (repeatRule.isNullOrBlank()) return null

    val migratedLegacyMemos = memos.asSequence().map { it.id }.filter { it.startsWith("legacy-day-") }.toSet()
    val matchingDays = dayNotes.asSequence()
        .filter { (day, text) -> "legacy-day-$day" !in migratedLegacyMemos && text.matches() }
        .map { it.key } + memos.asSequence()
        .filter { it.day.isNotBlank() && it.text.matches() }
        .map { it.day }
    val date = matchingDays.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.maxOrNull()
    return date?.let { TaskSearchMatch(this, it) }
}

/** Drawer 🔍 — opens lists or tags directly, and finds tasks by title, note or tag. */
@Composable
fun SearchScreen(
    viewModel: TasksViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(SEARCH_PREFS, Context.MODE_PRIVATE) }
    var recent by remember {
        mutableStateOf(prefs.getString("recent", "").orEmpty().split("\n").filter { it.isNotBlank() })
    }
    fun saveRecent(q: String) {
        val t = q.trim()
        if (t.isEmpty()) return
        recent = (listOf(t) + recent.filter { it != t }).take(8)
        prefs.edit().putString("recent", recent.joinToString("\n")).apply()
    }

    val allTasks by viewModel.allTasks.collectAsState()
    val lists by viewModel.lists.collectAsState()
    val tags by viewModel.tags.collectAsState()
    var detailFor by remember { mutableStateOf<TaskSearchMatch?>(null) }
    TaskSearchContent(
        allTasks = allTasks, lists = lists, tags = tags, recent = recent,
        saveRecent = ::saveRecent,
        clearRecent = {
            recent = emptyList()
            prefs.edit().remove("recent").apply()
        },
        toggleComplete = { viewModel.toggleComplete(it.id, !it.isCompleted) },
        openTask = { detailFor = TaskSearchMatch(it) },
        openDatedTask = { task, day -> detailFor = TaskSearchMatch(task, day) },
        openFilter = { filter ->
            viewModel.setFilter(filter)
            onBack()
        },
        onVariableUpdate = { viewModel.updateTask(it) },
        onBack = onBack
    )

    detailFor?.let { match ->
        val task = match.task
        TaskDetailSheet(
            task = task,
            listName = lists.firstOrNull { it.id == task.listId }?.name ?: "기본함",
            onDismiss = { detailFor = null },
            onUpdateTask = { viewModel.updateTask(it); detailFor = null },
            onToggleComplete = { viewModel.toggleComplete(task.id, !task.isCompleted); detailFor = null },
            tags = tags,
            onCreateTag = { viewModel.createTag(it) },
            lists = lists,
            onDuplicate = { viewModel.duplicateTask(it) },
            occurrenceDate = match.memoDate,
            onSkipOccurrence = viewModel::skipOccurrence,
            onDelete = { viewModel.deleteTask(it.id) }
        )
    }
}

@Composable
internal fun TaskSearchContent(
    allTasks: List<Task>,
    lists: List<TaskList>,
    tags: List<Tag>,
    recent: List<String>,
    saveRecent: (String) -> Unit,
    clearRecent: () -> Unit,
    toggleComplete: (Task) -> Unit,
    openTask: (Task) -> Unit,
    openFilter: (TaskFilter) -> Unit,
    onVariableUpdate: ((Task) -> Unit)? = null,
    openDatedTask: (Task, LocalDate) -> Unit = { task, _ -> openTask(task) },
    onBack: () -> Unit
) {
    var input by remember { mutableStateOf(TextFieldValue()) }
    val query = input.text

    val term = query.trim()
    val folders = remember(term, lists) {
        if (term.isBlank() || term.startsWith("#")) emptyList()
        else lists.filter { it.name.contains(term, ignoreCase = true) }
    }
    val labels = remember(term, tags) {
        if (term.isBlank()) emptyList()
        else tags.filter { it.name.contains(term.removePrefix("#"), ignoreCase = true) }
    }
    val shortcuts = remember(folders, labels) {
        folders.map { TaskFilter.ByList(it.id, it.name) } + labels.map { TaskFilter.ByTag(it.id, it.name) }
    }
    var allShortcuts by remember(term) { mutableStateOf(false) }
    val results = remember(term, allTasks, labels) {
        val tagIds = labels.mapTo(hashSetOf()) { it.id }
        if (term.isBlank()) emptyList()
        else allTasks.mapNotNull { it.searchMatch(term, tagIds) }
            .sortedWith(compareBy<TaskSearchMatch> { it.task.isCompleted || it.task.isAbandoned }
                .thenByDescending { it.task.updatedAt.seconds })
    }

    val palette = ThemeState.palette
    val accent = ThemeState.accentColor
    Column(Modifier.fillMaxSize().background(palette.background).imePadding()) {
        SearchBar(input, onChange = { input = it }, submit = { saveRecent(query) }, onBack = onBack)
        when {
            query.isBlank() && recent.isNotEmpty() -> RecentSearches(recent, clearRecent) { term ->
                input = TextFieldValue(term, selection = TextRange(term.length))
            }
            results.isEmpty() && shortcuts.isEmpty() -> SearchHint(noMatch = query.isNotBlank())
            else -> LazyColumn(
                state = remember(term) { LazyListState() },
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val shown = if (allShortcuts) shortcuts else shortcuts.take(3)
                items(shown, key = { "shortcut/${it.key}" }) { filter ->
                    Row(
                        Modifier.fillMaxWidth().testTag("search-shortcut/${filter.key}")
                            .clip(RoundedCornerShape(16.dp)).background(palette.card)
                            .clickable(role = Role.Button, onClickLabel = "할 일 목록 열기") {
                                saveRecent(term)
                                openFilter(filter)
                            }
                            .heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(if (filter is TaskFilter.ByList) Icons.Outlined.Folder else Icons.Outlined.Tag,
                            null, tint = accent.controlOn(palette.card), modifier = Modifier.size(21.dp))
                        Text(filter.title, Modifier.weight(1f).padding(horizontal = 10.dp), color = palette.textPrimary,
                            style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Icon(Icons.Outlined.ChevronRight, null, tint = palette.textSecondary.controlOn(palette.card))
                    }
                }
                if (shortcuts.size > 3) item {
                    TextButton(onClick = { allShortcuts = !allShortcuts }) {
                        Text(if (allShortcuts) "바로가기 접기" else "바로가기 ${shortcuts.size - 3}개 더 보기",
                            color = accent.readableOn(palette.background))
                    }
                }
                if (results.isNotEmpty()) item {
                    Row(
                        Modifier.padding(start = 4.dp, bottom = 4.dp).semantics(mergeDescendants = true) { heading() },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (shortcuts.isEmpty()) "검색 결과" else "할 일", style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold, color = palette.textPrimary)
                        val fill = palette.labelFill(accent)
                        Text(
                            "${results.size}개",
                            modifier = Modifier.padding(start = 8.dp).background(fill, CircleShape)
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = accent.readableOn(fill)
                        )
                    }
                }
                items(results, key = { it.task.id }) { result ->
                    val task = result.task
                    val memoDate = result.memoDate
                    if (memoDate != null) {
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.card)
                                .clickable(role = Role.Button, onClickLabel = "해당 날짜 메모 열기") {
                                    saveRecent(query)
                                    openDatedTask(task, memoDate)
                                }
                                .heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(task.title, style = MaterialTheme.typography.bodyLarge,
                                    color = palette.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("날짜별 메모 · ${memoDate.year}년 ${memoDate.monthValue}월 ${memoDate.dayOfMonth}일",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary.readableOn(palette.card))
                            }
                            Icon(Icons.Outlined.ChevronRight, null, tint = palette.textSecondary.controlOn(palette.card))
                        }
                    } else TaskItem(
                        task = task,
                        modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(palette.card),
                        onToggleComplete = { toggleComplete(task) },
                        onVariableUpdate = onVariableUpdate,
                        onClick = {
                            saveRecent(query)
                            openTask(task)
                        },
                        listName = lists.firstOrNull { it.id == task.listId }?.name ?: "기본함",
                        resolvedTags = task.tagIds.mapNotNull { id -> tags.firstOrNull { it.id == id } }
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchBar(
    input: TextFieldValue,
    onChange: (TextFieldValue) -> Unit,
    submit: () -> Unit,
    onBack: () -> Unit
) {
    val palette = ThemeState.palette
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val accent = ThemeState.accentColor.readableOn(palette.card)
    val secondary = palette.textSecondary.readableOn(palette.card)
    val shape = RoundedCornerShape(18.dp)
    val compact = LocalDensity.current.fontScale > 1.3f
    Row(
        Modifier.fillMaxWidth().skinHeader().padding(start = 4.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로", tint = palette.textPrimary)
        }
        Row(
            Modifier.weight(1f).background(palette.card, shape)
                .border(if (focused) 1.5.dp else 1.dp, if (focused) accent else secondary, shape),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = input,
                onValueChange = onChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submit() }),
                modifier = Modifier.weight(1f).focusRequester(focus).onFocusChanged { focused = it.isFocused }
                    .semantics { contentDescription = "할 일, 메모, 목록, 태그 검색" },
                decorationBox = { editor ->
                    Row(
                        Modifier.heightIn(min = 48.dp).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Search, null, tint = if (focused) accent else secondary,
                            modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (input.text.isEmpty()) Text(
                                if (compact) "검색" else "할 일, 메모, 목록, 태그 검색",
                                color = secondary, style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            editor()
                        }
                    }
                }
            )
            if (input.text.isNotEmpty()) {
                IconButton(onClick = {
                    onChange(TextFieldValue())
                    focus.requestFocus()
                }) {
                    Icon(Icons.Default.Close, "검색어 지우기", tint = secondary, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecentSearches(recent: List<String>, clearRecent: () -> Unit, onSelect: (String) -> Unit) {
    val palette = ThemeState.palette
    val accent = ThemeState.accentColor.controlOn(palette.card)
    val largeText = LocalDensity.current.fontScale > 1.5f
    val compact = largeText || LocalConfiguration.current.screenHeightDp < 700
    // There are at most eight terms. Let them wrap first and scroll on short screens.
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = if (compact) 2.dp else 8.dp, start = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text("최근 검색", modifier = Modifier.semantics { heading() }, color = palette.textPrimary,
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (!largeText) ThemeState.styleSkin.stickerRes?.let {
                    Image(painterResource(it), null, Modifier.padding(start = 6.dp).size(58.dp, 30.dp))
                }
            }
            TextButton(onClick = clearRecent) {
                Text("전체 지우기", color = palette.textSecondary.readableOn(palette.background),
                    style = MaterialTheme.typography.labelLarge)
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = if (compact) 0.dp else 6.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp)
        ) {
            recent.forEach { term ->
                Row(
                    modifier = Modifier.clip(CircleShape).background(palette.card)
                        .border(1.dp, palette.divider, CircleShape)
                        .clickable(role = Role.Button, onClickLabel = "다시 검색") { onSelect(term) }
                        .heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.History, null, tint = accent, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(term, color = palette.textPrimary, style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun SearchHint(noMatch: Boolean) {
    val palette = ThemeState.palette
    val accent = ThemeState.accentColor
    val sticker = ThemeState.styleSkin.stickerRes
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (!noMatch && sticker != null) {
            Image(painterResource(sticker), null, Modifier.size(112.dp, 56.dp))
        } else {
            val fill = palette.labelFill(accent)
            Icon(
                if (noMatch) Icons.Outlined.SearchOff else Icons.Default.Search, null,
                modifier = Modifier.background(fill, CircleShape).padding(14.dp).size(28.dp),
                tint = accent.readableOn(fill)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            if (noMatch) "검색 결과가 없어요" else "무엇을 찾고 있나요?",
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
            color = palette.textPrimary, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (noMatch) "다른 단어로 검색해 보세요." else "할 일이나 메모, 목록, #태그를 검색해 보세요.",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary.readableOn(palette.background), textAlign = TextAlign.Center
        )
    }
}
