package com.bettertick.ui.screens.calendar.photos

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.bettertick.ui.theme.ThemeState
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
internal fun ZoomablePhoto(model: Any?, description: String, zoom: PhotoZoom) {
    val scope = rememberCoroutineScope()
    val ink = ThemeState.palette.textPrimary
    val request = remember(model) {
        if (model is ImageRequest) model.newBuilder().size(Size.ORIGINAL).build() else model
    }
    Box(Modifier.fillMaxSize().clipToBounds().onSizeChanged { zoom.layout(size = it) }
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
    ) {
        SubcomposeAsyncImage(model = request, contentDescription = description, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = zoom.scale
                scaleY = zoom.scale
                translationX = zoom.offset.x
                translationY = zoom.offset.y
            },
            onSuccess = { result ->
                val drawable = result.result.drawable
                if (drawable.intrinsicWidth > 0 && drawable.intrinsicHeight > 0) {
                    zoom.layout(aspect = drawable.intrinsicWidth.toFloat() / drawable.intrinsicHeight)
                }
            },
            loading = { Box(contentAlignment = Alignment.Center) { CircularProgressIndicator(color = ink) } },
            error = { Box(contentAlignment = Alignment.Center) {
                Text("사진을 열지 못했어요. Drive를 새로고침해 주세요.", color = ink, modifier = Modifier.padding(24.dp))
            } })
    }
}
