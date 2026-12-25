package com.bettertick.ui.screens.calendar.components

import com.bettertick.ui.theme.TextPrimary
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.alpha
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.bettertick.data.model.isShiftTask
import androidx.compose.material.icons.outlined.CalendarViewMonth
import androidx.compose.material.icons.outlined.ViewWeek
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import com.bettertick.ui.screens.calendar.photos.LocalCalendarAlbum
import com.bettertick.ui.screens.calendar.photos.PhotoStrip
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettertick.data.model.Tag
import com.bettertick.data.model.Task
import com.bettertick.data.model.withLeaveToggled
import com.bettertick.data.model.canNestUnder
import com.bettertick.data.model.groupedUnderParents
import com.bettertick.data.model.subtaskDepths
import com.bettertick.data.model.isSubtask
import com.bettertick.ui.screens.tasks.components.QuickDateSettingsDialog
import com.bettertick.ui.screens.tasks.components.RecurringScope
import com.bettertick.ui.screens.tasks.components.RecurringScopeDialog
import com.bettertick.ui.screens.tasks.components.RescheduleQuickPickSheet
import com.bettertick.ui.screens.tasks.components.SwipeableTaskItem
import com.bettertick.ui.screens.tasks.components.TaskDatePickerSheet
import com.bettertick.ui.screens.tasks.components.TaskDetailSheet
import com.bettertick.ui.screens.tasks.components.TaskItem
import com.bettertick.ui.theme.AbandonedBlue
import com.bettertick.ui.theme.DarkCard
import com.bettertick.ui.theme.DividerColor
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.OverdueRed
import com.bettertick.ui.theme.TextSecondary
import com.bettertick.ui.theme.TextTertiary
import com.bettertick.ui.theme.labelFill
import com.bettertick.ui.theme.plannerSecondary
import com.bettertick.ui.theme.readableOn
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Holds a task being dragged over the calendar so the parent (CalendarScreen)
 * can render a floating preview and let date cells claim it on release.
 */
data class ActiveDrag(
    val task: Task,
    val startOffset: androidx.compose.ui.geometry.Offset,
    val currentOffset: androidx.compose.ui.geometry.Offset
)

/**
 * Inline task list for the selected calendar date.
 *
 * Active tasks render in the top card; completed + abandoned tasks appear
 * below in a muted "완료" section. Long-press on any row opens an action
 * sheet (상단 고정 / 공유 / 계획 취소 / 삭제). Long-press + drag emits a
 * floating preview that the caller can handle — drop on a date cell moves
 * the task's due date.
 */
