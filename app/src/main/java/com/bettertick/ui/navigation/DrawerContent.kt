package com.bettertick.ui.navigation

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.bettertick.data.model.Tag
import com.bettertick.data.model.TaskList
import com.bettertick.ui.components.DropdownMenu
import com.bettertick.ui.screens.tasks.SmartList
import com.bettertick.ui.screens.tasks.SmartListPrefs
import com.bettertick.ui.theme.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val shortcuts = listOf(SmartList.TODAY, SmartList.TOMORROW, SmartList.NEXT7, SmartList.INBOX)
private val dateFormat = DateTimeFormatter.ofPattern("M월 d일 EEEE", Locale.KOREAN)
private val shortDateFormat = DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREAN)
private val buttonShape = RoundedCornerShape(15.dp)

@Composable
internal fun TaskDrawerSheet(content: @Composable ColumnScope.() -> Unit) {
    ModalDrawerSheet(
        modifier = Modifier.widthIn(max = 410.dp).fillMaxWidth(.86f),
        drawerContainerColor = GroupedBackground,
        drawerShape = RoundedCornerShape(topEnd = 26.dp, bottomEnd = 26.dp),
        content = content
    )
}

@Composable
fun DrawerContent(
    userName: String,
    userPhotoUrl: String?,
    smartCounts: Map<SmartList, Int>,
    lists: List<TaskList>,
    tags: List<Tag>,
    taskCountByList: Map<String, Int>,
    taskCountByTag: Map<String, Int>,
    selectedFilter: String,
    onSmartListClick: (SmartList) -> Unit,
    onAccountClick: () -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onSmartSettingsClick: () -> Unit,
    onListClick: (TaskList) -> Unit,
    onTagClick: (Tag) -> Unit,
    onAddListClick: () -> Unit,
    onEditListClick: (TaskList) -> Unit,
    onTogglePin: (TaskList) -> Unit,
    onDeleteList: (TaskList) -> Unit,
    onAddTagClick: () -> Unit,
    onEditTagsClick: () -> Unit,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
    onPagesClick: (() -> Unit)? = null
) {
    var listsOpen by rememberSaveable { mutableStateOf(true) }
    var tagsOpen by rememberSaveable { mutableStateOf(true) }
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val sorted = remember(lists) { lists.sortedByDescending { it.isPinned } }
    val visible = SmartList.entries.filter { SmartListPrefs.isVisible(it, smartCounts[it] ?: 0) }
    val large = LocalDensity.current.fontScale > 1.3f
    val gutter = if (large) 10.dp else 14.dp

    Column(modifier.fillMaxSize().background(GroupedBackground)) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("task-drawer"),
            contentPadding = PaddingValues(start = gutter, end = gutter, top = 14.dp, bottom = 10.dp)
        ) {
            item("profile") {
                ProfileHeader(userName, userPhotoUrl, today, onAccountClick, onSearchClick)
                Spacer(Modifier.height(16.dp))
            }
            if (visible.isEmpty()) {
                item("choose") {
                    DrawerRow("스마트 목록 선택", Icons.Outlined.Tune, 0, false, onSmartSettingsClick)
                }
            }
            val firstSecondary = visible.firstOrNull { it !in shortcuts }
            items(visible, key = { "smart/${it.key}" }) { smart ->
                if (smart == firstSecondary && smart != visible.first()) SectionBreak()
                DrawerRow(
                    smart.label, TaskDrawerIcons.forList(smart), smartCounts[smart] ?: 0, selectedFilter == smart.key,
                    onClick = { onSmartListClick(smart) },
                    dayNumber = if (smart == SmartList.TODAY) today.dayOfMonth else null
                )
            }
            if (onPagesClick != null) item("memo-pages") {
                DrawerRow("메모 페이지", Icons.Outlined.Description, 0, false, onPagesClick)
            }
            item("lists-title") {
                SectionBreak()
                SectionToggle("내 목록", "목록 추가", sorted.size, listsOpen,
                    onToggle = { listsOpen = !listsOpen }, add = onAddListClick)
            }
            if (listsOpen) {
                items(sorted, key = { "list/${it.id}" }) { list ->
                    ListEntry(list, taskCountByList[list.id] ?: 0, selectedFilter == list.id,
                        onClick = { onListClick(list) }, onEdit = { onEditListClick(list) },
                        onPin = { onTogglePin(list) }, onDelete = { deleteId = list.id })
                }
            }
            item("tags-title") {
                SectionToggle("태그", "태그 추가", tags.size, tagsOpen,
                    onToggle = { tagsOpen = !tagsOpen }, add = onAddTagClick, manage = onEditTagsClick)
            }
            if (tagsOpen) {
                items(tags, key = { "tag/${it.id}" }) { tag ->
                    DrawerRow(tag.name, TaskDrawerIcons.tag, taskCountByTag[tag.id] ?: 0,
                        selectedFilter == "tag:${tag.id}", { onTagClick(tag) }, tint = drawerColor(tag.color),
                        onLongClick = onEditTagsClick, longClickLabel = "태그 관리")
                }
            }
        }

        HorizontalDivider(color = DividerColor.copy(alpha = .6f), thickness = .5.dp)
        Row(Modifier.fillMaxWidth().padding(horizontal = gutter, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            FooterAction("설정", Icons.Outlined.Settings, onSettingsClick)
            FooterAction("목록 표시", TaskDrawerIcons.sliders, onSmartSettingsClick, "스마트 목록 설정")
        }
    }

    val target = deleteId?.let { id -> lists.firstOrNull { it.id == id } }
    if (target != null) {
        AlertDialog(
            onDismissRequest = { deleteId = null }, containerColor = GroupedCard,
            title = { Text("목록을 삭제할까요?") },
            text = { Text("‘${target.name}’ 목록에 있던 할 일은 기본함에서 볼 수 있어요.") },
            dismissButton = { TextButton(onClick = { deleteId = null }) { Text("취소") } },
            confirmButton = {
                TextButton(onClick = { deleteId = null; onDeleteList(target) }) {
                    Text("목록 삭제", color = OverdueRed.readableOn(GroupedCard))
                }
            }
        )
    }
}

