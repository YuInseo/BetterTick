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
        PEACH -> if (dark) Color(0xFFFFA294) else Color(0xFFA02E4B)
        LAVENDER -> if (dark) Color(0xFFC59CFF) else Color(0xFF6735A5)
        SAGE -> if (dark) Color(0xFF63E6AF) else Color(0xFF136641)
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
    background = Color(0xFFFFEDEA),
    surface = Color(0xFFFFF7F2),
    surfaceVariant = Color(0xFFFFCEC7),
    card = Color(0xFFFFFDF9),
    textPrimary = Color(0xFF36232B),
    textSecondary = Color(0xFF69464D),
    textTertiary = Color(0xFF765865),
    divider = Color(0xFFECD3D4),
)

private val peachDark = TickPalette(
    isDark = true,
    background = Color(0xFF20161F),
    surface = Color(0xFF30212B),
    surfaceVariant = Color(0xFF723448),
    card = Color(0xFF402B38),
    textPrimary = Color(0xFFFFF1EE),
    textSecondary = Color(0xFFE8C8CC),
    textTertiary = Color(0xFFCBA8AE),
    divider = Color(0xFF57454D),
)

private val lavenderLight = TickPalette(
    isDark = false,
    background = Color(0xFFF6F0FF),
    surface = Color(0xFFFDFAFF),
    surfaceVariant = Color(0xFFE4D4FF),
    card = Color(0xFFFFFEFF),
    textPrimary = Color(0xFF302A3A),
    textSecondary = Color(0xFF61586F),
    textTertiary = Color(0xFF6F657C),
    divider = Color(0xFFE6DFEF),
)

private val lavenderDark = TickPalette(
    isDark = true,
    background = Color(0xFF161327),
    surface = Color(0xFF251D3C),
    surfaceVariant = Color(0xFF4D317B),
    card = Color(0xFF352B48),
    textPrimary = Color(0xFFF6F2FF),
    textSecondary = Color(0xFFD5C9EA),
    textTertiary = Color(0xFFB9AACF),
    divider = Color(0xFF504267),
    focusAccent = Color(0xFFFFD464),
)

private val sageLight = TickPalette(
    isDark = false,
    background = Color(0xFFEBF6EC),
    surface = Color(0xFFF7FCF5),
    surfaceVariant = Color(0xFFCBEACF),
    card = Color(0xFFFDFFFA),
    textPrimary = Color(0xFF26332A),
    textSecondary = Color(0xFF526256),
    textTertiary = Color(0xFF627265),
    divider = Color(0xFFDBE6DB),
)

private val sageDark = TickPalette(
    isDark = true,
    background = Color(0xFF101D1C),
    surface = Color(0xFF16302D),
    surfaceVariant = Color(0xFF1B5046),
    card = Color(0xFF1F3B32),
    textPrimary = Color(0xFFEDF9F3),
    textSecondary = Color(0xFFBEDDD0),
    textTertiary = Color(0xFF9DBFB1),
    divider = Color(0xFF3B574E),
)
