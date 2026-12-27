package com.bettertick.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.bettertick.data.model.TabBarConfig
import com.bettertick.ui.components.DropdownMenu
import com.bettertick.ui.screens.more.TabItem
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.readableOn
import com.bettertick.ui.theme.tabFill

private data class MainTab(val item: TabItem, val route: String)

@Composable
internal fun MainTabBar(
    config: TabBarConfig,
    catalog: List<TabItem>,
    isSelected: (String) -> Boolean,
    onOpen: (String) -> Unit
) {
    val (visible, overflow) = remember(config, catalog) {
        val items = catalog.associateBy { it.id }
        val enabled = config.enabledIds.filterNot { it == "more" }.mapNotNull { id ->
            val item = items[id] ?: return@mapNotNull null
            MainTab(item, tabRouteFor(id) ?: return@mapNotNull null)
        }
        // The last slot always leads to settings, either directly or via the menu.
        val capacity = (config.maxTabs - 1).coerceAtLeast(0)
        val settings = MainTab(items.getValue("more"), BottomNavItem.More.route)
        if (enabled.size <= capacity) (enabled + settings) to emptyList()
        else enabled.take(capacity) to (enabled.drop(capacity) + settings)
    }
    val cozy = ThemeState.styleSkin.isCozy
    val palette = ThemeState.palette
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        color = if (cozy) palette.surface else palette.background,
        shape = if (cozy) RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp) else RectangleShape,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 4.dp).selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
            visible.forEach { (tab, route) ->
                BottomNavTab(Modifier.weight(1f), tab.icon, tab.name, isSelected(route), accent) { onOpen(route) }
            }
            if (overflow.isNotEmpty()) {
                var expanded by remember(overflow) { mutableStateOf(false) }
                Box(Modifier.weight(1f)) {
                    BottomNavTab(
                        modifier = Modifier.fillMaxWidth().semantics {
                            stateDescription = if (expanded) "펼쳐짐" else "접힘"
                        },
                        icon = Icons.Outlined.MoreHoriz, label = "더보기",
                        selected = overflow.any { isSelected(it.route) },
                        accent = accent, onClick = { expanded = true }
                    )
                    DropdownMenu(
                        expanded = expanded, onDismissRequest = { expanded = false },
                        offset = DpOffset((-8).dp, (-6).dp),
                        modifier = Modifier.testTag("main-overflow-menu")
                            .widthIn(min = 144.dp, max = 224.dp)
                            .heightIn(max = minOf(320.dp, LocalConfiguration.current.screenHeightDp.dp / 2))
                            .background(palette.card).padding(horizontal = 6.dp).selectableGroup()
                    ) {
                        overflow.forEach { (tab, route) ->
                            val active = isSelected(route)
                            val fill = if (active) palette.tabFill(accent) else palette.card
                            val ink = (if (active) accent else palette.textPrimary).readableOn(fill)
                            DropdownMenuItem(
                                modifier = Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
                                    .background(fill).semantics { selected = active },
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                leadingIcon = {
                                    val icon = if (tab.id == "more") Icons.Outlined.Settings else tab.icon
                                    Icon(icon, null, Modifier.size(20.dp), tint = ink)
                                },
                                text = {
                                    Text(tab.name, color = ink, style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                                },
                                trailingIcon = if (active) ({
                                    Icon(Icons.Outlined.Check, null, Modifier.size(18.dp), tint = ink)
                                }) else null,
                                onClick = { expanded = false; onOpen(route) }
                            )
                        }
                    }
                }
            }
        }
    }
}
