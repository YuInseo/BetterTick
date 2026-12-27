package com.bettertick.ui.screens.calendar.photos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.controlOn
import com.bettertick.ui.theme.labelFill
import com.bettertick.ui.theme.readableOn

/** Scoped to the open calendar date. All writes return through the view model. */
internal class PhotoEdits(
    val groups: List<PhotoGroup>,
    val progress: String?,
    val message: String?,
    val save: (CalendarPhoto, String, String?, () -> Unit) -> Unit,
    val saveGroup: (PhotoGroup?, GroupDetails, (PhotoGroup) -> Unit) -> Unit,
    val dissolve: (PhotoGroup, () -> Unit) -> Unit,
    val collect: (PhotoGroup, Set<String>, () -> Unit) -> Unit
)

private val groupIcons = linkedMapOf(
    "album" to (Icons.Outlined.PhotoLibrary to "앨범"),
    "cafe" to (Icons.Outlined.LocalCafe to "카페"),
    "meal" to (Icons.Outlined.Restaurant to "식사"),
    "heart" to (Icons.Outlined.FavoriteBorder to "하트"),
    "trip" to (Icons.Outlined.Flight to "여행"),
    "nature" to (Icons.Outlined.LocalFlorist to "꽃"),
    "pets" to (Icons.Outlined.Pets to "반려동물"),
    "work" to (Icons.Outlined.WorkOutline to "업무"),
    "star" to (Icons.Outlined.StarOutline to "별"),
    "cake" to (Icons.Outlined.Cake to "기념일")
)

internal fun GroupDetails.symbol() = (groupIcons[icon] ?: groupIcons.getValue("album")).first

@Composable
private fun GroupChoice(group: PhotoGroup?, label: String, selected: Boolean, onClick: () -> Unit) {
    val p = ThemeState.palette
    val accent = ThemeState.accentColor
    val fill = if (selected) p.labelFill(accent) else p.surfaceVariant
    val color = (if (selected) accent else p.textSecondary).readableOn(fill)
    Surface(Modifier.heightIn(min = 44.dp).widthIn(max = 220.dp)
        .clip(RoundedCornerShape(15.dp)).selectable(selected, role = Role.RadioButton, onClick = onClick),
        color = fill, contentColor = color, shape = RoundedCornerShape(15.dp),
        border = if (selected) BorderStroke(1.dp, accent.controlOn(fill)) else null
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (group != null) Icon(group.details.symbol(), null, Modifier.size(18.dp))
            Text(label, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall)
            if (selected) Icon(Icons.Outlined.Check, null, Modifier.size(16.dp))
        }
    }
}

