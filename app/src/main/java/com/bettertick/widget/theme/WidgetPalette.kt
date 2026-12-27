package com.bettertick.widget.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.bettertick.ui.theme.StyleSkin
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.controlOn
import com.bettertick.ui.theme.swatchInk
import com.bettertick.ui.theme.readableOn
import com.bettertick.ui.theme.saturdayInk
import com.bettertick.ui.theme.sundayInk

/** A widget can stay darker/lighter than the app. Its foreground must follow its own surface. */
internal data class WidgetPalette(
    val background: Color,
    val text: Color,
    val text2: Color,
    val text3: Color,
    val menu: Color,
    val accent: Color,
    val onAccent: Color,
    val sunday: Color = Color(0xFFE5483F),
    val saturday: Color = Color(0xFF5E87C9),
    val complete: Color = Color(0xFF35B36A),
) {
    val calendarSelection: Color get() = lerp(background, accent, .19f)
    val calendarSelectionInk: Color get() = accent.readableOn(calendarSelection)
    val calendarTodayInk: Color get() = accent.readableOn(background)
    val dateFill: Color get() = accent.controlOn(background)
    val dateInk: Color get() = dateFill.swatchInk.readableOn(dateFill)

    /** Preserve category hues without a wall of saturated blocks on the home screen. */
    fun chipFill(tint: Color): Color = tint.copy(
        alpha = if (background.luminance() < text.luminance()) .20f else .13f
    ).compositeOver(background)

    fun backdrop(opacity: Int) = background.copy(alpha = opacity.coerceIn(0, 100) / 100f)

    // Shift and leave colours were chosen for black. Preserve their hue in light mode.
    fun label(tint: Color): Color {
        if (text.luminance() >= background.luminance()) return tint
        val classic = background == Color.White
        if (tint.luminance() <= (if (classic) .12f else .04f)) return tint
        val scale = if (classic) .46f else .30f
        return Color(tint.red * scale, tint.green * scale, tint.blue * scale)
    }

    companion object {
        fun current(theme: String = "app") = resolve(
            theme, ThemeState.paletteSkin, ThemeState.isDark, ThemeState.colorThemeAccent
        )

        fun resolve(theme: String, skin: StyleSkin, appDark: Boolean, classicAccent: Color): WidgetPalette {
            if (!skin.isCozy) return when (theme) {
                "white" -> WidgetPalette(Color.White, Color(0xFF191919), Color(0xFF7F7F7F),
                    Color(0xFFADADAD), Color(0xFFF2F3F5), classicAccent, Color.White)
                "gray" -> WidgetPalette(Color(0xFF27282C), Color.White, Color(0xFFB0B0B0),
                    Color(0xFF8E8E93), Color(0xFF3A3A3C), classicAccent, Color.White)
                else -> WidgetPalette(Color(0xFF191A1D), Color.White, Color(0xFFB0B0B0),
                    Color(0xFF707070), Color(0xFF27282C), classicAccent, Color.White)
            }
            val dark = when (theme) {
                "black", "gray" -> true
                "white" -> false
                else -> appDark
            }
            val p = skin.palette(dark)
            val backdrop = when (theme) {
                "black", "white" -> p.background
                "gray" -> p.card
                else -> if (dark) p.surface else lerp(p.background, p.card, .55f)
            }
            val menu = if (dark) p.surfaceVariant else p.surface
            // Weekend ink is shared by the calendar body and its menu. Adjust only for the
            // surface with the tighter contrast so the widget keeps one consistent date color.
            val weekendSurface = if (dark == (menu.luminance() >= backdrop.luminance())) menu else backdrop
            return WidgetPalette(backdrop, p.textPrimary, p.textSecondary, p.textSecondary,
                menu, requireNotNull(skin.accent(dark)), skin.onAccent(dark),
                p.sundayInk.readableOn(weekendSurface, 4.55f),
                p.saturdayInk.readableOn(weekendSurface, 4.55f),
                if (dark) Color(0xFFA0D8BD) else Color(0xFF1D4D3E))
        }
    }
}
