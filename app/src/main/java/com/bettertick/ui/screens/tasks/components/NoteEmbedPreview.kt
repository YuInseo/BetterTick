package com.bettertick.ui.screens.tasks.components

import android.net.Uri
import android.text.TextUtils
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/** Only instantiate a remote frame after the reader chooses to load it. */
@Suppress("SetJavaScriptEnabled")
@Composable
internal fun NoteEmbedPreview(url: String) {
    val address = remember(url) {
        val u = Uri.parse(url)
        if (u.scheme != "https" || u.host.isNullOrBlank() || u.userInfo != null) return@remember null
        val host = u.host.orEmpty().lowercase().removePrefix("www.")
        val segments = u.pathSegments
        when (host) {
            "youtu.be", "youtube.com", "m.youtube.com" -> {
                val id = if (host == "youtu.be") segments.firstOrNull() else u.getQueryParameter("v") ?: segments.lastOrNull()
                id?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{11}")) }?.let { "https://www.youtube-nocookie.com/embed/" + it }
            }
            "vimeo.com" -> segments.lastOrNull()?.takeIf { it.all(Char::isDigit) }?.let { "https://player.vimeo.com/video/" + it }
            "open.spotify.com" -> "https://open.spotify.com/embed/" + segments.joinToString("/")
            "figma.com" -> "https://www.figma.com/embed?embed_host=bettertick&url=" + Uri.encode(url)
            "loom.com" -> url.replace("/share/", "/embed/")
            "codepen.io" -> url.replace("/pen/", "/embed/")
            "drive.google.com" -> if (segments.take(2) == listOf("file","d") && segments.size >= 3)
                "https://drive.google.com/file/d/" + Uri.encode(segments[2]) + "/preview" else url
            else -> url
        }
    } ?: return
    var show by remember(url) { mutableStateOf(false) }
    TextButton({ show = !show }) { Text(if (show) "미리보기 닫기" else "임베드 열기") }
    if (show) key(address) {
        AndroidView(factory = { ctx -> WebView(ctx).apply {
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.javaScriptEnabled = true
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    request.isForMainFrame || request.url.scheme != "https"
            }
            val frame = TextUtils.htmlEncode(address)
            val html = """<meta name="viewport" content="width=device-width,initial-scale=1">
                <meta http-equiv="Content-Security-Policy" content="default-src 'none'; frame-src https:; style-src 'unsafe-inline'">
                <style>*{margin:0;border:0}iframe{width:100vw;height:100vh}</style>
                <iframe sandbox="allow-scripts allow-same-origin allow-presentation" referrerpolicy="no-referrer" src="$frame"></iframe>"""
            loadDataWithBaseURL("https://embed.bettertick.invalid/", html, "text/html", "UTF-8", null)
        } }, modifier = Modifier.fillMaxWidth().height(210.dp), onRelease = { it.stopLoading(); it.destroy() }, update = {})
    }
}
