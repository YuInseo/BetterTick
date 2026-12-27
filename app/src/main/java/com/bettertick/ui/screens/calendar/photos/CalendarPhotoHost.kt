package com.bettertick.ui.screens.calendar.photos

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.labelFill
import com.bettertick.ui.theme.readableOn

/** Only the switch and gallery consume horizontal drags. The calendar keeps its own day/week gestures. */
internal fun Modifier.photoPageSwipe(onStep: (Int) -> Unit) = pointerInput(onStep) {
    var distance = 0f
    val threshold = 42.dp.toPx()
    detectHorizontalDragGestures(
        onDragStart = { distance = 0f },
        onDragEnd = {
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
    val position by transition.animateFloat({ tween(230) }, label = "calendar slide") { if (it) 1f else 0f }
    val holder = rememberSaveableStateHolder()
    val palette = ThemeState.palette
    val accent = ThemeState.accentColor
    val bar = if (ThemeState.paletteSkin.isCozy) palette.surfaceVariant else palette.background
    Column(Modifier.fillMaxSize().background(palette.background)) {
        Row(Modifier.fillMaxWidth().background(bar).statusBarsPadding()
            .photoPageSwipe { onSelect(it > 0) }.selectableGroup(),
            horizontalArrangement = Arrangement.Center) {
            listOf(false, true).forEach { gallery ->
                val selected = gallery == showingPhotos
                val fill = if (selected) palette.labelFill(accent) else bar
                val ink = (if (selected) accent else palette.textSecondary).readableOn(fill)
                Row(Modifier.widthIn(min = 112.dp).heightIn(min = 48.dp)
                    .testTag(if (gallery) "calendar-photos" else "calendar-agenda")
                    .selectable(selected, role = Role.Tab) { onSelect(gallery) }
                    .padding(vertical = 6.dp, horizontal = 3.dp)
                    .clip(RoundedCornerShape(24.dp)).background(fill)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (gallery) Icons.Outlined.PhotoLibrary else Icons.Outlined.CalendarMonth,
                        null, Modifier.size(18.dp), tint = ink)
                    Text(if (gallery) "사진" else "일정", color = ink, style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f).clipToBounds()) {
            Box(Modifier.fillMaxSize().graphicsLayer { translationX = -position * size.width }
                .then(if (showingPhotos) Modifier.clearAndSetSemantics {} else Modifier)) { agenda() }
            if (transition.currentState || transition.targetState || transition.isRunning) {
                Box(Modifier.fillMaxSize().graphicsLayer { translationX = (1f - position) * size.width }
                    .then(if (!showingPhotos) Modifier.clearAndSetSemantics {} else Modifier)) {
                    holder.SaveableStateProvider("photos", photos)
                }
            }
        }
    }
}
