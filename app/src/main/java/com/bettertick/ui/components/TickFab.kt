package com.bettertick.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.bettertick.ui.theme.ThemeState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role

/** Floating add button with a softly tinted surface for the illustrated skins. */
@Composable
fun TickFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Default.Add,
    contentDescription: String? = "추가",
    size: Dp = 56.dp
) {
    val focus = ThemeState.palette.focusAccent
    val accent = focus ?: MaterialTheme.colorScheme.primary
    val cozy = ThemeState.styleSkin.isCozy
    val softSurface = cozy && focus == null
    val shape = if (cozy) RoundedCornerShape(18.dp) else CircleShape
    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = if (cozy) 2.dp else 6.dp,
                shape = shape,
                ambientColor = if (cozy) ThemeState.palette.background else accent,
                spotColor = if (cozy) ThemeState.palette.background else accent
            )
            .clip(shape)
            .background(if (softSurface) ThemeState.palette.surfaceVariant else accent)
            .clickable(role = Role.Button, onClickLabel = contentDescription) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (softSurface) ThemeState.palette.textPrimary else MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(size * 0.5f)
        )
    }
}
