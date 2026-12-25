package com.bettertick.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance

// ─────────────────────────────────────────────────────────────────────────────
// TickTick design tokens
//
// TickTick ships a light "기본값" (Default) theme — white pages, near-black
// text, cobalt-blue (#4772FA) accent — plus a "어둠" (Dark) theme with
// near-black pages and #1C1C1E elevated surfaces. Every surface/text token
// below resolves against the active palette in [ThemeState], so the whole
// app flips between the two without per-screen branching.
//
// The token names are kept from the original dark-only theme so existing
// call sites keep compiling; read them as "background / surface / card",
// not literally "dark".
// ─────────────────────────────────────────────────────────────────────────────

/** TickTick brand blue — default accent of both 기본값 and 어둠 themes. */
val TickBlue = Color(0xFF4772FA)

// Priority colors (TickTick list view: checkbox border + flag tint).
val PriorityHigh = Color(0xFFE5483F)
val PriorityMedium = Color(0xFFF5A623)
val PriorityLow = Color(0xFF4772FA)

/** Checkbox / flag color for a task priority (0 none, 1 low, 2 medium, 3 high). */
fun priorityColor(level: Int): Color = when (level) {
    3 -> PriorityHigh
    2 -> PriorityMedium
    1 -> PriorityLow
    else -> TextTertiary
}

/** Surface + text palette for one TickTick appearance mode. */
data class TickPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val card: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val divider: Color,
    /** Highlight for the focused date and primary action, separate from repeating category colours. */
    val focusAccent: Color? = null,
)

val TickLightPalette = TickPalette(
    isDark = false,
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF1F2F5),
    card = Color(0xFFF5F6F8),
    textPrimary = Color(0xFF16171A),
    textSecondary = Color(0xFF74767D),
    textTertiary = Color(0xFFB8BAC1),
    divider = Color(0xFFECEDF0),
)

val TickDarkPalette = TickPalette(
    isDark = true,
    background = Color(0xFF10131B),
    surface = Color(0xFF191E29),
    surfaceVariant = Color(0xFF2A3143),
    card = Color(0xFF222A39),
    textPrimary = Color(0xFFF0F3FC),
    textSecondary = Color(0xFFB8C3DA),
    textTertiary = Color(0xFF99A5BD),
    divider = Color(0xFF353D50),
)

// Legacy accent names (still referenced by the theme picker).
val Orange = Color(0xFFFF8C00)
val OrangeDark = Color(0xFFCC7000)
val OrangeLight = Color(0xFFFFAD42)

// Background hierarchy — theme-aware.
val DarkBackground: Color get() = ThemeState.palette.background
val DarkSurface: Color get() = ThemeState.palette.surface
val DarkSurfaceVariant: Color get() = ThemeState.palette.surfaceVariant
val DarkCard: Color get() = ThemeState.palette.card
val DividerColor: Color get() = ThemeState.palette.divider

// Text — theme-aware.
val TextPrimary: Color get() = ThemeState.palette.textPrimary
val TextSecondary: Color get() = ThemeState.palette.textSecondary
val TextTertiary: Color get() = ThemeState.palette.textTertiary

// Semantic
val CompletedGreen = Color(0xFF35B36A)
val OverdueRed = Color(0xFFE5483F)
val WarningYellow = PriorityMedium
val AbandonedBlue = TickBlue

// Grouped (settings-style) surfaces. TickTick's settings / statistics pages
// put white cards on a light-gray page in light mode; in dark mode they use
// the regular page + card colors.
val GroupedBackground: Color
    get() = if (ThemeState.isDark || ThemeState.styleSkin.isCozy) ThemeState.palette.background else Color(0xFFF3F4F6)
val GroupedCard: Color
    get() = if (ThemeState.isDark || ThemeState.styleSkin.isCozy) ThemeState.palette.card else Color(0xFFFFFFFF)

/** Resolve a display colour against an opaque surface without changing the saved swatch. */
internal fun Color.readableOn(surface: Color, minimum: Float = 4.5f): Color {
    val ink = if (alpha == 1f) this else compositeOver(surface)
    val bg = surface.luminance() + .05f
    fun passes(color: Color): Boolean {
        val fg = color.luminance() + .05f
        return maxOf(fg, bg) >= minimum * minOf(fg, bg)
    }
    if (passes(ink)) return ink
    val target = if (bg * bg > .05f * 1.05f) Color.Black else Color.White
    // Keep as much of the original hue as possible. Only weak colours need the search.
    var low = 0f
    var high = 1f
    var result = target
    repeat(6) {
        val amount = (low + high) / 2
        val mixed = target.copy(alpha = amount).compositeOver(ink)
        if (passes(mixed)) {
            high = amount
            result = mixed
        } else low = amount
    }
    return result
}

/** Leave a small margin above 3:1 for rounded control edges and small check marks. */
internal fun Color.controlOn(surface: Color): Color = readableOn(surface, 3.2f)

/** Labels on an opaque preview must stay legible without tinting the chosen swatch. */
internal val Color.swatchInk: Color
    get() = if (luminance() <= .18f) Color.White else TickLightPalette.textPrimary.readableOn(this)

/** Soft category fills are opaque so a label looks the same on a page, card or sheet. */
internal fun TickPalette.labelFill(color: Color): Color =
    color.copy(alpha = if (isDark) .20f else .12f).compositeOver(card)

internal val TickPalette.plannerSecondary: Color
    get() = textSecondary.readableOn(surfaceVariant)

internal val TickPalette.plannerError: Color
    get() = OverdueRed.readableOn(surfaceVariant)
