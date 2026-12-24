package com.bettertick.ui.theme

import androidx.compose.ui.graphics.Color
import com.bettertick.R

/** Optional presentation only. The saved color theme and light/dark preference are independent. */
enum class StyleSkin(val key: String, val label: String, val subtitle: String, val mark: String) {
    CLASSIC("classic", "기본 스타일", "원래 디자인", ""),
    PEACH("peach", "복숭아 노트", "크림 · 코랄", "✿"),
    LAVENDER("lavender", "라벤더 꿈", "라일락 · 별빛", "✦"),
    SAGE("sage", "초록 정원", "세이지 · 버터", "❋");

    val isCozy: Boolean get() = this != CLASSIC

    /** Small vector stickers can be used by Compose and by the home screen launcher. */
    val stickerRes: Int? get() = when (this) {
        CLASSIC -> null
        LAVENDER -> R.drawable.skin_moon_bunny
        PEACH -> R.drawable.skin_peach_kitten
        SAGE -> R.drawable.skin_garden_bear
    }

    fun palette(dark: Boolean): TickPalette = when (this) {
        CLASSIC -> if (dark) TickDarkPalette else TickLightPalette
        PEACH -> if (dark) peachDark else peachLight
        LAVENDER -> if (dark) lavenderDark else lavenderLight
        SAGE -> if (dark) sageDark else sageLight
    }

    fun accent(dark: Boolean): Color? = when (this) {
        CLASSIC -> null
        PEACH -> if (dark) Color(0xFFD9A694) else Color(0xFF894B3E)
        LAVENDER -> if (dark) Color(0xFFC3AEDC) else Color(0xFF6D5289)
        SAGE -> if (dark) Color(0xFFA0C4A8) else Color(0xFF3F6A50)
    }

    fun headerColors(dark: Boolean): List<Color> = when (this) {
        CLASSIC -> listOf(Color.Transparent, Color.Transparent)
        PEACH -> if (dark) listOf(Color(0xFF30272A), Color(0xFF382B2D))
            else listOf(Color(0xFFF6E7DF), Color(0xFFF0DFD6))
        LAVENDER -> if (dark) listOf(Color(0xFF2B2634), Color(0xFF342C3F))
            else listOf(Color(0xFFEEE8F4), Color(0xFFE8DFF0))
        SAGE -> if (dark) listOf(Color(0xFF27312A), Color(0xFF2B382F))
            else listOf(Color(0xFFE8EFE5), Color(0xFFDFEADF))
    }

    fun onAccent(dark: Boolean): Color =
        if (isCozy && dark) palette(true).background else Color.White

    companion object {
        fun fromKey(key: String?): StyleSkin = entries.firstOrNull { it.key == key } ?: CLASSIC
    }
}

// Shared by diary dates and the widget, which can have its own day/night setting.
internal val TickPalette.sundayInk: Color
    get() = if (isDark) Color(0xFFFF8599) else Color(0xFF840A34)
internal val TickPalette.saturdayInk: Color
    get() = if (isDark) Color(0xFF77B6FF) else Color(0xFF133792)

private val peachLight = TickPalette(
    isDark = false,
    background = Color(0xFFF6F0EA),
    surface = Color(0xFFFFFAF6),
    surfaceVariant = Color(0xFFEFE1D8),
    card = Color(0xFFFFF9F4),
    textPrimary = Color(0xFF2B2523),
    textSecondary = Color(0xFF63534C),
    textTertiary = Color(0xFF705D54),
    divider = Color(0xFFE3D4CA),
)

private val peachDark = TickPalette(
    isDark = true,
    background = Color(0xFF201C1D),
    surface = Color(0xFF292325),
    surfaceVariant = Color(0xFF372C2D),
    card = Color(0xFF2D2627),
    textPrimary = Color(0xFFF1E9E5),
    textSecondary = Color(0xFFC9BAB4),
    textTertiary = Color(0xFFB6A39B),
    divider = Color(0xFF473A3B),
)

private val lavenderLight = TickPalette(
    isDark = false,
    background = Color(0xFFF3F1F7),
    surface = Color(0xFFFCFAFF),
    surfaceVariant = Color(0xFFEBE5F3),
    card = Color(0xFFFAF7FD),
    textPrimary = Color(0xFF292531),
    textSecondary = Color(0xFF5E556A),
    textTertiary = Color(0xFF6A5D77),
    divider = Color(0xFFDFD7E9),
)

private val lavenderDark = TickPalette(
    isDark = true,
    background = Color(0xFF1D1B23),
    surface = Color(0xFF26232D),
    surfaceVariant = Color(0xFF332D3C),
    card = Color(0xFF2A2633),
    textPrimary = Color(0xFFEEEAF4),
    textSecondary = Color(0xFFC4BBCE),
    textTertiary = Color(0xFFB1A6BF),
    divider = Color(0xFF42394E),
    focusAccent = Color(0xFFFFD464),
)

private val sageLight = TickPalette(
    isDark = false,
    background = Color(0xFFF0F4EF),
    surface = Color(0xFFFAFCF8),
    surfaceVariant = Color(0xFFE3EBE0),
    card = Color(0xFFF8FBF5),
    textPrimary = Color(0xFF232C25),
    textSecondary = Color(0xFF4E6053),
    textTertiary = Color(0xFF596B5D),
    divider = Color(0xFFD3DED3),
)

private val sageDark = TickPalette(
    isDark = true,
    background = Color(0xFF191F1C),
    surface = Color(0xFF222A25),
    surfaceVariant = Color(0xFF2C3830),
    card = Color(0xFF262F29),
    textPrimary = Color(0xFFE8F1E8),
    textSecondary = Color(0xFFB8C8BC),
    textTertiary = Color(0xFFA4B7A8),
    divider = Color(0xFF3B4B40),
)
