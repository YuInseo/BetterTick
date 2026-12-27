package com.bettertick.ui.screens.tasks.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileMoveRtl
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bettertick.data.model.Task
import com.bettertick.data.model.usesWorkPresentation
import com.bettertick.ui.screens.tasks.SwipeAction
import com.bettertick.ui.screens.tasks.TaskListPrefs
import com.bettertick.ui.theme.DarkBackground
import com.bettertick.ui.theme.DarkCard
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.TickPalette
import com.bettertick.ui.theme.labelFill
import com.bettertick.ui.theme.readableOn
import com.bettertick.ui.theme.saturdayInk
import com.bettertick.ui.theme.sundayInk
import java.time.LocalDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Task row with TickTick-style swipe buttons on both sides. Which buttons
 * appear is set in 설정 > 스와이프 동작 ([TaskListPrefs.swipeRight] /
 * [TaskListPrefs.swipeLeft]); an action whose callback is null is skipped.
 *
 * The row follows the finger directly during the drag, then
 * snaps closed, or fully open on the dragged side when released past 40%.
 */
@Composable
fun SwipeableTaskItem(
    task: Task,
    onToggleComplete: () -> Unit,
    onClick: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
    onReschedule: () -> Unit,
    modifier: Modifier = Modifier,
    overrideDate: LocalDate? = null,
    listName: String = "기본함",
    resolvedTags: List<com.bettertick.data.model.Tag> = emptyList(),
    /** Fill behind the sliding row — page background in plain lists
     *  (TickTick style), card color when the row sits inside a card. */
    rowBackground: Color = DarkBackground,
    onLongClick: (() -> Unit)? = null,
    onPin: (() -> Unit)? = null,
    onWontDo: (() -> Unit)? = null,
    onToggleLeave: ((LocalDate, String) -> Unit)? = null,
    showLeaveChips: Boolean = true,
    onVariableUpdate: ((Task) -> Unit)? = null,
    memoDay: LocalDate? = overrideDate,
    onStatusAction: ((com.bettertick.data.model.TaskStatusAction) -> Unit)? = null
) {
    fun handler(a: SwipeAction): (() -> Unit)? = when (a) {
        SwipeAction.NONE -> null
        // 근무 일정 has no completion — 병가/지휴 chips replace it.
        SwipeAction.COMPLETE -> if (task.usesWorkPresentation()) null else onToggleComplete
        SwipeAction.DATE -> onReschedule
        SwipeAction.MOVE -> onMove
        SwipeAction.DELETE -> onDelete
        SwipeAction.PIN -> onPin
        SwipeAction.WONT_DO -> onWontDo
    }
    val startActions = TaskListPrefs.swipeRight.filter { handler(it) != null }
    val endActions = TaskListPrefs.swipeLeft.filter { handler(it) != null }

    val actionWidth = 56.dp
    val density = LocalDensity.current
    val startWidthPx = with(density) { (actionWidth * startActions.size).toPx() }
    val endWidthPx = with(density) { (actionWidth * endActions.size).toPx() }

    var offset by remember(task.id, startWidthPx, endWidthPx) { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    var settling by remember { mutableStateOf<Job?>(null) }
    fun settle(to: Float) {
        settling?.cancel()
        if (offset == to) return
        settling = scope.launch {
            animate(offset, to, animationSpec = tween(160)) { value, _ -> offset = value }
        }
    }

    val cozyCard = ThemeState.styleSkin.isCozy && rowBackground == DarkBackground
    val side by remember(task.id, startWidthPx, endWidthPx) { derivedStateOf { offset.compareTo(0f) } }
    // Keep closed rows out of the extra swipe layer during ordinary vertical scroll.
    val motion = if (side == 0) Modifier else Modifier.graphicsLayer {
        val reveal = if (offset < 0f && endWidthPx > 0f) -offset / endWidthPx else 0f
        alpha = ((.76f - reveal) / .4f).coerceIn(0f, 1f)
        // An invisible checkbox must not intercept taps on the compact title.
        translationX = if (alpha == 0f) -size.width else offset
    }
    Box(
        modifier = modifier.fillMaxWidth().then(if (side != 0) Modifier.clipToBounds() else Modifier)
            .then(if (cozyCard) Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                .clip(RoundedCornerShape(16.dp)) else Modifier)
            .pointerInput(task.id, startWidthPx, endWidthPx) {
                detectHorizontalDragGestures(
                    onDragStart = { settling?.cancel() },
                    onDragEnd = {
                        settle(when {
                            offset > startWidthPx * .4f -> startWidthPx
                            offset < -endWidthPx * .4f -> -endWidthPx
                            else -> 0f
                        })
                    },
                    onDragCancel = { settle(0f) },
                    onHorizontalDrag = { change, delta ->
                        // Own the row gesture before the parent calendar can page.
                        change.consume()
                        offset = (offset + delta).coerceIn(-endWidthPx, startWidthPx)
                    }
                )
            }
    ) {
        // Button strips under the row; matchParentSize() makes them as tall
        // as the TaskItem sibling (fillMaxHeight collapses inside LazyColumn).
        // Hide the actions when closed so their colours cannot bleed through rounded edges.
        if (side != 0) Row(Modifier.matchParentSize(), verticalAlignment = Alignment.CenterVertically) {
            if (side < 0) {
                // Keep the task identifiable beside the actions, even when its metadata slid away.
                Text(
                    task.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall, color = ThemeState.palette.textPrimary,
                    modifier = Modifier.weight(1f)
                        .graphicsLayer { alpha = ((-offset / endWidthPx - .76f) / .24f).coerceIn(0f, 1f) }
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClickLabel = "메뉴 닫기") { settle(0f) }
                        .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
                )
            }
            val actions = if (side > 0) startActions else endActions
            actions.forEach { a ->
                SwipeActionButton(
                    icon = a.icon(task), tint = a.tint(ThemeState.palette, ThemeState.accentColor),
                    width = actionWidth,
                    label = when {
                        !task.repeatRule.isNullOrBlank() && a == SwipeAction.DATE -> "날짜 · 이날만"
                        !task.repeatRule.isNullOrBlank() && a == SwipeAction.MOVE -> "목록 이동 · 반복 전체"
                        a == SwipeAction.COMPLETE && task.isCompleted -> "완료 취소"
                        a == SwipeAction.COMPLETE && task.isAbandoned -> "다시 열기"
                        a == SwipeAction.PIN && task.isPinned -> "고정 해제"
                        else -> a.label
                    },
                    onClick = {
                        settle(0f)
                        handler(a)?.invoke()
                    }
                )
            }
        }

        Box(
            modifier = motion
                .fillMaxWidth()
                .background(if (cozyCard) DarkCard else rowBackground)
        ) {
            TaskItem(
                task = task,
                onToggleComplete = onToggleComplete,
                onClick = onClick,
                overrideDate = overrideDate,
                memoDay = memoDay,
                listName = listName,
                resolvedTags = resolvedTags,
                onLongClick = onLongClick,
                onVariableUpdate = onVariableUpdate,
                onToggleLeave = onToggleLeave,
                showLeaveChips = showLeaveChips,
                onStatusAction = onStatusAction
            )
        }
    }
}

