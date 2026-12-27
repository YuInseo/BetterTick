package com.bettertick.ui.screens.calendar.photos

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.screens.calendar.CalendarPrefs
import com.bettertick.ui.theme.readableOn
import com.bettertick.ui.theme.swatchInk

/** Only the switch and gallery consume horizontal drags. The calendar keeps its own day/week gestures. */
internal fun Modifier.photoPageSwipe(onStep: (Int) -> Unit) = pointerInput(onStep) {
    var distance = 0f
    detectHorizontalDragGestures(
        onDragStart = { distance = 0f },
        onDragEnd = {
            // Allow a swipe inside one half of the compact switch, even after touch slop.
            val threshold = minOf(42.dp.toPx(), size.width / 4f)
            if (distance < -threshold) onStep(1)
            if (distance > threshold) onStep(-1)
        }
    ) { _, delta -> distance += delta }
}

/** Keep the agenda mounted at its exact drag/scroll position, without loading photos offscreen. */
@Composable
internal fun CalendarPhotoHost(
    showingPhotos: Boolean, onSelect: (Boolean) -> Unit, onGalleryVisible: (Boolean) -> Unit,
    photos: @Composable () -> Unit, agenda: @Composable () -> Unit
) {
    val notify by rememberUpdatedState(onGalleryVisible)
    LaunchedEffect(showingPhotos) { notify(showingPhotos) }
    DisposableEffect(Unit) { onDispose { notify(false) } }
    val transition = updateTransition(showingPhotos, label = "calendar photos")
    val position = transition.animateFloat({ tween(230) }, label = "calendar slide") { if (it) 1f else 0f }
    val holder = rememberSaveableStateHolder()
    val focus = LocalFocusManager.current
    Column(Modifier.fillMaxSize().background(ThemeState.palette.background).statusBarsPadding().imePadding()) {
        Box(Modifier.fillMaxWidth().weight(1f).clipToBounds()) {
            Box(Modifier.fillMaxSize().graphicsLayer { translationX = -position.value * size.width }
                .then(if (showingPhotos) Modifier.clearAndSetSemantics {} else Modifier)) { agenda() }
            if (transition.currentState || transition.targetState || transition.isRunning) {
                Box(Modifier.fillMaxSize().graphicsLayer { translationX = (1f - position.value) * size.width }
                    .then(if (!showingPhotos) Modifier.clearAndSetSemantics {} else Modifier)) {
                    // A configured start view applies on fresh entry. Keep ordinary rememberSaveable
                    // restoration for rotation, and keep the old session behaviour until configured.
                    val start = CalendarPrefs.defaultPhotoLayout
                    if (start == null) holder.SaveableStateProvider("photos", photos)
                    else key(start.key) { photos() }
                }
            }
        }
        CalendarPhotoSwitch(showingPhotos, position) { next ->
            if (next != showingPhotos) {
                focus.clearFocus()
                onSelect(next)
            }
        }
    }
}

@Composable
private fun CalendarPhotoSwitch(showingPhotos: Boolean, position: State<Float>, onSelect: (Boolean) -> Unit) {
    val palette = ThemeState.palette
    val track = if (ThemeState.paletteSkin.isCozy) palette.surface else palette.surfaceVariant
    val accent = (palette.focusAccent ?: ThemeState.accentColor).readableOn(track)
    val selectedInk = accent.swatchInk.readableOn(accent)
    val inactiveInk = palette.textSecondary.readableOn(track)
    val highlightPhotos by remember(position) { derivedStateOf { position.value >= .5f } }
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val shape = RoundedCornerShape(24.dp)
    // Leave 8 dp of air beside each 48 dp floating button and align their bottom edges.
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 72.dp, end = 72.dp, bottom = 16.dp),
        contentAlignment = Alignment.Center) {
        val compact = maxWidth < 148.dp || LocalDensity.current.fontScale > 1.35f
        Box(Modifier.widthIn(max = 188.dp).fillMaxWidth().height(48.dp)
            .shadow(2.dp, shape).background(track).border(1.dp, accent.copy(alpha = .15f), shape)
            .photoPageSwipe { onSelect(it * direction > 0) }.selectableGroup()) {
            // Share the slide's animation clock. Interrupting a swipe keeps both layers aligned.
            Box(Modifier.fillMaxWidth(.5f).fillMaxHeight().graphicsLayer {
                translationX = direction * position.value * size.width
            }.padding(4.dp).background(accent, shape))
            Row(Modifier.fillMaxSize()) {
                listOf(false, true).forEach { gallery ->
                    val label = if (gallery) "사진" else "일정"
                    val highlighted = highlightPhotos == gallery
                    val ink = if (highlighted) selectedInk else inactiveInk
                    Row(Modifier.weight(1f).fillMaxHeight()
                        .testTag(if (gallery) "calendar-photos" else "calendar-agenda")
                        .clip(shape).selectable(showingPhotos == gallery, role = Role.Tab) { onSelect(gallery) },
                        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (gallery) Icons.Outlined.PhotoLibrary else Icons.Outlined.CalendarMonth,
                            if (compact) label else null, Modifier.size(if (compact) 22.dp else 18.dp), tint = ink)
                        if (!compact) Text(label, color = ink, style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                    }
                }
            }
        }
    }
}
