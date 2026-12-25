package com.bettertick.ui.screens.tasks.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettertick.data.model.*
import com.bettertick.ui.theme.TextPrimary
import com.bettertick.ui.theme.TextSecondary
import com.bettertick.ui.theme.readableOn

internal val propertyTypes = mapOf("text" to "텍스트", "number" to "숫자", "select" to "선택",
    "date" to "날짜", "check" to "체크박스", "url" to "URL")
private val layouts = mapOf("table" to "표", "list" to "목록", "board" to "보드", "gallery" to "갤러리",
    "calendar" to "캘린더", "timeline" to "타임라인", "chart" to "차트", "form" to "양식")

@Composable
internal fun NoteChoice(label: String, choices: List<Pair<String, String>>, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }, contentPadding = PaddingValues(horizontal = 6.dp)) {
            Text(label, fontSize = 13.sp, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Outlined.ExpandMore, null, Modifier.size(16.dp), tint = TextSecondary)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choices.forEach { (id, title) -> DropdownMenuItem(text = { Text(title) }, onClick = { open = false; onSelect(id) }) }
        }
    }
}

@Composable
internal fun NoteAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick, Modifier.size(36.dp)) { Icon(icon, label, Modifier.size(19.dp), tint = TextSecondary) }
}

@Composable
internal fun NotePrompt(title: String, initial: String, onClose: () -> Unit, onSave: (String) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(onDismissRequest = onClose, title = { Text(title) },
        text = { OutlinedTextField(value, { value = it }, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton({ onSave(value); onClose() }) { Text("저장") } },
        dismissButton = { TextButton(onClose) { Text("취소") } })
}

@Composable
internal fun NoteDataBlock(block: TaskMemo, sources: List<TaskMemo>, update: (TaskMemo) -> Unit,
                          workspace: NoteWorkspace?, openPage: (String) -> Unit,
                          onRemoveDatabase: () -> Unit) {
    val linked = block.kind == NoteBlockKind.LINKED || block.kind == NoteBlockKind.CHART
    val standalone = block.kind == NoteBlockKind.CHART
    val candidates = sources.filter { it.kind == NoteBlockKind.DATABASE }
    var browsePages by remember { mutableStateOf(false) }
    val external = linked && block.sourcePageId.isNotBlank()
    val pages = sourcePages(workspace, external || browsePages)
    val source = if (external) pages.firstOrNull { it.id == block.sourcePageId }?.memos
        ?.find { it.id == block.sourceId && it.kind == NoteBlockKind.DATABASE && it.day.isBlank() }
        else if (!linked || (standalone && block.sourceId.isEmpty())) block else candidates.find { it.id == block.sourceId }
    val simple = block.kind == NoteBlockKind.TABLE || block.kind == NoteBlockKind.COLUMNS
    val columnsOnly = block.kind == NoteBlockKind.COLUMNS
    var selectSource by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        if (linked && (source == null || selectSource)) {
            Text(if (block.sourceId.isBlank()) "데이터 원본" else "연결할 데이터베이스", color = TextSecondary, fontSize = 13.sp)
            if (standalone) TextButton({ update(block.copy(sourceId = "", sourcePageId = "", view = null, views = emptyList(), activeView = "")); selectSource = false }) { Text("직접 데이터 입력") }
            candidates.forEach { candidate ->
                TextButton({ update(block.copy(sourceId = candidate.id, sourcePageId = "", view = null, views = emptyList(), activeView = "")); selectSource = false }) {
                    Text(candidate.text.ifBlank { "데이터베이스" })
                }
            }
            if (workspace != null) {
                TextButton({ browsePages = !browsePages }) { Text(if (browsePages) "다른 페이지 닫기" else "다른 페이지에서 찾기") }
                if (browsePages) PageSourceList(pages, NoteBlockKind.DATABASE) { page, memo ->
                    update(block.copy(sourcePageId = page.id, sourceId = memo.id, view = null, views = emptyList(), activeView = ""))
                    selectSource = false
                    browsePages = false
                }
            }
            if (external && source == null) Text("원본이 보이지 않으면 다른 데이터베이스를 선택하세요.", color = TextSecondary, fontSize = 13.sp)
            if (candidates.isEmpty() && !external) Text("이 페이지에 데이터베이스를 추가하면 연결할 수 있어요.", color = TextSecondary, fontSize = 13.sp)
            if (selectSource && source != null) TextButton({ selectSource = false }) { Text("닫기") }
            return@Column
        }
        if (source == null) return@Column
        val currentSource by rememberUpdatedState(source)
        val grid by rememberUpdatedState(source.noteGrid())
        val defaultView = if (standalone && source == block) NoteView(metric = "value") else NoteView()
        val views = block.views.ifEmpty { listOf(NamedNoteView("default", "기본 보기", block.view ?: defaultView)) }
        val active = views.find { it.id == block.activeView } ?: views.first()
        val view = active.settings
        var viewDialog by remember { mutableStateOf("") }
        val visibleColumns = grid.columns.filterIndexed { index, prop -> simple || index == 0 || prop.id !in view.hidden }
        val layout = if (standalone) "chart" else view.layout
        var editTitle by remember { mutableStateOf(false) }
        var schema by remember { mutableStateOf<NoteProperty?>(null) }
        var editRow by remember { mutableStateOf<NoteRecord?>(null) }
        var settings by remember { mutableStateOf(false) }
        var searching by remember { mutableStateOf(false) }
        var query by remember { mutableStateOf("") }
        fun saveGrid(value: NoteGrid) {
            if (!external) update(currentSource.copy(grid = value))
        }
        fun openRecord(row: NoteRecord) { editRow = row }
        fun saveView(value: NoteView) {
            update(block.copy(view = value, activeView = active.id,
                views = views.map { if (it.id == active.id) it.copy(settings = value) else it }))
        }
        val focusManager = LocalFocusManager.current
        // Compose at most one page of cells without limiting the saved grid.
        val pageSize = 30
        var requestedPage by remember(block.id, source.id, view, query) { mutableIntStateOf(0) }
        fun newRow() {
            val row = NoteRecord(newNoteKey())
            if (simple) {
                val updated = grid.put(row)
                saveGrid(updated)
                val index = updated.records(view, query).indexOfFirst { it.id == row.id }
                if (index >= 0) requestedPage = index / pageSize
            } else editRow = row
        }
        fun editColumn(property: NoteProperty) {
            // Finish cell input before a second keyboard window takes focus.
            focusManager.clearFocus()
            schema = property
        }
        if (!simple) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(block.text.ifBlank { source.text.ifBlank { if (standalone) "차트" else "데이터베이스" } },
                    modifier = Modifier.weight(1f).clickable { editTitle = true }.padding(vertical = 5.dp),
                    fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                NoteAction(Icons.Outlined.Search, "레코드 검색") { searching = !searching; query = "" }
                NoteAction(Icons.Outlined.Tune, "보기 설정") { settings = !settings }
                if (linked) NoteAction(Icons.Outlined.Link, "원본 변경") { selectSource = true }
                if (external) NoteAction(Icons.Outlined.OpenInNew, "원본 페이지 열기") { openPage(block.sourcePageId) }
                else NoteAction(Icons.Outlined.Add, "레코드 추가", { newRow() })
                if (block.kind == NoteBlockKind.DATABASE) Box {
                    var menu by remember { mutableStateOf(false) }
                    NoteAction(Icons.Outlined.MoreHoriz, "데이터베이스 메뉴") { menu = true }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("데이터베이스 삭제", color = MaterialTheme.colorScheme.error) },
                            onClick = { menu = false; onRemoveDatabase() }
                        )
                    }
                }
            }
            if (!standalone) Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                NoteChoice(active.name, views.map { it.id to it.name } + ("add" to "+ 새 보기")) { id ->
                    if (id == "add") viewDialog = "add"
                    else update(block.copy(views = views, activeView = id, view = views.first { it.id == id }.settings))
                }
                NoteChoice(layouts[layout] ?: "표", layouts.toList()) { saveView(view.copy(layout = it)) }
            }
            if (searching) OutlinedTextField(query, { query = it }, singleLine = true, label = { Text("검색") },
                modifier = Modifier.fillMaxWidth())
            if (settings && !standalone) Row {
                TextButton({ viewDialog = "rename" }) { Text("보기 이름 변경") }
                if (views.size > 1) TextButton({ viewDialog = "delete" }) { Text("보기 삭제") }
            }
            if (settings) DataViewSettings(grid, view, { saveView(it) }, if (external) null else ({ schema = NoteProperty(newNoteKey()) }))
        }
        val rows = remember(grid, view, query) { grid.records(view, query) }
        val lastPage = (rows.size - 1).coerceAtLeast(0) / pageSize
        val page = requestedPage.coerceIn(0, lastPage)
        val pageRows = rows.drop(page * pageSize).take(pageSize)
        when {
            simple || layout == "table" -> {
                Column(Modifier.horizontalScroll(rememberScrollState())) {
                    if (!columnsOnly) Row(Modifier.height(IntrinsicSize.Min)) {
                        visibleColumns.forEach { prop ->
                            Box(Modifier.width(156.dp).fillMaxHeight().border(0.5.dp, TextSecondary.copy(alpha = 0.32f))
                                .clickable(enabled = !external) { editColumn(prop) }.padding(8.dp)) {
                                Text(prop.name, color = TextSecondary, fontSize = 14.sp)
                            }
                        }
                    }
                    pageRows.forEach { row -> key(row.id) {
                        Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.Top) {
                            visibleColumns.forEachIndexed { index, prop -> key(prop.id) {
                                val cell = Modifier.width(156.dp).fillMaxHeight()
                                    .then(if (columnsOnly) Modifier else Modifier.border(0.5.dp, TextSecondary.copy(alpha = 0.32f)))
                                if (simple) {
                                    BasicTextField(value = row.value(prop.id),
                                        onValueChange = { saveGrid(grid.put(row.copy(values = row.values + (prop.id to it)))) },
                                        textStyle = TextStyle(color = TextPrimary, fontSize = 15.sp, lineHeight = 22.sp),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = cell.testTag("cell-" + block.id + "-" + row.id + "-" + prop.id).heightIn(min = 38.dp).padding(8.dp))
                                } else Row(cell.clickable { editRow = row }.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    if (index == 0) Icon(Icons.Outlined.Description, null, Modifier.padding(end = 5.dp).size(15.dp), tint = TextSecondary)
                                    val value = row.value(prop.id)
                                    Text(if (prop.type == "check") (if (value == "true") "☑" else "☐")
                                        else value.ifBlank { if (index == 0) "제목 없음" else " " },
                                        fontSize = 14.sp, color = TextPrimary, modifier = if (index == 0) Modifier.weight(1f) else if (prop.type == "select" && value.isNotEmpty())
                                            Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f), RoundedCornerShape(4.dp)).padding(horizontal = 5.dp)
                                            else Modifier)
                                    if (index == 0) Text("열기", color = TextSecondary, fontSize = 10.sp,
                                        modifier = Modifier.padding(start = 4.dp).border(0.5.dp, TextSecondary.copy(alpha = 0.35f),
                                            RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp))
                                }
                            } }
                            if (simple) NoteAction(Icons.Outlined.MoreHoriz, "행 편집") { editRow = row }
                        }
                    } }
                }
                TableControls(page, lastPage, external, { requestedPage = it }, ::newRow,
                    { editColumn(NoteProperty(newNoteKey())) }) {
                    if (columnsOnly) NoteChoice("열 설정", grid.columns.map { it.id to it.name }) { id ->
                        grid.columns.find { it.id == id }?.let(::editColumn)
                    }
                }
            }
            layout == "chart" -> NoteChart(grid, view, rows, { saveView(it) }) { editRow = it }
            layout == "form" && external -> TextButton({ openPage(block.sourcePageId) }) { Text("원본에서 응답 작성") }
            layout == "form" -> {
                var response by remember(source.id) { mutableStateOf(NoteRecord(newNoteKey())) }
                var submitted by remember { mutableStateOf(false) }
                RecordFields(response, grid, showBody = false) { response = it; submitted = false }
                TextButton({
                    saveGrid(grid.put(response))
                    response = NoteRecord(newNoteKey())
                    submitted = true
                }, enabled = response.values.values.any(String::isNotBlank) && grid.columns.all { validCell(it, response) }) {
                    Text("응답 제출")
                }
                if (submitted) Text("응답을 저장했어요.", fontSize = 13.sp, color = TextSecondary)
            }
            else -> RecordLayout(layout, grid, rows, view, ::openRecord, if (external) null else ({ saveGrid(grid.put(it)) }))
        }
        if (viewDialog == "add" || viewDialog == "rename") {
            val adding = viewDialog == "add"
            NotePrompt(if (adding) "새 보기 이름" else "보기 이름 변경", if (adding) "" else active.name, { viewDialog = "" }) { name ->
                val saved = if (adding) NamedNoteView(newNoteKey(), name.ifBlank { "새 보기" }, view)
                    else active.copy(name = name.ifBlank { active.name })
                update(block.copy(activeView = saved.id, view = saved.settings,
                    views = if (adding) views + saved else views.map { if (it.id == saved.id) saved else it }))
            }
        }
        if (viewDialog == "delete") AlertDialog(onDismissRequest = { viewDialog = "" }, title = { Text("이 보기를 삭제할까요?") },
            confirmButton = { TextButton({
                val rest = views.filterNot { it.id == active.id }
                update(block.copy(views = rest, activeView = rest.first().id, view = rest.first().settings))
                viewDialog = ""
            }) { Text("보기 삭제") } }, dismissButton = { TextButton({ viewDialog = "" }) { Text("취소") } })
        if (editTitle) NotePrompt("블록 제목", block.text, { editTitle = false }) { update(block.copy(text = it)) }
        schema?.let { prop -> PropertyDialog(prop, grid, simple, { schema = null }, { saveGrid(it) }) }
        editRow?.let { record ->
            if (external) AlertDialog(onDismissRequest = { editRow = null }, title = { Text(record.value(grid.columns.first().id).ifBlank { "레코드" }) },
                text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                    grid.columns.forEach { Text(it.name + " · " + record.value(it.id)) }
                    if (record.body.isNotEmpty()) Text(record.body)
                } }, confirmButton = { TextButton({ editRow = null; openPage(block.sourcePageId) }) { Text("원본에서 편집") } },
                dismissButton = { TextButton({ editRow = null }) { Text("닫기") } })
            else RecordDialog(record, grid, simple, { editRow = null }, { saveGrid(grid.put(it)) },
                { saveGrid(grid.copy(rows = grid.rows.filterNot { it.id == record.id })) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TableControls(
    page: Int, lastPage: Int, readOnly: Boolean,
    onPage: (Int) -> Unit, onAddRow: () -> Unit, onAddColumn: () -> Unit,
    options: @Composable () -> Unit
) {
    val ink = MaterialTheme.colorScheme.primary.readableOn(MaterialTheme.colorScheme.surface)
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (lastPage > 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton({ onPage(page - 1) }, enabled = page > 0) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "표 이전 페이지")
                }
                Text("${page + 1}/${lastPage + 1}", fontSize = 13.sp, color = TextSecondary)
                IconButton({ onPage(page + 1) }, enabled = page < lastPage) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "표 다음 페이지")
                }
            }
        }
        if (!readOnly) Row {
            TextButton(onAddRow) { Text("+ 행", color = ink) }
            TextButton(onAddColumn) { Text("+ 열", color = ink) }
        }
        options()
    }
}

