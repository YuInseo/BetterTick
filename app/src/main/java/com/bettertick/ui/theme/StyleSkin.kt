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
        PEACH -> if (dark) Color(0xFFF1B69F) else Color(0xFFA04C45)
        LAVENDER -> if (dark) Color(0xFFC6B6EA) else Color(0xFF6B5197)
        SAGE -> if (dark) Color(0xFFA5D4B6) else Color(0xFF37674D)
    }

    fun onAccent(dark: Boolean): Color =
        if (isCozy && dark) palette(true).background else Color.White

    companion object {
        fun fromKey(key: String?): StyleSkin = entries.firstOrNull { it.key == key } ?: CLASSIC
    }
}

// Shared by diary dates and the widget, which can have its own day/night setting.
internal val TickPalette.sundayInk: Color
    get() = if (isDark) Color(0xFFFF91A6) else Color(0xFFAD2A51)
internal val TickPalette.saturdayInk: Color
    get() = if (isDark) Color(0xFF87C2FF) else Color(0xFF2959AB)

private val peachLight = TickPalette(
    isDark = false,
    background = Color(0xFFFCF5F0),
    surface = Color(0xFFFFF9F6),
    surfaceVariant = Color(0xFFF9E5DC),
    card = Color(0xFFFFFEFC),
    textPrimary = Color(0xFF352925),
    textSecondary = Color(0xFF695852),
    textTertiary = Color(0xFF78645C),
    divider = Color(0xFFECDDD6),
)

private val peachDark = TickPalette(
    isDark = true,
    background = Color(0xFF211D1C),
    surface = Color(0xFF282321),
    surfaceVariant = Color(0xFF352C29),
    card = Color(0xFF302927),
    textPrimary = Color(0xFFF7EEE9),
    textSecondary = Color(0xFFCEBFBA),
    textTertiary = Color(0xFFB59F97),
    divider = Color(0xFF4B3E3A),
)

private val lavenderLight = TickPalette(
    isDark = false,
    background = Color(0xFFF6F3FB),
    surface = Color(0xFFFCFAFF),
    surfaceVariant = Color(0xFFECE6F8),
    card = Color(0xFFFFFEFF),
    textPrimary = Color(0xFF302A3A),
    textSecondary = Color(0xFF61586F),
    textTertiary = Color(0xFF6F657C),
    divider = Color(0xFFE6DFEF),
)

private val lavenderDark = TickPalette(
    isDark = true,
    background = Color(0xFF1E1B26),
    surface = Color(0xFF25212E),
    surfaceVariant = Color(0xFF342F42),
    card = Color(0xFF2D2939),
    textPrimary = Color(0xFFF3EFFA),
    textSecondary = Color(0xFFC9C1D8),
    textTertiary = Color(0xFFADA3BF),
    divider = Color(0xFF473F55),
    focusAccent = Color(0xFFFFD464),
)

private val sageLight = TickPalette(
    isDark = false,
    background = Color(0xFFF2F7F0),
    surface = Color(0xFFFAFCF8),
    surfaceVariant = Color(0xFFE1EEE1),
    card = Color(0xFFFEFFFC),
    textPrimary = Color(0xFF26332A),
    textSecondary = Color(0xFF526256),
    textTertiary = Color(0xFF627265),
    divider = Color(0xFFDBE6DB),
)

private val sageDark = TickPalette(
    isDark = true,
    background = Color(0xFF19211D),
    surface = Color(0xFF1F2824),
    surfaceVariant = Color(0xFF2D3C34),
    card = Color(0xFF28332E),
    textPrimary = Color(0xFFEFF6EF),
    textSecondary = Color(0xFFBFCEC5),
    textTertiary = Color(0xFFA1B5A9),
    divider = Color(0xFF3D4D44),
)