@Composable
private fun ProfileHeader(
    name: String, photo: String?, date: LocalDate, onAccount: () -> Unit, onSearch: () -> Unit
) {
    val fill = ThemeState.palette.labelFill(ThemeState.accentColor)
    val accent = ThemeState.accentColor.readableOn(fill)
    val fallback: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val initial = name.trimStart().firstOrNull()?.takeIf { it.isLetterOrDigit() }
            if (initial == null || LocalDensity.current.fontScale > 1.5f) {
                Icon(Icons.Outlined.Person, null, tint = accent)
            } else Text(initial.uppercaseChar().toString(), color = accent,
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
    Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).clip(buttonShape)
            .clickable(role = Role.Button, onClickLabel = "계정 설정", onClick = onAccount)
            .heightIn(min = 52.dp).padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(fill)) {
                if (photo.isNullOrBlank()) fallback()
                else SubcomposeAsyncImage(
                    model = photo, contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(), loading = { fallback() }, error = { fallback() }
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name.ifBlank { "내 계정" }, Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val sticker = ThemeState.styleSkin.stickerRes
                    if (sticker != null && LocalDensity.current.fontScale <= 1.3f) {
                        Image(painterResource(sticker), null, Modifier.padding(start = 6.dp).size(48.dp, 24.dp))
                    }
                }
                Text(date.format(if (LocalDensity.current.fontScale > 1.3f) shortDateFormat else dateFormat), style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary.readableOn(GroupedBackground))
            }
        }
        IconButton(onClick = onSearch, modifier = Modifier.testTag("drawer-search")) {
            Icon(TaskDrawerIcons.search, "할 일, 목록, 태그 검색", tint = TextSecondary.controlOn(GroupedBackground))
        }
    }
}

@Composable
private fun SectionBreak() {
    HorizontalDivider(Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
        color = DividerColor.copy(alpha = .7f), thickness = .5.dp)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SectionToggle(
    title: String, addLabel: String, size: Int, expanded: Boolean, onToggle: () -> Unit,
    add: () -> Unit, manage: (() -> Unit)? = null
) {
    val ink = TextSecondary.readableOn(GroupedBackground)
    if (size == 0) {
        Row(Modifier.fillMaxWidth().clip(buttonShape).clickable(role = Role.Button, onClick = add)
            .heightIn(min = 48.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (manage == null) Icons.Outlined.CreateNewFolder else Icons.Outlined.NewLabel,
                null, Modifier.size(22.dp), tint = ink)
            Spacer(Modifier.width(14.dp))
            Text(addLabel, style = MaterialTheme.typography.bodyMedium, color = ink)
        }
        return
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).clip(buttonShape)
            .combinedClickable(onClick = onToggle, onLongClick = manage, role = Role.Button,
                onLongClickLabel = if (manage != null) "태그 관리" else null)
            .semantics { stateDescription = if (expanded) "펼쳐짐" else "접힘" }
            .heightIn(min = 48.dp).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.semantics { heading() }, color = ink,
                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Text(size.toString(), Modifier.padding(start = 6.dp), color = ink, style = MaterialTheme.typography.labelMedium)
            Icon(if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                null, Modifier.size(20.dp), tint = ink)
        }
        if (manage != null) {
            IconButton(onClick = manage) {
                Icon(Icons.Outlined.MoreHoriz, "태그 관리", Modifier.size(22.dp), tint = ink)
            }
        }
        IconButton(onClick = add) {
            Icon(Icons.Outlined.Add, addLabel, Modifier.size(22.dp), tint = ink)
        }
    }
}