@Composable
private fun DataViewSettings(grid: NoteGrid, view: NoteView, save: (NoteView) -> Unit, add: (() -> Unit)?) {
    val columns = grid.columns.map { it.id to it.name }
    fun name(id: String) = grid.columns.find { it.id == id }?.name ?: "없음"
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NoteChoice("정렬 · " + name(view.sort), listOf("" to "없음") + columns) { save(view.copy(sort = it)) }
            if (view.sort.isNotEmpty()) TextButton({ save(view.copy(descending = !view.descending)) }) {
                Text(if (view.descending) "내림차순" else "오름차순")
            }
            if (add != null) TextButton(add) { Text("+ 속성") }
        }
        NoteChoice("필터 · " + name(view.filter), listOf("" to "없음") + columns) { save(view.copy(filter = it, match = "")) }
        if (view.filter.isNotEmpty()) OutlinedTextField(view.match, { save(view.copy(match = it)) },
            label = { Text("포함할 값") }, singleLine = true)
        if (grid.columns.size > 1) NoteChoice("표시할 열", grid.columns.drop(1).map {
            it.id to ((if (it.id in view.hidden) "☐ " else "☑ ") + it.name)
        }) { id -> save(view.copy(hidden = if (id in view.hidden) view.hidden - id else view.hidden + id)) }
        NoteChoice("그룹 · " + name(view.group), listOf("" to "자동") + columns) { save(view.copy(group = it)) }
    }
}

