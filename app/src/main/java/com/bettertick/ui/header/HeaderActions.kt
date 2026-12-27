package com.bettertick.ui.header

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import com.bettertick.ui.theme.SkinHeaderInk
import com.bettertick.ui.components.DropdownMenu

internal val LocalHeaderShortcuts = staticCompositionLocalOf<Map<HeaderTool, () -> Unit>> { emptyMap() }

internal class HeaderAction(
    val tool: HeaderTool,
    val label: String = tool.label,
    val icon: ImageVector = tool.icon,
    val glyph: (@Composable () -> Unit)? = null,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

internal data class HeaderLayout(val visible: List<HeaderTool>, val overflow: List<HeaderTool>)

// The photo layout button already opens a menu. Moving only that button behind another
// overflow button would take just as much space and require two taps.
internal fun compactHeader(key: String, width: Int) = key != "photos" && width < 360

/** Native operations always stay reachable. Unpinned shortcuts don't clutter the menu. */
internal fun headerLayout(selected: List<HeaderTool>, native: List<HeaderTool>, compact: Boolean): HeaderLayout {
    val pinned = selected.distinct()
    val all = (pinned + native).distinct()
    val limit = if (compact || all.size > 3 || pinned.size < all.size) 2 else 3
    val visible = pinned.take(limit)
    return HeaderLayout(visible, all - visible.toSet())
}

@Composable
internal fun HeaderActions(page: String, actions: List<HeaderAction>, tint: Color = SkinHeaderInk) {
    val spec = headerPage(page)
    val shortcuts = LocalHeaderShortcuts.current
    val native = actions.associateBy { it.tool }
    val pinned = spec?.let(HeaderPrefs::selected) ?: native.keys.toList()
    val available = native.toMutableMap()
    for (tool in pinned) {
        // Conditional actions (e.g. delete, save, or sections) must never fall back to
        // a global command while that operation is unavailable on this page.
        if (tool !in spec?.native.orEmpty()) shortcuts[tool]?.let {
            available[tool] = HeaderAction(tool, onClick = it)
        }
    }
    val layout = headerLayout(pinned.filter { it in available }, native.keys.toList(),
        compactHeader(page, LocalConfiguration.current.screenWidthDp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        for (tool in layout.visible) key(tool) {
            val action = available.getValue(tool)
            IconButton(onClick = action.onClick, enabled = action.enabled) {
                val glyph = action.glyph
                if (glyph != null) glyph()
                else Icon(action.icon, action.label, tint = if (action.enabled) tint else tint.copy(alpha = .45f))
            }
        }
        if (layout.overflow.isNotEmpty()) Box {
            var expanded by remember(page) { mutableStateOf(false) }
            IconButton(onClick = { expanded = true }) {
                Icon(Icons.Outlined.MoreHoriz, "더보기", tint = tint)
            }
            DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                for (tool in layout.overflow) {
                    val action = available.getValue(tool)
                    DropdownMenuItem(
                        text = { Text(action.label) },
                        leadingIcon = { Icon(action.icon, null) },
                        enabled = action.enabled,
                        onClick = { expanded = false; action.onClick() }
                    )
                }
            }
        }
    }
}