@Composable
private fun drawerColor(value: String): Color =
    remember(value) { runCatching { Color(android.graphics.Color.parseColor(value)) }.getOrNull() }
        ?: ThemeState.accentColor

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerRow(
    label: String, icon: ImageVector, count: Int, active: Boolean, onClick: () -> Unit,
    tint: Color? = null, pinned: Boolean = false, dayNumber: Int? = null, onLongClick: (() -> Unit)? = null,
    longClickLabel: String? = null, trailing: (@Composable (Color) -> Unit)? = null
) {
    val accent = ThemeState.accentColor
    val fill = when {
        !active -> GroupedBackground
        ThemeState.styleSkin.isCozy -> ThemeState.palette.surfaceVariant
        else -> ThemeState.palette.labelFill(accent)
    }
    val ink = (if (active) accent else TextPrimary).readableOn(fill)
    Row(Modifier.fillMaxWidth().clip(buttonShape).background(fill),
        verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).semantics { selected = active }
                .combinedClickable(onClick = onClick, onLongClick = onLongClick, role = Role.Button,
                    onLongClickLabel = longClickLabel)
                .heightIn(min = 48.dp).padding(start = 12.dp, end = if (trailing == null) 14.dp else 0.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val iconInk = tint?.controlOn(fill) ?: if (active) ink else TextSecondary.controlOn(fill)
            Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.fillMaxSize(), tint = iconInk)
                if (dayNumber != null) {
                    val size = with(LocalDensity.current) { 10.dp.toSp() }
                    Text(dayNumber.toString(), Modifier.padding(top = 6.dp).clearAndSetSemantics { },
                        color = iconInk, fontSize = size, lineHeight = size, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.width(14.dp))
            Text(label, Modifier.weight(1f), color = ink,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (pinned) Icon(Icons.Filled.PushPin, "상단 고정됨", Modifier.size(16.dp), tint = accent.controlOn(fill))
            if (count > 0) {
                Text(count.toString(), Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    color = if (active) ink else TextTertiary.readableOn(fill))
            }
        }
        trailing?.invoke(fill)
    }
}

@Composable
private fun ListEntry(
    list: TaskList, count: Int, active: Boolean,
    onClick: () -> Unit, onEdit: () -> Unit, onPin: () -> Unit, onDelete: () -> Unit
) {
    var menu by remember(list.id) { mutableStateOf(false) }
    val icon = when (list.viewType) {
        "kanban" -> Icons.Outlined.ViewKanban
        "timetable" -> Icons.Outlined.CalendarViewMonth
        else -> TaskDrawerIcons.folder
    }
    val actions = "${list.name} 목록 옵션"
    DrawerRow(list.name, icon, count, active, onClick, drawerColor(list.color), list.isPinned,
        onLongClick = { menu = true }, longClickLabel = actions) { fill ->
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Outlined.MoreHoriz, actions, tint = TextSecondary.controlOn(fill))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, modifier = Modifier.background(GroupedCard)) {
                DropdownMenuItem(
                    text = { Text(if (list.isPinned) "고정 해제" else "상단 고정", color = TextPrimary) },
                    leadingIcon = { Icon(Icons.Outlined.PushPin, null, tint = TextPrimary) },
                    onClick = { menu = false; onPin() }
                )
                DropdownMenuItem(
                    text = { Text("편집", color = TextPrimary) },
                    leadingIcon = { Icon(Icons.Outlined.Edit, null, tint = TextPrimary) },
                    onClick = { menu = false; onEdit() }
                )
                val danger = OverdueRed.readableOn(GroupedCard)
                DropdownMenuItem(
                    text = { Text("삭제", color = danger) },
                    leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = danger) },
                    onClick = { menu = false; onDelete() }
                )
            }
        }
    }
}

@Composable
private fun FooterAction(label: String, icon: ImageVector, action: () -> Unit, description: String = label) {
    val ink = TextSecondary.readableOn(GroupedBackground)
    Row(Modifier.clip(buttonShape).clickable(role = Role.Button, onClick = action)
        .heightIn(min = 48.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, description, Modifier.size(21.dp), tint = ink)
        if (LocalDensity.current.fontScale <= 1.3f) {
            Spacer(Modifier.width(8.dp))
            Text(label,
                Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.bodyMedium, color = ink)
        }
    }
}