@Composable
fun SelectedDatePanel(
    tasks: List<Task>,
    selectedDate: LocalDate,
    onToggleComplete: (Task) -> Unit,
    onTaskClick: (Task) -> Unit,
    modifier: Modifier = Modifier,
    detailListName: (Task) -> String = { "기본함" },
    onUpdateTask: (Task) -> Unit = {},
    onAbandon: (Task) -> Unit = {},
    onUnabandon: (Task) -> Unit = {},
    onDelete: (Task) -> Unit = {},
    onSkipOccurrence: (Task, LocalDate) -> Unit = { _, _ -> },
    onDragTaskUpdate: (ActiveDrag?) -> Unit = {},
    onDragTaskRelease: (Task) -> Unit = {},
    /** Drag released inside the list — new top-to-bottom ids for the day. */
    onReorder: (List<String>) -> Unit = {},
    /** Checkbox long-press: 완료 / 취소됨 / 내일로 미루기 (task, action). */
    onStatusAction: (Task, com.bettertick.data.model.TaskStatusAction) -> Unit = { _, _ -> },
    /** Dropped onto the middle of another row: nest (child, parent). */
    onNest: (Task, Task) -> Unit = { _, _ -> },
    /** Subtask dragged out of its parent's group (or 분리): (child, day). */
    onUnnest: (Task, LocalDate) -> Unit = { _, _ -> },
    tags: List<Tag> = emptyList(),
    onCreateTag: suspend (String) -> String = { "" },
    onShowMonth: (() -> Unit)? = null,
    onShowWeek: (() -> Unit)? = null,
    onShowDay: (() -> Unit)? = null,
    headingModifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now()
) {
    val cozy = ThemeState.styleSkin.isCozy
    val listPadding = remember { PaddingValues(vertical = 0.dp) }
    val shape = RoundedCornerShape(if (cozy) 16.dp else 18.dp)

    // Subtasks sit right under their parent.
    // Whole families stay together: a group (a top task and everything under
    // it) keeps its own card while any of it is unfinished — its finished
    // subtasks show checked in place — and moves to 완료 & 포기 only when all
    // of it is finished, still nested.
    val families: List<List<Task>> = remember(tasks) {
        val tree = tasks.groupedUnderParents()
        val depthOf = tree.subtaskDepths()
        val out = mutableListOf<MutableList<Task>>()
        tree.forEach { t -> if ((depthOf[t.id] ?: 0) == 0 || out.isEmpty()) out += mutableListOf(t) else out.last() += t }
        out
    }
    fun finished(t: Task) = t.isCompleted || t.isAbandoned
    val activeFamilies = remember(families) { families.filter { family -> family.any { !finished(it) } } }
    val active = remember(activeFamilies) { activeFamilies.flatten() }
    val done = remember(families) { families.filter { f -> f.all { finished(it) } }.flatten() }
    val doneDepths = remember(done) { done.subtaskDepths() }

    var rescheduleFor by remember { mutableStateOf<Task?>(null) }
    var datePickerFor by remember { mutableStateOf<Task?>(null) }
    var detailFor by remember { mutableStateOf<Task?>(null) }
    var actionsFor by remember { mutableStateOf<Task?>(null) }
    var showQuickDateSettings by remember { mutableStateOf(false) }
    // Pending delete on a recurring task — routed through the scope dialog
    // so the user picks between skipping this occurrence vs deleting the
    // whole series.
    var recurringDeleteFor by remember { mutableStateOf<Task?>(null) }

    // Drag-to-reorder: row / list bounds in root space, plus the live drag.
    val rowBounds = remember { mutableStateMapOf<String, Rect>() }
    var listBounds by remember { mutableStateOf<Rect?>(null) }
    var localDrag by remember { mutableStateOf<ActiveDrag?>(null) }
    // Always the task as it is now (the drag payload can be an older copy,
    // e.g. still nested right after it was unlinked).
    val activeIndexById = remember(active) { active.withIndex().associate { (i, task) -> task.id to i } }
    val draggedIndex = localDrag?.task?.id?.let(activeIndexById::get) ?: -1
    val dragged = active.getOrNull(draggedIndex)
    val depths = remember(active) { active.subtaskDepths() }
    val descendants = remember(active, depths) {
        descendantCounts(IntArray(active.size) { depths[active[it].id] ?: 0 })
    }
    val endOfBranch = if (draggedIndex < 0) -1 else draggedIndex + descendants[draggedIndex] + 1
    val draggedBranch = if (draggedIndex < 0) emptyList() else active.subList(draggedIndex, endOfBranch)
    val others = remember(active, draggedIndex, endOfBranch) {
        if (draggedIndex < 0) active else active.take(draggedIndex) + active.drop(endOfBranch)
    }
    // Over the middle of a row = nest under it; near a row's edge = reorder.
    val nestTarget: Task? = localDrag?.currentOffset?.let { p ->
        if (dragged == null || listBounds?.contains(p) != true) null
        else others.firstOrNull { t ->
            val r = rowBounds[t.id] ?: return@firstOrNull false
            val band = r.height * 0.28f
            r.contains(p) && p.y > r.top + band && p.y < r.bottom - band && dragged.canNestUnder(t, tasks)
        }
    }
    // Dragging a subtask shows a 분리 zone under the list; dropping there or
    // anywhere below the list lets it go.
    val draggingSubtask = dragged?.isSubtask == true
    var unnestZone by remember { mutableStateOf<Rect?>(null) }
    val overUnnestZone = draggingSubtask && localDrag?.currentOffset?.let { p ->
        unnestZone?.contains(p) == true || listBounds?.let { p.y > it.bottom } == true
    } == true
    val insertAt: Int? = localDrag?.currentOffset?.let { p ->
        val viewport = listBounds
        if (dragged == null || nestTarget != null || viewport?.contains(p) != true) null
        else {
            val visible = others.mapIndexedNotNull { index, task ->
                rowBounds[task.id]?.takeIf { viewport.overlaps(it) }?.let { index to it.center.y }
            }
            visible.firstOrNull { (_, midpoint) -> p.y <= midpoint }?.first
                ?: visible.lastOrNull()?.first?.plus(1)
        }
    }
    // An insertion immediately before a top-level card (or after the last
    // card) belongs to the outer list, even when the preceding row is a subtask.
    val dropParent: Task? = insertAt?.let { idx ->
        val d = dragged ?: return@let null
        val above = others.getOrNull(idx - 1) ?: return@let null
        val below = others.getOrNull(idx) ?: return@let null
        if ((depths[below.id] ?: 0) == 0) return@let null
        val target = if (below.parentId == above.id) above
            else others.firstOrNull { it.id == below.parentId }
        target?.takeIf { d.parentId == it.id || d.canNestUnder(it, tasks) }
    }
    // 하위 할일 접기: subtasks of a collapsed parent are hidden (shown again
    // while dragging, so reorder / nest still sees the whole family).
    val collapsed = com.bettertick.ui.screens.calendar.CalendarPrefs.collapsedParents
    val byId = remember(active) { active.associateBy { it.id } }
    fun hiddenByCollapse(t: Task): Boolean {
        var parent = byId[t.parentId]
        var guard = 0
        while (parent != null && guard++ < 16) {
            if (parent.id in collapsed) return true
            parent = byId[parent.parentId]
        }
        return false
    }
    val isDragging = localDrag != null
    val shown = remember(active, byId, collapsed, isDragging) {
        if (isDragging || collapsed.isEmpty()) active else active.filterNot { hiddenByCollapse(it) }
    }
    var reorderDrag by remember(selectedDate) { mutableStateOf<ActiveDrag?>(null) }
    fun reorderDestination(drag: ActiveDrag): Int? {
        val viewport = listBounds ?: return null
        if (!viewport.contains(drag.currentOffset)) return null
        val targets = activeFamilies.filterNot { it.first().id == drag.task.id }
        val visible = targets.mapIndexedNotNull { index, family ->
            val bounds = family.mapNotNull { rowBounds[it.id] }.filter { viewport.overlaps(it) }
            if (bounds.isEmpty()) null else index to (bounds.first().top + bounds.last().bottom) / 2
        }
        return visible.firstOrNull { (_, midpoint) -> drag.currentOffset.y < midpoint }?.first
            ?: visible.lastOrNull()?.first?.plus(1)
    }
    val movingFamily = reorderDrag?.task?.id?.let { id -> activeFamilies.firstOrNull { it.first().id == id } }
    val otherFamilies = if (movingFamily == null) activeFamilies else activeFamilies.filterNot { it == movingFamily }
    val destination = reorderDrag?.let(::reorderDestination)
    val beforeId = destination?.let { otherFamilies.getOrNull(it)?.first()?.id }
    val afterId = if (destination == otherFamilies.size) {
        otherFamilies.lastOrNull()?.lastOrNull { !hiddenByCollapse(it) }?.id
    } else null

    val tagsById = remember(tags) { tags.associateBy { it.id } }
    val insertBeforeId = insertAt?.let { others.getOrNull(it)?.id }
    val insertAfterId = if (insertAt == others.size) others.lastOrNull()?.id else null

    val album = LocalCalendarAlbum.current
    val photos = album?.byDay?.get(selectedDate).orEmpty()
    Column(modifier = modifier.fillMaxWidth()) {
        SelectedDateHeading(selectedDate, today, onShowMonth, onShowWeek, onShowDay, headingModifier)

        // Each root and its descendants form one card. Keep row-level lazy keys
        // and drag bounds so crossing a card gap still supports reorder/nesting.
        Column(
            modifier = Modifier
                .padding(horizontal = if (cozy) 12.dp else 8.dp)
                .fillMaxWidth()
                // Bounded so the list scrolls instead of running off the bottom.
                .weight(1f, fill = false)
        ) {
            if (active.isEmpty() && done.isEmpty() && photos.isEmpty()) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    // Reserve space below the card so its last line can scroll clear of both actions.
                    val compact = maxHeight < 220.dp + with(LocalDensity.current) { 44.sp.toDp() }
                    EmptyState(
                        compact = compact,
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 76.dp)
                            .background(DarkCard, shape)
                            .padding(horizontal = 12.dp, vertical = if (compact) 12.dp else 24.dp)
                    )
                }
            } else {
                val agendaState = rememberLazyListState()
                // Drive can finish loading after the first task is already anchored at the top.
                LaunchedEffect(selectedDate, photos.isNotEmpty()) {
                    if (photos.isNotEmpty() && agendaState.firstVisibleItemIndex == 1 &&
                        agendaState.firstVisibleItemScrollOffset == 0) agendaState.scrollToItem(0)
                }
                LazyColumn(
                    state = agendaState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { c ->
                            val pos = c.positionInRoot()
                            listBounds = Rect(pos.x, pos.y, pos.x + c.size.width, pos.y + c.size.height)
                        },
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                    contentPadding = listPadding
                ) {
                    if (album != null && photos.isNotEmpty()) {
                        item(key = "photos-$selectedDate") {
                            Box(headingModifier) { PhotoStrip(photos, album) }
                        }
                    }
                    itemsIndexed(shown, key = { _, task -> task.id }, contentType = { _, _ -> "active-task" }) { activeIdx, task ->
                        DisposableEffect(task.id) {
                            onDispose { rowBounds.remove(task.id) }
                        }
                        val taskTags = remember(task.tagIds, tagsById) { task.tagIds.mapNotNull(tagsById::get) }
                        val lineAbove = task.id == insertBeforeId
                        val lineBelow = task.id == insertAfterId
                        val depth = depths[task.id] ?: 0
                        val nestedRow = depth > 0
                        val firstNested = nestedRow &&
                            (shown.getOrNull(activeIdx - 1)?.let { depths[it.id] ?: 0 } ?: 0) == 0
                        val lastNested = nestedRow &&
                            (shown.getOrNull(activeIdx + 1)?.let { depths[it.id] ?: 0 } ?: 0) == 0
                        val isNestTarget = nestTarget?.id == task.id
                        val accent = MaterialTheme.colorScheme.primary
                        Column(
                            modifier = Modifier
                                .drawBehind {
                                    if (lineAbove && dropParent == null) {
                                        val y = if (!nestedRow && activeIdx > 0) 6.dp.toPx() else 1.dp.toPx()
                                        val inset = 16.dp.toPx()
                                        drawLine(accent, Offset(inset, y), Offset(size.width - inset, y), 2.dp.toPx())
                                    }
                                }
                                .familyCardSegment(
                                    first = !nestedRow,
                                    last = shown.getOrNull(activeIdx + 1)?.let { (depths[it.id] ?: 0) == 0 } ?: true,
                                    separated = !nestedRow && activeIdx > 0
                                )
                                .onGloballyPositioned { c ->
                                    val pos = c.positionInRoot()
                                    rowBounds[task.id] = Rect(pos.x, pos.y, pos.x + c.size.width, pos.y + c.size.height)
                                }
                                .drawWithContent {
                                    drawContent()
                                    if (task.id == beforeId || task.id == afterId) {
                                        val inset = 12.dp.toPx()
                                        val stroke = 2.dp.toPx()
                                        val y = if (task.id == beforeId) stroke / 2 else size.height - stroke / 2
                                        drawLine(accent, Offset(inset, y), Offset(size.width - inset, y), stroke)
                                    }
                                }
                                .alpha(if (dragged?.id == task.id || movingFamily?.contains(task) == true) 0.35f else 1f)
                                .then(
                                    if (nestedRow) Modifier.subtaskSurface(
                                        depth = depth,
                                        first = firstNested,
                                        last = lastNested,
                                        surface = MaterialTheme.colorScheme.onSurface
                                    ) else Modifier
                                )
                                .then(
                                    if (isNestTarget) Modifier
                                        .padding(horizontal = 6.dp)
                                        .border(2.dp, accent, RoundedCornerShape(12.dp))
                                        .clip(RoundedCornerShape(12.dp))
                                    else Modifier
                                )
                        ) {
                        if (lineAbove && dropParent != null) ReorderLine(nestUnder = dropParent.title, indent = !nestedRow)
                        // 하위 할일 접기: a chevron just left of the parent's title (in the
                        // empty slot of a 근무 row, beside the checkbox otherwise).
                        val familySize = activeIndexById[task.id]?.let { descendants[it] } ?: 0
                        Box {
                        androidx.compose.runtime.CompositionLocalProvider(
                            com.bettertick.ui.screens.tasks.components.LocalCompactTaskRow provides nestedRow
                        ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                        DraggableTaskRow(
                            swipeEnabled = onShowWeek == null,
                            modifier = Modifier.weight(1f),
                            task = task,
                            selectedDate = selectedDate,
                            listName = detailListName(task),
                            onToggleComplete = {
                                // A finished subtask kept in its family's group:
                                // the checkbox restores it (취소됨 → 되살리기).
                                if (task.isAbandoned) onUnabandon(task) else onToggleComplete(task)
                            },
                            onClick = {
                                onTaskClick(task)
                                detailFor = task
                            },
                            onLongPressActions = { actionsFor = task },
                            onReschedule = { rescheduleFor = task },
                            onDelete = {
                                // Recurring tasks route through the scope
                                // dialog; non-recurring go straight to
                                // delete like before.
                                if (task.repeatRule.isNullOrBlank()) onDelete(task)
                                else recurringDeleteFor = task
                            },
                            onDragUpdate = { d ->
                                localDrag = d
                                onDragTaskUpdate(d)
                            },
                            onDragRelease = { t ->
                                val idx = insertAt
                                val target = nestTarget
                                if (target != null && dragged != null) {
                                    onNest(dragged, target)
                                } else if (overUnnestZone && dragged != null) {
                                    onUnnest(dragged, selectedDate)
                                } else if (idx != null && dragged != null) {
                                    val newOrder = others.toMutableList().apply { addAll(idx, draggedBranch) }
                                    val ids = newOrder.map { it.id }
                                    if (ids != active.map { it.id }) onReorder(ids)
                                    val into = dropParent
                                    if (into != null && dragged.parentId != into.id) {
                                        // Dropped among another task's subtasks: join them.
                                        onNest(dragged, into)
                                    } else if (into == null && dragged.isSubtask &&
                                        others.any { it.id == dragged.parentId }
                                    ) {
                                        // A subtask dropped outside its parent's group is let go.
                                        onUnnest(dragged, selectedDate)
                                    }
                                }
                                localDrag = null
                                onDragTaskRelease(t)
                            },
                            resolvedTags = taskTags,
                            onToggleLeave = { day, type -> onUpdateTask(task.withLeaveToggled(day, type)) },
                            onStatusAction = { action -> onStatusAction(task, action) }
                        )
                        if (!nestedRow && activeFamilies.size > 1) {
                            CalendarReorderHandle(
                                task = task,
                                selectedDate = selectedDate,
                                onDrag = { reorderDrag = it },
                                onDrop = { drag ->
                                    val family = activeFamilies.firstOrNull { it.first().id == drag.task.id }
                                    val index = if (drag.currentOffset != drag.startOffset) reorderDestination(drag) else null
                                    if (family != null && index != null) {
                                        val order = activeFamilies.toMutableList().apply {
                                            remove(family)
                                            add(index, family)
                                        }
                                        val ids = order.flatten().map { it.id }
                                        if (ids != active.map { it.id }) onReorder(ids)
                                    }
                                    reorderDrag = null
                                }
                            )
                        }
                        }
                        }
                        if (familySize > 0 && localDrag == null) {
                            val isCollapsed = task.id in collapsed
                            val shiftRow = task.isShiftTask()
                            Box(
                                modifier = Modifier
                                    .padding(start = if (shiftRow) 14.dp else 0.dp, top = 14.dp)
                                    .size(width = if (shiftRow) 30.dp else 18.dp, height = 24.dp)
                                    .clickable(onClickLabel = if (isCollapsed) "하위 할일 ${familySize}개 펼치기" else "하위 할일 접기") {
                                        com.bettertick.ui.screens.calendar.CalendarPrefs.toggleCollapsed(task.id)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.ExpandMore,
                                    contentDescription = if (isCollapsed) "하위 할일 펼치기" else "하위 할일 접기",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(if (shiftRow) 20.dp else 16.dp)
                                        .graphicsLayer { rotationZ = if (isCollapsed) -90f else 0f }
                                )
                            }
                        }
                        }
                        if (isNestTarget) {
                            Text(
                                text = "'${task.title}'의 하위 할일로 넣기",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accent,
                                modifier = Modifier.padding(start = 16.dp, bottom = 6.dp)
                            )
                        }
                        if (lineBelow) ReorderLine(nestUnder = dropParent?.title, indent = !nestedRow)
                        }
                    }
                    // Completed families: same list, so a long day scrolls all the way down.
                    if (done.isNotEmpty()) {
                        item(key = "__done_header") {
                            Text(
                                text = "완료 & 포기",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextSecondary,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 10.dp)
                            )
                        }
                        itemsIndexed(done, key = { _, t -> "done-${t.id}" }) { index, task ->
                    val taskTags = remember(task.tagIds, tags) {
                        task.tagIds.mapNotNull { id -> tags.firstOrNull { it.id == id } }
                    }
                    val doneDepth = doneDepths[task.id] ?: 0
                    Box(
                        Modifier
                            .familyCardSegment(
                                first = doneDepth == 0,
                                last = done.getOrNull(index + 1)?.let { (doneDepths[it.id] ?: 0) == 0 } ?: true,
                                separated = doneDepth == 0 && index > 0
                            )
                            .then(
                                if (doneDepth > 0) Modifier.subtaskSurface(
                                    depth = doneDepth,
                                    first = (done.getOrNull(index - 1)?.let { doneDepths[it.id] ?: 0 } ?: 0) == 0,
                                    last = (done.getOrNull(index + 1)?.let { doneDepths[it.id] ?: 0 } ?: 0) == 0,
                                    surface = MaterialTheme.colorScheme.onSurface
                                ) else Modifier
                            )
                    ) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        com.bettertick.ui.screens.tasks.components.LocalCompactTaskRow provides (doneDepth > 0)
                    ) {
                    TaskItem(
                        task = task,
                        onToggleComplete = {
                            // Toggling a completed/abandoned row restores it
                            when {
                                task.isCompleted -> onToggleComplete(task)
                                task.isAbandoned -> onUnabandon(task)
                            }
                        },
                        onClick = { detailFor = task },
                        overrideDate = selectedDate,
                        listName = detailListName(task),
                        resolvedTags = taskTags,
                        onStatusAction = { action -> onStatusAction(task, action) }
                    )
                    }
                    }
                
                        }
                    }
                    // Room to scroll the last card above the floating buttons.
                    item(key = "__bottom_space") { Spacer(Modifier.height(104.dp)) }
                }
            }
        }

        if (draggingSubtask) {
            val accent = MaterialTheme.colorScheme.primary
            val parentTitle = tasks.firstOrNull { it.id == dragged?.parentId }?.title ?: "상위 할일"
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .fillMaxWidth()
                    .height(64.dp)
                    .onGloballyPositioned { c ->
                        val pos = c.positionInRoot()
                        unnestZone = Rect(pos.x, pos.y, pos.x + c.size.width, pos.y + c.size.height)
                    }
                    .clip(shape)
                    .background(if (overUnnestZone) accent.copy(alpha = 0.16f) else DarkCard)
                    .border(
                        if (overUnnestZone) 2.dp else 1.dp,
                        if (overUnnestZone) accent else TextTertiary.copy(alpha = 0.5f),
                        shape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.LinkOff,
                        contentDescription = null,
                        tint = if (overUnnestZone) accent else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        "여기에 놓으면 '$parentTitle'에서 분리",
                        fontSize = 14.sp,
                        fontWeight = if (overUnnestZone) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (overUnnestZone) accent else TextSecondary
                    )
                }
            }
        }
    }

    rescheduleFor?.let { task ->
        RescheduleQuickPickSheet(
            onDismiss = { rescheduleFor = null },
            onToday = {
                onUpdateTask(task.copy(dueDate = rescheduleTo(task, LocalDate.now())))
                rescheduleFor = null
            },
            onTomorrow = {
                onUpdateTask(task.copy(dueDate = rescheduleTo(task, LocalDate.now().plusDays(1))))
                rescheduleFor = null
            },
            onNextMonday = {
                onUpdateTask(task.copy(dueDate = rescheduleTo(task, nextMondayFrom(LocalDate.now()))))
                rescheduleFor = null
            },
            onPickDate = {
                rescheduleFor = null
                datePickerFor = task
            },
            onSkipRecurrence = { rescheduleFor = null },
            onDelete = { rescheduleFor = null },
            onCustomize = {
                rescheduleFor = null
                showQuickDateSettings = true
            }
        )
    }

    if (showQuickDateSettings) {
        QuickDateSettingsDialog(onDismiss = { showQuickDateSettings = false })
    }

    datePickerFor?.let { task ->
        val initial = remember(task.id) { LocalDate.now() }
        TaskDatePickerSheet(
            initialDate = initial,
            onDismiss = { datePickerFor = null },
            onDelete = { datePickerFor = null },
            onConfirm = { _, _, _, _, _ -> datePickerFor = null }
        )
    }

    detailFor?.let { task ->
        TaskDetailSheet(
            task = task,
            listName = detailListName(task),
            onDismiss = { detailFor = null },
            onUpdateTask = { updated -> onUpdateTask(updated) },
            onToggleComplete = { onToggleComplete(task) },
            tags = tags,
            onCreateTag = onCreateTag,
            occurrenceDate = selectedDate,
            parentTitle = if (task.isSubtask) {
                tasks.firstOrNull { it.id == task.parentId }?.title ?: "상위 할일"
            } else null,
            onUnnest = if (task.isSubtask) {
                {
                    onUnnest(task, selectedDate)
                    detailFor = null
                }
            } else null
        )
    }

    actionsFor?.let { task ->
        TaskActionSheet(
            task = task,
            onDismiss = { actionsFor = null },
            onUnnest = if (task.isSubtask) {
                {
                    onUnnest(task, selectedDate)
                    actionsFor = null
                }
            } else null,
            onAbandon = {
                onAbandon(task)
                actionsFor = null
            },
            onDelete = {
                if (task.repeatRule.isNullOrBlank()) onDelete(task)
                else recurringDeleteFor = task
                actionsFor = null
            }
        )
    }

    recurringDeleteFor?.let { task ->
        RecurringScopeDialog(
            title = "반복 할일 삭제",
            body = "반복 작업을 삭제하고 있습니다. 삭제 범위를 확인해주세요.",
            onDismiss = { recurringDeleteFor = null },
            onChoice = { scope ->
                when (scope) {
                    RecurringScope.ThisOccurrence -> onSkipOccurrence(task, selectedDate)
                    RecurringScope.AllIncomplete -> onDelete(task)
                }
                recurringDeleteFor = null
            }
        )
    }
}

