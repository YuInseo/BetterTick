package com.bettertick.ui.screens.lists

import com.bettertick.ui.theme.TextPrimary
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.readableOn
import com.bettertick.ui.theme.swatchInk
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Block
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import com.bettertick.ui.theme.OverdueRed
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarViewMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material.icons.filled.ViewKanban
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Reorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bettertick.data.model.TaskList
import com.bettertick.ui.theme.DarkBackground
import com.bettertick.ui.theme.DarkSurface
import com.bettertick.ui.theme.DarkSurfaceVariant
import com.bettertick.ui.theme.TextSecondary
import com.bettertick.ui.theme.TextTertiary
import kotlinx.coroutines.launch

/**
 * Full-screen editor reached from the drawer's 추가 → 목록 menu (create mode)
 * or from a list's long-press 편집 action (edit mode). When [initialList] is
 * non-null the form is pre-filled and a 삭제 row appears. Save is disabled
 * until the name is non-blank — no point letting Firestore write a nameless
 * list.
 */
@Composable
fun AddListScreen(
    onBack: () -> Unit,
    initialList: TaskList? = null,
    onDelete: () -> Unit = {},
    viewModel: AddListViewModel = hiltViewModel()
) {
    val lists by viewModel.lists.collectAsState()
    ListEditor(initialList, lists, onBack) { updated ->
        if (initialList == null) viewModel.createList(updated) else viewModel.updateList(updated)
    }
}

@Composable
internal fun ListEditor(
    initialList: TaskList?,
    existingLists: List<TaskList>,
    onBack: () -> Unit,
    onSave: suspend (TaskList) -> Unit
) {
    val isEdit = initialList != null
    var name by remember { mutableStateOf(initialList?.name ?: "") }
    var selectedColor by remember { mutableStateOf((initialList?.color ?: "#FF8C00").ifBlank { null }) }
    var viewType by remember { mutableStateOf(initialList?.viewType ?: "list") }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // Watch the full list collection so we can block a save that would
    // create a second list with the same (trimmed, case-insensitive) name.
    // In edit mode the current list is excluded so keeping the existing
    // name stays valid.
    val trimmedName = name.trim()
    val duplicateName = trimmedName.isNotBlank() && existingLists.any {
        it.id != initialList?.id &&
            it.name.trim().equals(trimmedName, ignoreCase = true)
    }
    var saving by remember { mutableStateOf(false) }
    var failed by remember(name) { mutableStateOf(false) }
    val canSave = trimmedName.isNotBlank() && !duplicateName && trimmedName.length <= 512 && !saving
    fun save() {
        if (!canSave || saving) return
        saving = true
        failed = false
        val updated = (initialList ?: TaskList(sortOrder = System.currentTimeMillis())).copy(
            name = trimmedName, color = selectedColor.orEmpty(), viewType = viewType
        )
        scope.launch {
            try {
                onSave(updated)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
                saving = false
                return@launch
            }
            onBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(top = 40.dp)
            .imePadding()
            .verticalScroll(rememberScrollState())
    ) {
        // Top bar — X / title / ✓
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "취소",
                    tint = TextPrimary
                )
            }
            Text(
                text = if (isEdit) "목록 편집" else "목록 추가",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                modifier = Modifier.padding(start = 4.dp)
            )
            Spacer(modifier = Modifier.weight(1f))
            IconButton(
                enabled = canSave,
                onClick = ::save
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "저장",
                    tint = if (canSave) TextPrimary else TextTertiary
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Name field
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(DarkSurfaceVariant)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Reorder,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (name.isEmpty()) {
                        Text(
                            text = "이름",
                            color = TextTertiary,
                            fontSize = 16.sp
                        )
                    }
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it },
                        enabled = !saving,
                        keyboardActions = KeyboardActions(onDone = { save() }),
                        singleLine = true,
                        textStyle = TextStyle(color = TextPrimary, fontSize = 16.sp),
                        cursorBrush = SolidColor(TextPrimary),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Done
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (duplicateName || trimmedName.length > 512 || failed) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = when {
                    duplicateName -> "같은 이름의 목록이 이미 있어요."
                    trimmedName.length > 512 -> "목록 이름은 512자까지 입력할 수 있어요."
                    else -> "저장하지 못했어요. 다시 시도해 주세요."
                },
                color = OverdueRed.readableOn(DarkBackground),
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Color + view-type card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(DarkSurfaceVariant)
                .padding(16.dp)
        ) {
            Text(
                text = "목록 색상",
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(12.dp))
            ColorRow(
                selected = selectedColor,
                original = initialList?.color,
                onSelect = { selectedColor = it }
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "보기 유형",
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(12.dp))
            ViewTypeRow(
                selected = viewType,
                onSelect = { viewType = it }
            )
        }
    }
}

