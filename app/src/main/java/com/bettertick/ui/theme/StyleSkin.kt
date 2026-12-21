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
        PEACH -> if (dark) Color(0xFFFF9FB5) else Color(0xFF79233F)
        LAVENDER -> if (dark) Color(0xFFC9ACFC) else Color(0xFF503078)
        SAGE -> if (dark) Color(0xFF88DBC1) else Color(0xFF10483D)
    }

    fun headerColors(dark: Boolean): List<Color> = when (this) {
        CLASSIC -> listOf(Color.Transparent, Color.Transparent)
        PEACH -> if (dark) listOf(Color(0xFF452F47), Color(0xFF5C3443))
            else listOf(Color(0xFFC28F9E), Color(0xFFD49D91))
        LAVENDER -> if (dark) listOf(Color(0xFF32345A), Color(0xFF52345C))
            else listOf(Color(0xFF9796CC), Color(0xFFBD98BB))
        SAGE -> if (dark) listOf(Color(0xFF204347), Color(0xFF32483E))
            else listOf(Color(0xFF79AAA8), Color(0xFF9EB899))
    }

    fun onAccent(dark: Boolean): Color =
        if (isCozy && dark) palette(true).background else Color.White

    companion object {
        fun fromKey(key: String?): StyleSkin = entries.firstOrNull { it.key == key } ?: CLASSIC
    }
}

// Shared by diary dates and the widget, which can have its own day/night setting.
internal val TickPalette.sundayInk: Color
    get() = if (isDark) Color(0xFFFFB8BA) else Color(0xFF79283F)
internal val TickPalette.saturdayInk: Color
    get() = if (isDark) Color(0xFFABCEFC) else Color(0xFF263F6C)

private val peachLight = TickPalette(
    isDark = false,
    background = Color(0xFFCCADB0),
    surface = Color(0xFFE2C1BF),
    surfaceVariant = Color(0xFFCC9B9F),
    card = Color(0xFFDFB6B6),
    textPrimary = Color(0xFF302024),
    textSecondary = Color(0xFF4F3039),
    textTertiary = Color(0xFF5D3A42),
    divider = Color(0xFFAC8890),
)

private val peachDark = TickPalette(
    isDark = true,
    background = Color(0xFF221D28),
    surface = Color(0xFF302534),
    surfaceVariant = Color(0xFF52354A),
    card = Color(0xFF3E2D3D),
    textPrimary = Color(0xFFFFF0F2),
    textSecondary = Color(0xFFF3CAD7),
    textTertiary = Color(0xFFE8A9C0),
    divider = Color(0xFF67465B),
)

private val lavenderLight = TickPalette(
    isDark = false,
    background = Color(0xFFB8B0CD),
    surface = Color(0xFFCFC4E3),
    surfaceVariant = Color(0xFFAF9CCB),
    card = Color(0xFFC9B9E0),
    textPrimary = Color(0xFF281F35),
    textSecondary = Color(0xFF403153),
    textTertiary = Color(0xFF50395E),
    divider = Color(0xFF9181AC),
)

private val lavenderDark = TickPalette(
    isDark = true,
    background = Color(0xFF201D2C),
    surface = Color(0xFF2A263A),
    surfaceVariant = Color(0xFF473961),
    card = Color(0xFF362F4B),
    textPrimary = Color(0xFFFBF5FF),
    textSecondary = Color(0xFFE5D5FF),
    textTertiary = Color(0xFFCCB5F6),
    divider = Color(0xFF5A4B76),
)

private val sageLight = TickPalette(
    isDark = false,
    background = Color(0xFFA0BEB7),
    surface = Color(0xFFB9D1C8),
    surfaceVariant = Color(0xFF8DAFA3),
    card = Color(0xFFADCDBF),
    textPrimary = Color(0xFF162E26),
    textSecondary = Color(0xFF203F34),
    textTertiary = Color(0xFF2D483C),
    divider = Color(0xFF719A90),
)

private val sageDark = TickPalette(
    isDark = true,
    background = Color(0xFF172426),
    surface = Color(0xFF20302F),
    surfaceVariant = Color(0xFF31524B),
    card = Color(0xFF263E3B),
    textPrimary = Color(0xFFEDFFF7),
    textSecondary = Color(0xFFC3F5DF),
    textTertiary = Color(0xFF98DDC1),
    divider = Color(0xFF42675D),
)