@Composable
private fun PropertyDialog(initial: NoteProperty, grid: NoteGrid, simple: Boolean, close: () -> Unit, save: (NoteGrid) -> Unit) {
    var name by remember(initial.id) { mutableStateOf(initial.name) }
    var type by remember(initial.id) { mutableStateOf(initial.type) }
    val existing = grid.columns.any { it.id == initial.id }
    AlertDialog(onDismissRequest = close, title = { Text(if (simple) "열 설정" else "속성 설정") }, text = {
        Column {
            OutlinedTextField(name, { name = it }, label = { Text("이름") }, singleLine = true)
            if (!simple && initial.id != grid.columns.firstOrNull()?.id)
                NoteChoice(propertyTypes[type] ?: "텍스트", propertyTypes.toList()) { type = it }
            if (existing && grid.columns.first().id != initial.id) TextButton({
                save(grid.removeColumn(initial.id)); close()
            }) { Text("열과 셀 삭제") }
        }
    }, confirmButton = { TextButton({
        val prop = initial.copy(name = name.trim(), type = type)
        save(grid.copy(columns = if (existing) grid.columns.map { if (it.id == prop.id) prop else it } else grid.columns + prop))
        close()
    }, enabled = name.isNotBlank()) { Text("저장") } }, dismissButton = { TextButton(close) { Text("취소") } })
}