@Composable
private fun NewGroupButton(onClick: () -> Unit) {
    TextButton(onClick = onClick, colors = ButtonDefaults.textButtonColors(
        contentColor = ThemeState.accentColor.readableOn(ThemeState.palette.surface))) {
        Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text("새 그룹")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DayGroups(
    edits: PhotoEdits, selected: PhotoGroup?, photos: List<CalendarPhoto>,
    album: CalendarAlbum, onSelect: (String?) -> Unit
) {
    val p = ThemeState.palette
    val accent = ThemeState.accentColor.readableOn(p.surface)
    var create by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var choose by rememberSaveable { mutableStateOf(false) }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        GroupChoice(null, "전체 ${photos.size}", selected == null) { onSelect(null) }
        for (group in edits.groups) {
            GroupChoice(group, group.details.name, selected == group) { onSelect(group.id) }
        }
        NewGroupButton { create = true }
    }
    if (selected != null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(selected.details.symbol(), null, Modifier.size(20.dp), tint = accent)
            Text(selected.details.name, Modifier.weight(1f).padding(horizontal = 8.dp),
                style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
            Text("${photos.count(selected::contains)}장", color = accent, style = MaterialTheme.typography.labelLarge)
            IconButton(onClick = { editingId = selected.id }) { Icon(Icons.Outlined.Edit, "그룹 편집", tint = accent) }
        }
        if (selected.details.description.isNotBlank()) Text(selected.details.description,
            Modifier.heightIn(max = 100.dp).verticalScroll(rememberScrollState()).padding(bottom = 8.dp),
            color = p.textSecondary.readableOn(p.surface), style = MaterialTheme.typography.bodyMedium)
        if (photos.any { !selected.contains(it) }) {
            TextButton(onClick = { choose = true }, enabled = edits.progress == null) {
                Text("이 날짜의 사진 묶기", color = accent)
            }
        }
        if (choose) GroupPhotoPicker(edits, selected, photos, album) { choose = false }
    }
    Spacer(Modifier.height(10.dp))
    // Keep the editor mounted even if a refresh removes the selected group.
    if (create || editingId != null) {
        GroupEditor(editingId, edits, onDismiss = { create = false; editingId = null }) {
            create = false
            editingId = null
            onSelect(it?.id)
        }
    }
}

@Composable
private fun EditDialog(
    title: String, edits: PhotoEdits, canSave: Boolean, onDismiss: () -> Unit, onSave: () -> Unit,
    showConflict: Boolean = false, content: @Composable ColumnScope.() -> Unit
) {
    com.bettertick.update.ProtectEditFromUpdate()
    val p = ThemeState.palette
    val accent = ThemeState.accentColor.readableOn(p.surface)
    val busy = edits.progress != null
    Dialog(onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp), contentAlignment = Alignment.Center) {
            Surface(Modifier.widthIn(max = 460.dp).fillMaxWidth().heightIn(max = 640.dp),
                shape = RoundedCornerShape(24.dp), color = p.surface, contentColor = p.textPrimary) {
                Column {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDismiss, enabled = !busy) { Icon(Icons.Outlined.Close, "취소") }
                        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = onSave, enabled = canSave && !busy,
                            colors = ButtonDefaults.textButtonColors(contentColor = accent)) {
                            if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = accent)
                            else Text("저장")
                        }
                    }
                    val scroll = rememberScrollState()
                    LaunchedEffect(showConflict) { if (showConflict) scroll.scrollTo(0) }
                    Column(Modifier.verticalScroll(scroll).padding(horizontal = 16.dp)
                        .padding(bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (busy) Text(edits.progress.orEmpty(), color = accent)
                        else edits.message?.let { Text(it, color = MaterialTheme.colorScheme.error.readableOn(p.surface)) }
                        content()
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailField(label: String, value: String, limit: Int, onChange: (String) -> Unit) {
    val p = ThemeState.palette
    val ink = p.textSecondary.readableOn(p.surface)
    val accent = ThemeState.accentColor.readableOn(p.surface)
    OutlinedTextField(value, onValueChange = { if (it.length <= limit || it.length < value.length) onChange(it) },
        label = { Text(label) }, singleLine = limit == 60, minLines = if (limit == 60) 1 else 3, maxLines = 6,
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
        supportingText = if (value.length >= limit * .8f) ({ Text("${value.length} / $limit", color = ink) }) else null,
        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = p.textPrimary, unfocusedTextColor = p.textPrimary,
            unfocusedBorderColor = p.textTertiary.controlOn(p.surface), focusedBorderColor = accent,
            unfocusedLabelColor = ink, focusedLabelColor = accent, cursorColor = accent))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupEditor(
    editingId: String?, edits: PhotoEdits, onDismiss: () -> Unit, onSaved: (PhotoGroup?) -> Unit
) {
    val p = ThemeState.palette
    val accent = ThemeState.accentColor
    val original = edits.groups.find { it.id == editingId }
    // A refresh can replace the group while the draft still describes its previous version.
    val version = rememberSaveable(editingId) { original?.version.orEmpty() }
    val changed = editingId != null && (original == null || original.version != version)
    var name by rememberSaveable(editingId) { mutableStateOf(original?.details?.name.orEmpty()) }
    var description by rememberSaveable(editingId) { mutableStateOf(original?.details?.description.orEmpty()) }
    var icon by rememberSaveable(editingId) { mutableStateOf(original?.details?.icon ?: "album") }
    var ask by remember(original?.version) { mutableStateOf(false) }
    val valid = name.isNotBlank() && name.length <= 60 && description.length <= 1000
    fun details() = GroupDetails(name.trim(), description.trim(), icon)
    EditDialog(if (editingId == null) "새 그룹" else "그룹 편집", edits, valid && !changed,
        onDismiss, { edits.saveGroup(original, details(), onSaved) }, showConflict = changed) {
        if (changed) {
            val fill = p.labelFill(accent)
            Column(Modifier.fillMaxWidth().background(fill, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp).padding(top = 12.dp)) {
                val reason = if (original == null) "그룹이 사라졌어요." else "그룹이 바뀌었어요."
                Text("$reason\n사진은 그대로 두고 그룹 정보만 저장해요.",
                    color = p.textPrimary.readableOn(fill), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { edits.saveGroup(null, details(), onSaved) },
                    enabled = valid && edits.progress == null, modifier = Modifier.align(Alignment.End),
                    colors = ButtonDefaults.textButtonColors(contentColor = accent.readableOn(fill))) {
                    Text("새 그룹으로 저장")
                }
            }
        }
        DetailField("그룹 이름", name, 60) { name = it }
        Text("아이콘", style = MaterialTheme.typography.titleSmall)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for ((key, option) in groupIcons) {
                val active = icon == key
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp))
                    .background(if (active) accent.readableOn(p.surface) else p.surfaceVariant)
                    .selectable(active, role = Role.RadioButton) { icon = key }, contentAlignment = Alignment.Center) {
                    Icon(option.first, option.second, tint = if (active) p.surface else p.textSecondary.controlOn(p.surfaceVariant))
                }
            }
        }
        DetailField("그룹 설명", description, 1000) { description = it }
        if (original != null && !changed) TextButton(onClick = { ask = true }, enabled = edits.progress == null) {
            Text("그룹 해제", color = MaterialTheme.colorScheme.error.readableOn(p.surface))
        }
    }
    if (original != null && !changed && ask) AlertDialog(onDismissRequest = { ask = false }, containerColor = p.surface,
        title = { Text("그룹을 해제할까요?") },
        text = { Text("달력에서 이 그룹만 사라져요. 날짜별 사진과 설명, Drive 폴더는 그대로 남아요.") },
        confirmButton = { TextButton(onClick = {
            ask = false
            edits.dissolve(original) { onSaved(null) }
        }) { Text("해제", color = accent.readableOn(p.surface)) } },
        dismissButton = { TextButton(onClick = { ask = false }) { Text("취소", color = p.textPrimary) } })
}

