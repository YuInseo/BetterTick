package com.bettertick.ui.screens.tasks.components

import android.text.TextUtils
import android.webkit.WebView
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettertick.data.model.*
import com.bettertick.ui.theme.TextPrimary
import com.bettertick.ui.theme.TextSecondary

@Composable
internal fun RichDocumentBlock(block: TaskMemo, sources: List<TaskMemo>, path: List<String>,
    pages: (suspend () -> List<Pair<String, String>>)?, workspace: NoteWorkspace?, openPage: (String) -> Unit,
    update: (TaskMemo) -> Unit, canInsert: Boolean, insert: (String, String) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    when (block.kind) {
        NoteBlockKind.AUDIO, NoteBlockKind.VIDEO, NoteBlockKind.PDF -> DocumentMedia(block, update)
        NoteBlockKind.BOOKMARK -> {
            if (isWebUrl(block.text)) NoteLinkCard(block.text)
            TextButton({ editing = true }) { Text(if (block.text.isBlank()) "북마크 추가" else "주소 편집") }
            if (editing) NotePrompt("북마크 주소", block.text, { editing = false }) {
                if (isWebUrl(it.trim())) update(block.copy(text = it.trim()))
            }
        }
        NoteBlockKind.BREADCRUMB -> Text(path.joinToString("  ›  "), color = TextSecondary, fontSize = 14.sp,
            modifier = Modifier.padding(vertical = 8.dp))
        NoteBlockKind.BUTTON -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton({ insert(if (block.sourceId == "text") NoteBlockKind.TEXT else NoteBlockKind.TODO, block.option) },
                    enabled = canInsert) { Text(block.text.ifBlank { "체크리스트 추가" }) }
                NoteAction(Icons.Outlined.Settings, "버튼 설정") { editing = true }
            }
            if (editing) {
                var draft by remember { mutableStateOf(block) }
                AlertDialog(onDismissRequest = { editing = false }, title = { Text("버튼 설정") }, text = {
                    Column {
                        OutlinedTextField(draft.text, { draft = draft.copy(text = it) }, label = { Text("버튼 이름") })
                        NoteChoice(if (draft.sourceId == "text") "텍스트 추가" else "체크리스트 추가",
                            listOf("text" to "텍스트 추가","todo" to "체크리스트 추가")) { draft = draft.copy(sourceId = it) }
                        OutlinedTextField(draft.option, { draft = draft.copy(option = it) }, label = { Text("추가할 내용") })
                    }
                }, confirmButton = { TextButton({ update(draft); editing = false }) { Text("저장") } },
                    dismissButton = { TextButton({ editing = false }) { Text("취소") } })
            }
        }
        NoteBlockKind.SYNCED -> {
            var browse by remember { mutableStateOf(false) }
            val external = block.sourcePageId.isNotEmpty()
            val pageSources = sourcePages(workspace, external || browse)
            val original = if (external) pageSources.find { it.id == block.sourcePageId }?.memos
                ?.find { it.id == block.sourceId && it.kind == NoteBlockKind.SYNCED && it.sourceId.isEmpty() && it.day.isBlank() }
                else if (block.sourceId.isEmpty()) block else sources.find { it.id == block.sourceId }
            val candidates = sources.filter { it.id != block.id && it.kind == NoteBlockKind.SYNCED && it.sourceId.isEmpty() }
            if (original != null) OutlinedTextField(original.text, { update(original.copy(text = it)) },
                readOnly = external, modifier = Modifier.fillMaxWidth(), label = { Text("동기화 텍스트") })
            else Text("이 페이지에서 원본을 찾을 수 없어요.", color = TextSecondary)
            val referenced = sources.any { it.kind == NoteBlockKind.SYNCED && it.sourceId == block.id }
            if (external) TextButton({ openPage(block.sourcePageId) }) { Text("원본에서 편집") }
            if (!referenced && workspace != null) {
                TextButton({ browse = !browse }) { Text("다른 페이지에서 찾기") }
                if (browse) PageSourceList(pageSources, NoteBlockKind.SYNCED) { page, memo ->
                    update(block.copy(sourceId = memo.id, sourcePageId = page.id))
                    browse = false
                }
            }
            if (!referenced) NoteChoice("동기화 원본", listOf("" to "독립 블록") + candidates.map {
                it.id to it.text.take(40).ifBlank { "빈 동기화 블록" }
            }) { update(block.copy(sourceId = it, sourcePageId = "", text = if (it.isEmpty()) original?.text.orEmpty() else block.text)) }
        }
        NoteBlockKind.PAGE_LINK -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton({ if (block.pageId.isBlank()) editing = true else openPage(block.pageId) }) {
                    Text(block.text.ifBlank { "페이지 연결" })
                }
                NoteAction(Icons.Outlined.Link, "페이지 선택") { editing = true }
            }
            if (editing) {
                var choices by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
                var failed by remember { mutableStateOf(false) }
                var query by remember { mutableStateOf("") }
                LaunchedEffect(Unit) {
                    choices = if (pages == null) sources.filter { it.kind == NoteBlockKind.PAGE }.map { it.pageId to it.text }
                        else try { pages() } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (_: Exception) { failed = true; emptyList() }
                }
                AlertDialog(onDismissRequest = { editing = false }, title = { Text("페이지 선택") }, text = {
                    Column {
                        OutlinedTextField(query, { query = it }, label = { Text("페이지 검색") })
                        if (choices == null) CircularProgressIndicator()
                        if (choices?.isEmpty() == true) Text(if (failed) "페이지를 불러오지 못했어요." else "연결할 페이지가 없어요.")
                        androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 320.dp)) {
                            val matches = choices.orEmpty().filter { it.second.contains(query, true) }
                            items(matches.size) { i -> val (id, title) = matches[i]
                                TextButton({ update(block.copy(pageId = id, text = title)); editing = false }) { Text(title) }
                            }
                        }
                    }
                }, confirmButton = { TextButton({ editing = false }) { Text("닫기") } })
            }
        }
        NoteBlockKind.EQUATION -> {
            if (block.text.isNotBlank()) EquationPreview(block.text)
            TextButton({ editing = true }) { Text(if (block.text.isBlank()) "+ 수식" else "수식 편집") }
            if (editing) NotePrompt("LaTeX 수식", block.text, { editing = false }) { update(block.copy(text = it)) }
        }
    }
}

@Suppress("SetJavaScriptEnabled")
@Composable
private fun EquationPreview(formula: String) {
    val color = TextPrimary.toArgb() and 0xffffff
    val html = remember(formula, color) {
        """<meta name="viewport" content="width=device-width, initial-scale=1"><meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'self' 'unsafe-inline'; style-src 'unsafe-inline'">
        <body style="color:#%06x"><pre id="math">%s</pre><script src="katex.min.js"></script>
        <script>const el=document.getElementById('math');katex.render(el.textContent,el,{output:'mathml',displayMode:true,trust:false,throwOnError:false});</script></body>"""
            .format(color, TextUtils.htmlEncode(formula))
    }
    AndroidView(factory = { context -> WebView(context).apply {
        settings.javaScriptEnabled = true
        settings.allowContentAccess = false
        settings.allowFileAccess = false
        settings.blockNetworkLoads = true
        setBackgroundColor(android.graphics.Color.TRANSPARENT)
    } }, modifier = Modifier.fillMaxWidth().height(90.dp), onRelease = { it.destroy() }, update = {
        if (it.tag != html) {
            it.tag = html
            it.loadDataWithBaseURL("file:///android_asset/equations/", html, "text/html", "UTF-8", null)
        }
    })
}