private val Palette = listOf(
    null,                // 'no color' / default
    "#FF5D5D",
    "#FF8C00",
    "#FFC828",
    "#C6DB3B",
    "#4CD267",
    "#3DA5F5",
    "#9C51E0"            // stand-in for the reference's rainbow slot
)

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ColorRow(
    selected: String?,
    original: String?,
    onSelect: (String?) -> Unit
) {
    // Presets, then 내 색상 (설정 > 일반 > 색상 관리), then + to add one.
    val userHex = com.bettertick.ui.theme.UserColors.colors.map { com.bettertick.ui.theme.UserColors.hex(it) }
    // Also show the existing color if it came from another device or left the personal palette.
    val all = (Palette + userHex + listOfNotNull(original, selected)).distinctBy { it?.uppercase() }
    val control = TextSecondary.readableOn(DarkSurfaceVariant, 3.2f)
    val accent = ThemeState.accentColor.readableOn(DarkSurfaceVariant, 3.2f)
    var adding by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    if (adding) {
        com.bettertick.ui.screens.calendar.CustomColorDialog(
            initial = selected?.let { runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() }
                ?: com.bettertick.ui.theme.ThemeState.accentColor,
            onDismiss = { adding = false },
            onConfirm = { c ->
                com.bettertick.ui.theme.UserColors.add(c)
                adding = false
                onSelect(com.bettertick.ui.theme.UserColors.hex(c.copy(alpha = 1f).toArgb()))
            }
        )
    }
    androidx.compose.foundation.layout.FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        all.forEach { hex ->
            val fill = hex?.let {
                runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() ?: return@forEach
            }
            val active = hex.equals(selected, ignoreCase = true)
            Box(
                modifier = Modifier.size(36.dp).clip(CircleShape)
                    .semantics {
                        contentDescription = hex?.let { "목록 색상 $it" } ?: "색상 없음"
                        this.selected = active
                    }
                    .then(if (fill != null) Modifier.background(fill)
                        else Modifier.border(if (active) 2.dp else 1.5.dp, if (active) accent else control, CircleShape))
                    .clickable { onSelect(hex) },
                contentAlignment = Alignment.Center
            ) {
                if (fill == null) {
                    Icon(Icons.Outlined.Block, null, tint = if (active) accent else control, modifier = Modifier.size(19.dp))
                } else if (active) {
                    Icon(Icons.Default.Check, null, tint = fill.swatchInk, modifier = Modifier.size(22.dp))
                }
            }
        }
        Box(
            modifier = Modifier.size(36.dp).clip(CircleShape)
                .border(1.5.dp, control, CircleShape).clickable { adding = true },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Add, "색상 추가", tint = control, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun ViewTypeRow(
    selected: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ViewTypeCard(
            key = "list",
            label = "목록",
            icon = Icons.Default.Reorder,
            selected = selected == "list",
            onSelect = onSelect,
            modifier = Modifier.weight(1f)
        )
        ViewTypeCard(
            key = "kanban",
            label = "칸반",
            icon = Icons.Default.ViewKanban,
            selected = selected == "kanban",
            onSelect = onSelect,
            modifier = Modifier.weight(1f)
        )
        ViewTypeCard(
            key = "timetable",
            label = "시간표",
            icon = Icons.Default.CalendarViewMonth,
            selected = selected == "timetable",
            onSelect = onSelect,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ViewTypeCard(
    key: String,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = ThemeState.accentColor.readableOn(DarkSurface, 3.2f)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) accent else TextTertiary.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(12.dp)
                )
                .background(DarkSurface)
                .clickable { onSelect(key) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) accent else TextSecondary,
                modifier = Modifier.size(36.dp)
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = accent.swatchInk,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            color = (if (selected) accent else TextSecondary).readableOn(DarkSurfaceVariant),
            fontSize = 13.sp
        )
    }
}
