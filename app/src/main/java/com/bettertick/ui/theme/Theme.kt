package com.bettertick.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Composable
fun BetterTickTheme(content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    if (ThemeState.systemInDark != systemDark) ThemeState.systemInDark = systemDark
    val accent = ThemeState.accentColor
    val p = ThemeState.palette

    val onAccent = ThemeState.onAccentColor
    val cozy = ThemeState.styleSkin.isCozy
    val colorScheme = remember(p, accent, onAccent, cozy) {
        daydriftColorScheme(p, accent, onAccent, cozy)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            // Overlay services host Compose in a non-Activity context — only
            // touch window chrome when we actually own an Activity window.
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = p.background.toArgb()
            window.navigationBarColor = p.surface.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !p.isDark
            controller.isAppearanceLightNavigationBars = !p.isDark
        }
    }

    val corners = com.bettertick.update.HotUiUpdates.current.corners
    val cozyShapes = remember(corners) { Shapes(
        extraSmall = RoundedCornerShape(corners[0].dp),
        small = RoundedCornerShape(corners[1].dp),
        medium = RoundedCornerShape(corners[2].dp),
        large = RoundedCornerShape(corners[3].dp),
        extraLarge = RoundedCornerShape(corners[4].dp)
    ) }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = BetterTickTypography,
        shapes = if (cozy) cozyShapes else Shapes(),
        content = content
    )
}

internal fun daydriftColorScheme(
    p: TickPalette, accent: Color, onAccent: Color, cozy: Boolean
): ColorScheme {
    val base = if (p.isDark) {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accent.copy(alpha = 0.24f),
            onPrimaryContainer = p.textPrimary,
            secondary = accent,
            onSecondary = onAccent,
            secondaryContainer = accent.copy(alpha = 0.18f),
            onSecondaryContainer = p.textPrimary,
            tertiary = accent,
            background = p.background,
            onBackground = p.textPrimary,
            surface = p.surface,
            onSurface = p.textPrimary,
            surfaceVariant = p.surfaceVariant,
            onSurfaceVariant = p.textSecondary,
            surfaceContainerLowest = p.background,
            surfaceContainerLow = p.surface,
            surfaceContainer = p.surface,
            surfaceContainerHigh = p.surface,
            surfaceContainerHighest = p.surfaceVariant,
            inverseSurface = Color(0xFFE6E6E6),
            inverseOnSurface = Color(0xFF191919),
            outline = p.textTertiary,
            outlineVariant = p.divider,
            error = OverdueRed,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accent.copy(alpha = 0.12f),
            onPrimaryContainer = p.textPrimary,
            secondary = accent,
            onSecondary = onAccent,
            secondaryContainer = accent.copy(alpha = 0.10f),
            onSecondaryContainer = p.textPrimary,
            tertiary = accent,
            background = p.background,
            onBackground = p.textPrimary,
            surface = p.surface,
            onSurface = p.textPrimary,
            surfaceVariant = p.surfaceVariant,
            onSurfaceVariant = p.textSecondary,
            surfaceContainerLowest = p.background,
            surfaceContainerLow = p.surface,
            surfaceContainer = p.surface,
            surfaceContainerHigh = p.surface,
            surfaceContainerHighest = p.surfaceVariant,
            inverseSurface = Color(0xFF323232),
            inverseOnSurface = Color.White,
            outline = p.textTertiary,
            outlineVariant = p.divider,
            error = OverdueRed,
            onError = Color.White
        )
    }

    if (!cozy) return base
    val selected = accent.copy(alpha = if (p.isDark) .14f else .09f).compositeOver(p.surface)
    val strongSelection = accent.copy(alpha = if (p.isDark) .22f else .15f).compositeOver(p.surface)
    val errorInk = if (p.isDark) Color(0xFFFFB4A8) else Color(0xFFA03C33)
    val errorSurface = errorInk.copy(alpha = if (p.isDark) .16f else .08f).compositeOver(p.surface)

    // Raised sheets, menus and dialogs stay the colour of the skin, not the accent.
    // Opaque containers give selection and error states the same contrast on any surface.
    return base.copy(
        surfaceTint = Color.Transparent,
        surfaceContainer = p.card,
        surfaceContainerHigh = p.card,
        primaryContainer = strongSelection,
        onPrimaryContainer = p.textPrimary,
        secondaryContainer = selected,
        onSecondaryContainer = p.focusAccent ?: accent,
        onTertiary = onAccent,
        tertiaryContainer = selected,
        onTertiaryContainer = p.textPrimary,
        inverseSurface = p.textPrimary,
        inverseOnSurface = p.background,
        inversePrimary = if (p.isDark) p.background else p.surface,
        error = errorInk,
        onError = if (p.isDark) p.background else Color.White,
        errorContainer = errorSurface,
        onErrorContainer = errorInk,
    )
}
