package com.bettertick.ui.header

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bettertick.ui.screens.calendar.OptionCard
import com.bettertick.ui.screens.calendar.OptionPage
import com.bettertick.ui.screens.more.OptionChoiceRow
import com.bettertick.ui.screens.more.SettingsSectionLabel
import com.bettertick.ui.theme.DividerColor
import com.bettertick.ui.theme.GroupedBackground
import com.bettertick.ui.theme.GroupedCard
import com.bettertick.ui.theme.PlannerTitle
import com.bettertick.ui.theme.TextPrimary
import com.bettertick.ui.theme.TextSecondary
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.controlOn
import com.bettertick.ui.theme.readableOn
import com.bettertick.ui.theme.skinHeader

@Composable
internal fun HeaderSettingsScreen(onBack: () -> Unit) {
    HeaderSettingsContent(headerPages(), onBack, HeaderPrefs::selected, HeaderPrefs::save, HeaderPrefs::reset,
        HeaderPrefs::customized)
}

@Composable
internal fun HeaderSettingsContent(
    pages: List<HeaderPage>,
    onBack: () -> Unit,
    selected: (HeaderPage) -> List<HeaderTool>,
    save: (HeaderPage, List<HeaderTool>) -> Unit,
    reset: (HeaderPage) -> Unit,
    customized: (String) -> Boolean
) {
    // A renamed custom tab keeps its own buttons, even if another tab has the same name.
    var pageKey by rememberSaveable { mutableStateOf(pages.firstOrNull()?.key) }
    OptionPage("상단 바 설정", onBack) {
        val page = pages.firstOrNull { it.key == pageKey } ?: pages.firstOrNull() ?: return@OptionPage
        val active = selected(page)
        val layout = headerLayout(active, page.native, compactHeader(page.key, LocalConfiguration.current.screenWidthDp))
        val available = page.tools.filterNot { it in active }
        val canReset = customized(page.key)
        OptionCard {
            OptionChoiceRow(title = "편집할 화면", value = page, options = pages, label = { it.label },
                onPick = { pageKey = it.key })
            HeaderPreview(page, layout)
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { SettingsSectionLabel("버튼 순서") }
            TextButton(onClick = { reset(page) }, enabled = canReset) {
                Text("기본값으로", color = if (canReset) ThemeState.accentColor.readableOn(GroupedBackground)
                    else TextSecondary.copy(alpha = .55f))
            }
        }
        OptionCard {
            if (active.isEmpty()) {
                Text("아래에서 상단에 표시할 버튼을 추가하세요.", Modifier.padding(16.dp),
                    color = TextSecondary.readableOn(GroupedCard), style = MaterialTheme.typography.bodyMedium)
            }
            active.forEachIndexed { index, tool ->
                key(page.key, tool) {
                    if (index > 0) ToolDivider()
                    EnabledTool(
                        tool, index, active.lastIndex, tool in layout.overflow,
                        move = { offset ->
                            val changed = active.toMutableList()
                            changed.add(index + offset, changed.removeAt(index))
                            save(page, changed)
                        },
                        hide = { save(page, active - tool) }
                    )
                }
            }
        }
        if (available.isNotEmpty()) {
            SettingsSectionLabel("버튼 추가")
            OptionCard {
                available.forEachIndexed { index, tool ->
                    if (index > 0) ToolDivider()
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable(role = Role.Button) { save(page, active + tool) }
                            .heightIn(min = 56.dp).padding(start = 16.dp, end = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ToolLabel(tool, tool in layout.overflow, Modifier.weight(1f))
                        Icon(Icons.Outlined.AddCircleOutline, "${tool.label} 추가",
                            tint = ThemeState.accentColor.controlOn(GroupedCard))
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderPreview(page: HeaderPage, layout: HeaderLayout) {
    val surface = ThemeState.palette.surfaceVariant
    val ink = TextPrimary.readableOn(surface)
    val direct = layout.visible.joinToString(", ") { it.label }.ifEmpty { "없음" }
    val more = layout.overflow.joinToString(", ") { it.label }
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(surface).skinHeader()
                .clearAndSetSemantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = "${page.label} 상단 미리보기. $direct"
                }
                .heightIn(min = 64.dp).padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlannerTitle(page.label, Modifier.weight(1f))
            layout.visible.forEach { tool ->
                Icon(tool.icon, null, Modifier.padding(horizontal = 8.dp).size(23.dp), tint = ink)
            }
            if (more.isNotEmpty()) {
                Icon(Icons.Outlined.MoreHoriz, null, Modifier.padding(horizontal = 8.dp).size(23.dp), tint = ink)
            }
        }
        if (more.isNotEmpty()) {
            Text("더보기 · $more", Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                color = TextSecondary.readableOn(GroupedCard), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun EnabledTool(
    tool: HeaderTool, index: Int, lastIndex: Int, inMenu: Boolean,
    move: (Int) -> Unit, hide: () -> Unit
) {
    val stacked = LocalDensity.current.fontScale > 1.3f || LocalConfiguration.current.screenWidthDp < 340
    val colors = IconButtonDefaults.iconButtonColors(
        contentColor = TextSecondary.controlOn(GroupedCard), disabledContentColor = TextSecondary.copy(alpha = .32f)
    )
    val controls: @Composable () -> Unit = {
        IconButton(onClick = { move(-1) }, enabled = index > 0, colors = colors) {
            Icon(Icons.Outlined.ArrowUpward, "${tool.label} 위로", Modifier.size(21.dp))
        }
        IconButton(onClick = { move(1) }, enabled = index < lastIndex, colors = colors) {
            Icon(Icons.Outlined.ArrowDownward, "${tool.label} 아래로", Modifier.size(21.dp))
        }
        IconButton(onClick = hide, colors = colors) {
            Icon(Icons.Outlined.RemoveCircleOutline, "${tool.label} 숨기기")
        }
    }
    if (stacked) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp)) {
            ToolLabel(tool, inMenu, Modifier.fillMaxWidth())
            Row(Modifier.align(Alignment.End)) { controls() }
        }
    } else {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            ToolLabel(tool, inMenu, Modifier.weight(1f))
            controls()
        }
    }
}

@Composable
private fun ToolLabel(tool: HeaderTool, inMenu: Boolean, modifier: Modifier) {
    Row(modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(tool.icon, null, Modifier.size(22.dp), tint = TextPrimary.controlOn(GroupedCard))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(tool.label, color = TextPrimary.readableOn(GroupedCard),
                style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            if (inMenu) Text("더보기", color = TextSecondary.readableOn(GroupedCard),
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ToolDivider() {
    HorizontalDivider(Modifier.padding(start = 50.dp), color = DividerColor)
}
