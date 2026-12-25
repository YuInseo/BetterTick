package com.bettertick.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.readableOn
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

/** Reserve the strongest skin colour for the main action. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TickFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Default.Add,
    contentDescription: String? = "추가",
    size: Dp = 56.dp,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null
) {
    val focus = ThemeState.palette.focusAccent
    val accent = (focus ?: MaterialTheme.colorScheme.primary).readableOn(ThemeState.palette.background, 3f)
    val cozy = ThemeState.styleSkin.isCozy
    val shape = if (cozy) RoundedCornerShape(18.dp) else CircleShape
    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = 3.dp,
                shape = shape
            )
            .clip(shape)
            .background(accent)
            .then(if (onLongClick == null) {
                Modifier.clickable(role = Role.Button, onClickLabel = contentDescription, onClick = onClick)
            } else {
                Modifier.combinedClickable(
                    role = Role.Button, onClickLabel = contentDescription, onClick = onClick,
                    onLongClickLabel = onLongClickLabel, onLongClick = onLongClick
                )
            }),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onPrimary.readableOn(accent, 3f),
            modifier = Modifier.size(size * 0.5f)
        )
    }
}