@Composable
internal fun PhotoCaptureLabel(label: String, ink: Color, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) {
    Row(modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Outlined.PhotoCamera, null, Modifier.size(16.dp), tint = ink)
        Text(label, color = ink, style = MaterialTheme.typography.bodyMedium,
            maxLines = maxLines, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PhotoEditor(photo: CalendarPhoto, edits: PhotoEdits, onDismiss: () -> Unit) {
    // A restored draft must never overwrite changes from a different device.
    val version = rememberSaveable(photo.id) { photo.version }
    val changed = version != photo.version
    var caption by rememberSaveable(photo.id) { mutableStateOf(photo.caption) }
    var groupId by rememberSaveable(photo.id) { mutableStateOf(edits.groups.find { it.contains(photo) }?.id) }
    var create by rememberSaveable { mutableStateOf(false) }
    val missingGroup = groupId != null && edits.groups.none { it.id == groupId }
    EditDialog("사진 정보", edits, !changed && !missingGroup && (caption.length <= 1000 || caption == photo.caption), onDismiss,
        { edits.save(photo, caption, groupId, onDismiss) }, showConflict = changed) {
        if (changed) Text("다른 기기에서 사진 정보가 바뀌었어요. 작성한 설명을 복사한 뒤 사진을 다시 열어 주세요.",
            color = MaterialTheme.colorScheme.error.readableOn(ThemeState.palette.surface))
        DetailField("사진 설명", caption, 1000) { caption = it }
        photo.capture?.label?.let { label ->
            val palette = ThemeState.palette
            PhotoCaptureLabel(label, palette.textSecondary.readableOn(palette.surface))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("그룹", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            NewGroupButton { create = true }
        }
        if (missingGroup && !changed) {
            val p = ThemeState.palette
            Text("선택한 그룹이 사라졌어요. 그룹을 다시 선택하거나 ‘그룹 없음’을 눌러 주세요.",
                style = MaterialTheme.typography.bodyMedium, color = p.textSecondary.readableOn(p.surface))
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            GroupChoice(null, "그룹 없음", groupId == null) { groupId = null }
            for (group in edits.groups) {
                GroupChoice(group, group.details.name, group.id == groupId) { groupId = group.id }
            }
        }
    }
    if (create) GroupEditor(null, edits, onDismiss = { create = false }) {
        groupId = it?.id
        create = false
    }
}

@Composable
private fun GroupPhotoPicker(
    edits: PhotoEdits, group: PhotoGroup, photos: List<CalendarPhoto>, album: CalendarAlbum, onDismiss: () -> Unit
) {
    var selected by rememberSaveable(group.id) { mutableStateOf(emptyList<String>()) }
    val available = photos.filterNot(group::contains)
    val pending = selected.intersect(available.map { it.id }.toSet())
    val p = ThemeState.palette
    val accent = ThemeState.accentColor.readableOn(p.surface)
    EditDialog("사진 선택", edits, pending.isNotEmpty(), onDismiss,
        { edits.collect(group, pending, onDismiss) }) {
        Text("선택한 사진을 ‘${group.details.name}’ 그룹으로 옮겨요.", color = p.textSecondary.readableOn(p.surface),
            style = MaterialTheme.typography.bodyMedium)
        LazyVerticalGrid(columns = GridCells.Adaptive(78.dp), modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(available, key = { it.id }) { photo ->
                val checked = photo.id in pending
                Box(Modifier.aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(p.surfaceVariant)
                    .selectable(checked, enabled = edits.progress == null, role = Role.Checkbox) {
                        selected = if (checked) selected - photo.id else selected + photo.id
                    }) {
                    SubcomposeAsyncImage(album.image(photo), photo.caption.ifBlank { "사진 ${photos.indexOf(photo) + 1}" },
                        Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    if (checked) Icon(Icons.Outlined.Check, "선택됨", tint = p.surface,
                        modifier = Modifier.align(Alignment.TopEnd).padding(5.dp)
                            .background(accent, RoundedCornerShape(20.dp)).padding(3.dp).size(18.dp))
                }
            }
        }
    }
}