@Composable
private fun RecordDialog(initial: NoteRecord, grid: NoteGrid, simple: Boolean, close: () -> Unit,
                         save: (NoteRecord) -> Unit, delete: () -> Unit) {
    var draft by remember(initial.id) { mutableStateOf(initial) }
    AlertDialog(onDismissRequest = close, title = { Text(if (simple) "행 편집" else "레코드") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RecordFields(draft, grid, showBody = !simple) { draft = it }
            if (grid.rows.any { it.id == draft.id }) TextButton({ delete(); close() }) { Text("행 삭제") }
        }
    }, confirmButton = { TextButton({ save(draft); close() }, enabled = grid.columns.all { validCell(it, draft) }) { Text("저장") } },
        dismissButton = { TextButton(close) { Text("취소") } })
}

private fun validCell(p: NoteProperty, draft: NoteRecord): Boolean {
    val v = draft.value(p.id)
    return v.isBlank() || when (p.type) {
        "number" -> v.toDoubleOrNull()?.isFinite() == true
        "date" -> runCatching { java.time.LocalDate.parse(v) }.isSuccess
        else -> true
    }
}


@Composable
private fun RecordFields(draft: NoteRecord, grid: NoteGrid, showBody: Boolean, change: (NoteRecord) -> Unit) {
    fun set(key: String, value: String) { change(draft.copy(values = draft.values + (key to value))) }
    grid.columns.forEach { prop ->
        if (prop.type == "check") Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(draft.value(prop.id) == "true", { set(prop.id, it.toString()) }); Text(prop.name)
        } else {
            OutlinedTextField(draft.value(prop.id), { set(prop.id, it) },
                label = { Text(prop.name + if (prop.type == "date") " (YYYY-MM-DD)" else "") }, isError = !validCell(prop, draft),
                modifier = Modifier.fillMaxWidth())
            if (prop.type == "select") {
                val options = grid.rows.map { it.value(prop.id) }.filter(String::isNotBlank).distinct()
                if (options.isNotEmpty()) NoteChoice("기존 선택지", options.map { it to it }) { set(prop.id, it) }
            }
        }
    }
    if (showBody) OutlinedTextField(draft.body, { change(draft.copy(body = it)) }, label = { Text("본문") })
}