private fun SwipeAction.icon(task: Task): ImageVector = when (this) {
    SwipeAction.COMPLETE -> Icons.Outlined.Check
    SwipeAction.DATE -> Icons.Outlined.CalendarMonth
    SwipeAction.MOVE -> Icons.Outlined.DriveFileMoveRtl
    SwipeAction.PIN -> if (task.isPinned) Icons.Outlined.PushPin else Icons.Filled.PushPin
    SwipeAction.WONT_DO -> Icons.Outlined.Block
    SwipeAction.DELETE -> Icons.Outlined.Delete
    SwipeAction.NONE -> Icons.Outlined.Check
}

internal fun SwipeAction.tint(palette: TickPalette, accent: Color): Color = when (this) {
    SwipeAction.COMPLETE, SwipeAction.DATE, SwipeAction.PIN -> accent
    SwipeAction.MOVE -> palette.saturdayInk
    SwipeAction.DELETE -> palette.sundayInk
    SwipeAction.WONT_DO -> palette.textSecondary
    SwipeAction.NONE -> Color.Transparent
}

@Composable
private fun SwipeActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    width: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    val fill = ThemeState.palette.labelFill(tint)
    // Centre a single circular target even in a tall card with notes.
    Box(
        modifier = Modifier.width(width).fillMaxHeight(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.sizeIn(maxWidth = 48.dp, maxHeight = 48.dp).aspectRatio(1f)
                .clip(CircleShape).background(fill).clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, label, tint = tint.readableOn(fill), modifier = Modifier.size(23.dp))
        }
    }
}
