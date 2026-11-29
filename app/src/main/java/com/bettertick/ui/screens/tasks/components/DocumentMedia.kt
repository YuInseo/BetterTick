package com.bettertick.ui.screens.tasks.components

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import com.bettertick.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun DocumentMedia(block: TaskMemo, update: (TaskMemo) -> Unit) {
    val context = LocalContext.current
    val pdf = block.kind == NoteBlockKind.PDF
    val audio = block.kind == NoteBlockKind.AUDIO
    val type = if (pdf) "application/pdf" else if (audio) "audio/*" else "video/*"
    val name = if (pdf) "PDF" else if (audio) "오디오" else "동영상"
    var play by remember(block.option) { mutableStateOf(false) }
    var link by remember { mutableStateOf(false) }
    var error by remember(block.option) { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            val filename = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
            update(block.copy(option = uri.toString(), text = filename ?: name))
        }.onFailure { Toast.makeText(context, "파일을 열 수 없어요.", Toast.LENGTH_SHORT).show() }
    }
    val uri = remember(block.option) { Uri.parse(block.option) }
    val readable = remember(uri) {
        (!pdf && uri.scheme == "https" && !uri.host.isNullOrBlank()) ||
            (uri.scheme == "content" && context.contentResolver.persistedUriPermissions.any { it.isReadPermission && it.uri == uri })
    }
    if (block.text.isNotBlank()) Text(block.text, maxLines = 2)
    Row {
        TextButton({ picker.launch(arrayOf(type)) }) { Text(if (block.option.isEmpty()) name + " 선택" else "파일 변경") }
        if (!pdf) TextButton({ link = true }) { Text("URL") }
        if (!pdf && readable) TextButton({ error = false; play = !play }) { Text(if (play) "닫기" else "재생") }
    }
    if (block.option.isNotBlank() && !readable) Text("이 기기에서 원본 파일을 다시 선택하세요.")
    if (error) Text("재생할 수 없는 미디어예요.")
    if (readable && pdf) key(uri) { PdfPages(uri) }
    if (readable && play && !pdf) key(uri) {
        AndroidView(factory = { ctx -> VideoView(ctx).apply {
            val controls = MediaController(ctx)
            controls.setAnchorView(this)
            setMediaController(controls)
            setOnErrorListener { _, _, _ -> error = true; play = false; true }
            setOnPreparedListener { start(); controls.show() }
            setVideoURI(uri)
        } }, modifier = Modifier.fillMaxWidth().height(if (audio) 56.dp else 192.dp), onRelease = { it.stopPlayback() }, update = {})
    }
    if (link) NotePrompt(name + " HTTPS 주소", block.option.takeIf { it.startsWith("https://") }.orEmpty(), { link = false }) {
        val remote = Uri.parse(it.trim())
        if (remote.scheme == "https" && !remote.host.isNullOrBlank()) update(block.copy(option = remote.toString(), text = remote.lastPathSegment ?: name))
        else Toast.makeText(context, "HTTPS 미디어 주소를 입력하세요.", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun PdfPages(uri: Uri) {
    val resolver = LocalContext.current.contentResolver
    var page by remember { mutableIntStateOf(0) }
    var count by remember { mutableIntStateOf(0) }
    var image by remember { mutableStateOf<Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(uri, page) {
        image = null
        failed = false
        try {
            val result = withContext(Dispatchers.IO) {
                val descriptor = requireNotNull(resolver.openFileDescriptor(uri, "r"))
                descriptor.use {
                    PdfRenderer(it).use { renderer ->
                        val bitmap = renderer.openPage(page).use { sheet ->
                            val scale = minOf(1024f / sheet.width.coerceAtLeast(1), 1440f / sheet.height.coerceAtLeast(1))
                            Bitmap.createBitmap((sheet.width * scale).toInt().coerceAtLeast(1),
                                (sheet.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888).apply {
                                eraseColor(android.graphics.Color.WHITE)
                                sheet.render(this, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            }
                        }
                        renderer.pageCount to bitmap
                    }
                }
            }
            count = result.first
            image = result.second
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { failed = true }
    }
    if (failed) Text("PDF 페이지를 표시할 수 없어요.")
    image?.let { Image(it.asImageBitmap(), "PDF " + (page + 1), Modifier.fillMaxWidth().heightIn(max = 420.dp)) }
    if (count > 1) Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        TextButton({ page-- }, enabled = page > 0) { Text("이전") }
        Text((page + 1).toString() + " / " + count)
        TextButton({ page++ }, enabled = page + 1 < count) { Text("다음") }
    }
}