@Composable
private fun CalendarReorderHandle(
    task: Task,
    selectedDate: LocalDate,
    onDrag: (ActiveDrag?) -> Unit,
    onDrop: (ActiveDrag) -> Unit
) {
    var rootPosition by remember { mutableStateOf(Offset.Zero) }
    val latestTask by rememberUpdatedState(task)
    val update by rememberUpdatedState(onDrag)
    val drop by rememberUpdatedState(onDrop)
    Box(
        modifier = Modifier
            .size(48.dp)
            .onGloballyPositioned { rootPosition = it.positionInRoot() }
            .pointerInput(task.id, selectedDate) {
                var drag: ActiveDrag? = null
                detectDragGesturesAfterLongPress(
                    onDragStart = { offset ->
                        val start = rootPosition + offset
                        drag = ActiveDrag(latestTask, start, start)
                        update(drag)
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        drag = drag?.let { it.copy(currentOffset = it.currentOffset + amount) }
                        update(drag)
                    },
                    onDragEnd = { drag?.let(drop) },
                    onDragCancel = { update(null) }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Outlined.DragHandle, contentDescription = "순서 변경", tint = ThemeState.palette.plannerSecondary)
    }
}

@Composable
private fun DraggableTaskRow(
    swipeEnabled: Boolean,
    modifier: Modifier = Modifier,
    task: Task,
    selectedDate: LocalDate,
    listName: String,
    onToggleComplete: () -> Unit,
    onClick: () -> Unit,
    onLongPressActions: () -> Unit,
    onReschedule: () -> Unit,
    onDelete: () -> Unit,
    onDragUpdate: (ActiveDrag?) -> Unit,
    onDragRelease: (Task) -> Unit,
    resolvedTags: List<Tag> = emptyList(),
    onToggleLeave: ((LocalDate, String) -> Unit)? = null,
    onStatusAction: ((com.bettertick.data.model.TaskStatusAction) -> Unit)? = null
) {
    // Track the item's position in the root Composition so drag offsets
    // can be translated to root-space for hit-testing against date cells
    // positioned elsewhere in the tree.
    var rootPos by remember { mutableStateOf(Offset.Zero) }
    var dragRootPointer by remember { mutableStateOf<Offset?>(null) }
    val latestDragUpdate by androidx.compose.runtime.rememberUpdatedState(onDragUpdate)
    val latestDragRelease by androidx.compose.runtime.rememberUpdatedState(onDragRelease)
    // The gesture below restarts only when the id changes, so read the task
    // through this to get its current fields (parent, repeat) on every drag.
    val latestTask by androidx.compose.runtime.rememberUpdatedState(task)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords -> rootPos = coords.positionInRoot() }
            .pointerInput(task.id) {
                // Long-press on the checkbox (left 48dp) opens the status
                // menu instead of starting a drag.
                val checkboxZone = 48.dp.toPx()
                var ignored = false
                detectDragGesturesAfterLongPress(
                    onDragStart = { localOffset ->
                        ignored = localOffset.x < checkboxZone
                        if (ignored) return@detectDragGesturesAfterLongPress
                        val rootOffset = rootPos + localOffset
                        dragRootPointer = rootOffset
                        latestDragUpdate(ActiveDrag(latestTask, rootOffset, rootOffset))
                    },
                    onDragEnd = {
                        if (ignored) return@detectDragGesturesAfterLongPress
                        latestDragRelease(latestTask)
                        dragRootPointer = null
                    },
                    onDragCancel = {
                        if (ignored) return@detectDragGesturesAfterLongPress
                        latestDragUpdate(null)
                        dragRootPointer = null
                    },
                    onDrag = { change, amount ->
                        if (ignored) return@detectDragGesturesAfterLongPress
                        change.consume()
                        val next = (dragRootPointer ?: rootPos) + amount
                        dragRootPointer = next
                        latestDragUpdate(ActiveDrag(latestTask, rootPos, next))
                    }
                )
            }
    ) {
        SwipeableTaskItem(
            swipeEnabled = swipeEnabled,
            task = task,
            onToggleComplete = onToggleComplete,
            onClick = onClick,
            onMove = onLongPressActions,
            onDelete = onDelete,
            onReschedule = onReschedule,
            overrideDate = selectedDate,
            listName = listName,
            resolvedTags = resolvedTags,
            rowBackground = DarkCard,
            onToggleLeave = onToggleLeave,
            showLeaveChips = false,
            onStatusAction = onStatusAction
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskActionSheet(
    task: Task,
    onDismiss: () -> Unit,
    onAbandon: () -> Unit,
    onDelete: () -> Unit,
    /** Subtasks only: 상위 할일에서 분리. */
    onUnnest: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DarkCard
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            ActionTile(Icons.Outlined.PushPin, "상단 고정", MaterialTheme.colorScheme.primary) { onDismiss() }
            ActionTile(Icons.Outlined.Share, "공유", Color(0xFF22C9A0)) { onDismiss() }
            if (onUnnest != null) {
                ActionTile(Icons.Outlined.LinkOff, "분리", Color(0xFFF2994A)) { onUnnest() }
            }
            ActionTile(Icons.Outlined.Close, "계획 취소", AbandonedBlue) { onAbandon() }
            ActionTile(Icons.Outlined.Delete, "삭제", OverdueRed) { onDelete() }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun ActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(TextPrimary.copy(alpha = 0.04f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            color = TextSecondary
        )
    }
}

/**
 * Upcoming Monday after [from]. If today is Monday, jumps a full 7 days so
 * "다음 월요일" always points to the next-week's Monday instead of today.
 */
private fun nextMondayFrom(from: java.time.LocalDate): java.time.LocalDate {
    val daysAhead = ((java.time.DayOfWeek.MONDAY.value - from.dayOfWeek.value + 7) % 7)
        .let { if (it == 0) 7 else it }
    return from.plusDays(daysAhead.toLong())
}

/**
 * Build a new `dueDate` Timestamp pinned to [date] while preserving the
 * task's existing time-of-day (falls back to 00:00 when the task was all-
 * day). This matches what TaskDatePickerSheet's confirm path produces.
 */
private fun rescheduleTo(
    task: com.bettertick.data.model.Task,
    date: java.time.LocalDate
): com.google.firebase.Timestamp {
    val existingLocal = task.dueDate?.toDate()?.toInstant()
        ?.atZone(java.time.ZoneId.systemDefault())
    val localTime = existingLocal?.toLocalTime() ?: java.time.LocalTime.MIDNIGHT
    val instant = date.atTime(localTime)
        .atZone(java.time.ZoneId.systemDefault())
        .toInstant()
    return com.google.firebase.Timestamp(java.util.Date.from(instant))
}

@Composable
private fun EmptyState(compact: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (!compact) {
            val sticker = ThemeState.styleSkin.stickerRes
            if (sticker != null) {
                Image(painterResource(sticker), contentDescription = null, modifier = Modifier.width(112.dp))
            } else {
                Icon(Icons.Outlined.CalendarViewMonth, null, Modifier.size(42.dp),
                    tint = ThemeState.accentColor.readableOn(DarkCard, 3f))
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
        Text(
            text = "이날은 일정이 없어요",
            style = MaterialTheme.typography.titleMedium.copy(lineBreak = LineBreak.Heading),
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (compact) "+ 버튼으로 추가하세요" else "+ 버튼으로 일정을 추가해 보세요",
            style = MaterialTheme.typography.bodyMedium.copy(lineBreak = LineBreak.Heading),
            textAlign = TextAlign.Center,
            color = ThemeState.palette.plannerSecondary
        )
    }
}

internal fun relativeDayLabel(date: LocalDate, today: LocalDate): String? =
    when (date.toEpochDay() - today.toEpochDay()) {
        -2L -> "그제"
        -1L -> "어제"
        0L -> "오늘"
        1L -> "내일"
        2L -> "모레"
        else -> null
    }

private val detailDateFormat = DateTimeFormatter.ofPattern("M월 d일 EEEE", Locale.KOREAN)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedDateHeading(
    date: LocalDate,
    today: LocalDate,
    onShowMonth: (() -> Unit)?,
    onShowWeek: (() -> Unit)?,
    onShowDay: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val changeView = onShowWeek ?: onShowMonth
    val showExpand = onShowWeek == null && onShowDay != null
    val scale = LocalDensity.current.fontScale
    val narrow = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 380
    val badge = relativeDayLabel(date, today)
    val palette = ThemeState.palette
    val accent = ThemeState.accentColor
    val weekdayInk = palette.textSecondary.readableOn(palette.background)
    val label = remember(date) { date.format(detailDateFormat) }
    Row(
        modifier = modifier.fillMaxWidth().padding(
            start = 14.dp, end = 12.dp,
            top = if (changeView == null) 9.dp else 0.dp,
            bottom = if (changeView == null) 8.dp else 4.dp
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (showExpand) 0.dp else 6.dp)
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val withWeekday = showExpand && scale >= 1.5f
            val renderBadge: @Composable () -> Unit = {
                if (badge != null) {
                    val focus = if (date == today) palette.focusAccent ?: accent else accent
                    val fill = palette.labelFill(focus)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = badge,
                        color = focus.readableOn(fill),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier
                            .background(fill, RoundedCornerShape(7.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            // Let the weekday move as one word while exposing one complete date to TalkBack.
            FlowRow(
                modifier = Modifier.weight(1f, fill = false).clearAndSetSemantics {
                    heading()
                    text = AnnotatedString(label)
                    if (withWeekday && badge != null) stateDescription = badge
                },
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(label.substringBeforeLast(' '), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label.substringAfterLast(' '), style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium, color = weekdayInk)
                    if (withWeekday) renderBadge()
                }
            }
            if (!withWeekday) renderBadge()
        }
        if (showExpand) {
            androidx.compose.material3.IconButton(onClick = onShowDay) {
                val surface = palette.labelFill(accent)
                Icon(
                    Icons.Outlined.KeyboardArrowUp, "하루 일정 펼치기",
                    tint = accent.readableOn(surface),
                    modifier = Modifier.size(30.dp).background(surface, RoundedCornerShape(12.dp)).padding(3.dp)
                )
            }
        }
        val album = LocalCalendarAlbum.current
        if (album != null) {
            androidx.compose.material3.IconButton(onClick = { album.open(date, null) }) {
                Icon(Icons.Outlined.AddPhotoAlternate, "사진 추가 및 관리", tint = accent.readableOn(palette.background))
            }
        }
        if (changeView == null) {
            Box(Modifier.weight(.5f).height(1.dp).background(DividerColor))
        } else {
            val action = if (onShowWeek != null) "주 보기" else "월 보기"
            val icon = if (onShowWeek != null) Icons.Outlined.ViewWeek else Icons.Outlined.CalendarViewMonth
            val fill = if (ThemeState.styleSkin.isCozy) palette.background else palette.labelFill(accent)
            if (album != null && (scale > 1.3f || (showExpand && (narrow || scale > 1.1f)))) {
                androidx.compose.material3.IconButton(onClick = changeView) {
                    Icon(icon, action, tint = accent.readableOn(palette.background))
                }
            } else TextButton(
                onClick = changeView,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.textButtonColors(containerColor = fill, contentColor = accent.readableOn(fill))
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text(action, maxLines = 1, style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Paint contiguous row segments as one card, with a real background gap between families. */
private fun Modifier.familyCardSegment(first: Boolean, last: Boolean, separated: Boolean): Modifier {
    val cozy = ThemeState.styleSkin.isCozy
    val radius = if (cozy) 16.dp else 18.dp
    val verticalInset = if (cozy) 8.dp else 10.dp
    val gap = if (cozy) 10.dp else 12.dp
    return padding(top = if (separated) gap else 0.dp)
        .clip(RoundedCornerShape(
            topStart = if (first) radius else 0.dp,
            topEnd = if (first) radius else 0.dp,
            bottomStart = if (last) radius else 0.dp,
            bottomEnd = if (last) radius else 0.dp
        ))
        .background(DarkCard)
        .padding(top = if (first) verticalInset else 0.dp, bottom = if (last) verticalInset else 0.dp)
}

/** A quiet inset surface replaces the old checkbox-to-checkbox elbow tree.
 * Keep indentation bounded so deep descendants still have room for titles.
 * Drawing is decorative; row hit targets and drag/drop coordinates stay intact.
 */
private fun Modifier.subtaskSurface(
    depth: Int,
    first: Boolean,
    last: Boolean,
    surface: Color
): Modifier {
    // A single flat family: indentation and hairlines, without another card or rail.
    val indent = (20 + 12 * (depth.coerceIn(1, 3) - 1)).dp
    return padding(start = indent, end = 8.dp, top = if (first) 6.dp else 0.dp)
        .drawBehind {
            drawLine(
                color = surface.copy(alpha = 0.14f),
                start = Offset(48.dp.toPx(), 0f),
                end = Offset(size.width - 8.dp.toPx(), 0f),
                strokeWidth = 1.dp.toPx()
            )
        }
        .padding(top = 6.dp, bottom = if (last) 4.dp else 0.dp)

}

/**
 * Insertion marker shown between rows while dragging to reorder. Indented,
 * with a label, when the drop lands inside [nestUnder]'s subtasks.
 */
@Composable
private fun ReorderLine(nestUnder: String? = null, indent: Boolean = true) {
    val accent = MaterialTheme.colorScheme.primary
    // Rows that are already subtasks sit indented, so only indent elsewhere.
    Column(Modifier.padding(start = if (nestUnder != null && indent) 38.dp else 16.dp, end = 16.dp)) {
        if (nestUnder != null) {
            Text(
                "'$nestUnder'의 하위 할일로",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(accent)
        )
    }
}
