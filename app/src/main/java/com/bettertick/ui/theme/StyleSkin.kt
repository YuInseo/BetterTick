package com.bettertick.ui.theme

import androidx.compose.ui.graphics.Color

/** Optional presentation only. The saved color theme and light/dark preference are independent. */
enum class StyleSkin(val key: String, val label: String, val subtitle: String, val mark: String) {
    CLASSIC("classic", "기본 스타일", "원래 디자인", ""),
    PEACH("peach", "복숭아 노트", "크림 · 코랄", "✿"),
    LAVENDER("lavender", "라벤더 꿈", "라일락 · 별빛", "✦"),
    SAGE("sage", "초록 정원", "세이지 · 버터", "❋");

    val isCozy: Boolean get() = this != CLASSIC

    fun palette(dark: Boolean): TickPalette = when (this) {
        CLASSIC -> if (dark) TickDarkPalette else TickLightPalette
        PEACH -> if (dark) peachDark else peachLight
        LAVENDER -> if (dark) lavenderDark else lavenderLight
        SAGE -> if (dark) sageDark else sageLight
    }

    fun accent(dark: Boolean): Color? = when (this) {
        CLASSIC -> null
        PEACH -> if (dark) Color(0xFFFF8CA8) else Color(0xFFBA174D)
        LAVENDER -> if (dark) Color(0xFFCEA2FF) else Color(0xFF6921CC)
        SAGE -> if (dark) Color(0xFF62E9AF) else Color(0xFF00654B)
    }

    fun headerColors(dark: Boolean): List<Color> = when (this) {
        CLASSIC -> listOf(Color.Transparent, Color.Transparent)
        PEACH -> if (dark) listOf(Color(0xFF871638), Color(0xFFAF2959))
            else listOf(Color(0xFFB21A50), Color(0xFFCB354D))
        LAVENDER -> if (dark) listOf(Color(0xFF442087), Color(0xFF6F27B6))
            else listOf(Color(0xFF5719B9), Color(0xFF8C31CA))
        SAGE -> if (dark) listOf(Color(0xFF004739), Color(0xFF096545))
            else listOf(Color(0xFF00604A), Color(0xFF087B56))
    }

    fun onAccent(dark: Boolean): Color =
        if (isCozy && dark) palette(true).background else Color.White

    companion object {
        fun fromKey(key: String?): StyleSkin = entries.firstOrNull { it.key == key } ?: CLASSIC
    }
}

private val peachLight = TickPalette(
    isDark = false,
    background = Color(0xFFFFE7E1),
    surface = Color(0xFFFFFAF6),
    surfaceVariant = Color(0xFFFFBEB3),
    card = Color(0xFFFFD8D1),
    textPrimary = Color(0xFF401628),
    textSecondary = Color(0xFF772D41),
    textTertiary = Color(0xFF8A4656),
    divider = Color(0xFFF2A499),
)

private val peachDark = TickPalette(
    isDark = true,
    background = Color(0xFF301422),
    surface = Color(0xFF461E31),
    surfaceVariant = Color(0xFF68233E),
    card = Color(0xFF552035),
    textPrimary = Color(0xFFFFF2EE),
    textSecondary = Color(0xFFFFCCD4),
    textTertiary = Color(0xFFF3A6B8),
    divider = Color(0xFF923956),
)

private val lavenderLight = TickPalette(
    isDark = false,
    background = Color(0xFFEEE4FF),
    surface = Color(0xFFFFFCFF),
    surfaceVariant = Color(0xFFCCB3FF),
    card = Color(0xFFE1D1FF),
    textPrimary = Color(0xFF28104C),
    textSecondary = Color(0xFF51327D),
    textTertiary = Color(0xFF694790),
    divider = Color(0xFFBFA1F3),
)

private val lavenderDark = TickPalette(
    isDark = true,
    background = Color(0xFF201139),
    surface = Color(0xFF321958),
    surfaceVariant = Color(0xFF552E91),
    card = Color(0xFF41236D),
    textPrimary = Color(0xFFFBF5FF),
    textSecondary = Color(0xFFE5D5FF),
    textTertiary = Color(0xFFCCB5F6),
    divider = Color(0xFF7449B4),
)

private val sageLight = TickPalette(
    isDark = false,
    background = Color(0xFFDDF6E6),
    surface = Color(0xFFFFFFF3),
    surfaceVariant = Color(0xFFA2E5C4),
    card = Color(0xFFC3F0D2),
    textPrimary = Color(0xFF0D3229),
    textSecondary = Color(0xFF165C48),
    textTertiary = Color(0xFF376E5D),
    divider = Color(0xFF81C8A8),
)

private val sageDark = TickPalette(
    isDark = true,
    background = Color(0xFF092C27),
    surface = Color(0xFF113F36),
    surfaceVariant = Color(0xFF196655),
    card = Color(0xFF145043),
    textPrimary = Color(0xFFEDFFF7),
    textSecondary = Color(0xFFC3F5DF),
    textTertiary = Color(0xFF98DDC1),
    divider = Color(0xFF26846D),
)
