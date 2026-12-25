package com.bettertick.ui.screens.calendar.photos

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.readableOn
import coil.request.ImageRequest
import coil.size.Size
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Constrain translation to the fitted image, including portrait and landscape letterboxing. */
internal class PhotoZoom {
    var scale by mutableFloatStateOf(1f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    private var viewport = IntSize.Zero
    private var ratio = 0f
    private var animation: Job? = null

    var ready by mutableStateOf(false)
        private set

    fun show(aspect: Float) {
        layout(aspect = aspect)
        ready = true
    }

    fun reset() {
        animation?.cancel()
        ready = false
        scale = 1f
        offset = Offset.Zero
    }

    fun layout(size: IntSize = viewport, aspect: Float = ratio) {
        viewport = size
        ratio = aspect
        offset = bound(offset, scale)
    }

    private fun bound(position: Offset, zoom: Float): Offset {
        val w = viewport.width.toFloat()
        val h = viewport.height.toFloat()
        val imageW = if (ratio > 0) minOf(w, h * ratio) else w
        val imageH = if (ratio > 0) minOf(h, w / ratio) else h
        val x = ((imageW * zoom - w) / 2f).coerceAtLeast(0f)
        val y = ((imageH * zoom - h) / 2f).coerceAtLeast(0f)
        return if (zoom == 1f) Offset.Zero else Offset(position.x.coerceIn(-x, x), position.y.coerceIn(-y, y))
    }

    private fun center() = Offset(viewport.width / 2f, viewport.height / 2f)

    fun transform(factor: Float, focus: Offset, pan: Offset) {
        animation?.cancel()
        val next = (scale * factor).coerceIn(1f, 5f)
        val anchor = focus - center()
        offset = bound(anchor + (offset - anchor) * (next / scale) + pan, next)
        scale = next
    }

    fun toggle(scope: CoroutineScope, focus: Offset = center()) {
        animation?.cancel()
        val start = scale
        val target = if (scale > 1f) 1f else 2.5f
        val anchor = focus - center()
        val from = offset
        val to = bound(anchor + (from - anchor) * (target / start), target)
        animation = scope.launch {
            animate(0f, 1f, animationSpec = tween(210)) { fraction, _ ->
                scale = start + (target - start) * fraction
                offset = bound(from + (to - from) * fraction, scale)
            }
        }
    }
}

@Composable
internal fun ZoomablePhoto(
    model: Any?, description: String, zoom: PhotoZoom, onRefresh: (() -> Unit)?
) {
    var attempt by remember { mutableIntStateOf(0) }
    val request = remember(model) {
        if (model is ImageRequest) model.newBuilder().size(Size.ORIGINAL).build() else model
    }
    // Recreate only this page's painter. Coil otherwise keeps the error for an unchanged request.
    key(attempt) {
        SubcomposeAsyncImage(model = request, contentDescription = description, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().clipToBounds(),
            loading = { Box(contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) } },
            error = { PhotoLoadFailure({ attempt++ }, if (attempt > 0) onRefresh else null) },
            success = { result ->
                val drawable = result.result.drawable
                DisposableEffect(zoom, drawable) {
                    val aspect = if (drawable.intrinsicWidth > 0 && drawable.intrinsicHeight > 0)
                        drawable.intrinsicWidth.toFloat() / drawable.intrinsicHeight else 0f
                    zoom.show(aspect)
                    onDispose { zoom.reset() }
                }
                SubcomposeAsyncImageContent(Modifier.fillMaxSize().photoGestures(zoom).graphicsLayer {
                    scaleX = zoom.scale
                    scaleY = zoom.scale
                    translationX = zoom.offset.x
                    translationY = zoom.offset.y
                })
            })
    }
}

internal fun photoRetryAccent(accent: Color) = lerp(accent, Color.White, .55f).readableOn(Color.Black)

@Composable
private fun PhotoLoadFailure(retry: () -> Unit, refresh: (() -> Unit)?) {
    val accent = photoRetryAccent(ThemeState.accentColor)
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(start = 16.dp, end = 16.dp, top = 48.dp, bottom = 96.dp)
        .verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Text("사진을 열지 못했어요", color = Color.White, textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(14.dp))
        Button(onClick = retry, modifier = Modifier.heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
            shape = RoundedCornerShape(16.dp)) {
            Icon(Icons.Outlined.Refresh, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("다시 시도")
        }
        if (refresh != null) TextButton(onClick = refresh) {
            Text("사진 목록 새로고침", color = accent, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun Modifier.photoGestures(zoom: PhotoZoom): Modifier {
    val scope = rememberCoroutineScope()
    return onSizeChanged { zoom.layout(size = it) }
        .semantics { stateDescription = "${(zoom.scale * 100).toInt()}%" }
        .pointerInput(zoom) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var captured = false
                var distance = Offset.Zero
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val moving = event.changes.count { it.previousPressed && it.pressed }
                    val pan = event.calculatePan()
                    distance += pan
                    // At 1× a single finger belongs to the pager. Once pinching,
                    // keep this gesture until both fingers are up, even at 1×.
                    if (event.changes.count { it.pressed } >= 2 ||
                        zoom.scale > 1f && distance.getDistance() > viewConfiguration.touchSlop) captured = true
                    if (captured) {
                        if (moving > 0) zoom.transform(event.calculateZoom(), event.calculateCentroid(false), pan)
                        event.changes.forEach { it.consume() }
                    }
                } while (event.changes.any { it.pressed })
            }
        }
        .pointerInput(zoom) { detectTapGestures(onDoubleTap = { zoom.toggle(scope, it) }) }
}
