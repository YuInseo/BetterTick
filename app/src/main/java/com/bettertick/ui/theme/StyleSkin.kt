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
        PEACH -> if (dark) Color(0xFFE5AD96) else Color(0xFF8F4E3C)
        LAVENDER -> if (dark) Color(0xFFC7B7E4) else Color(0xFF665085)
        SAGE -> if (dark) Color(0xFFA9C9AE) else Color(0xFF3F674F)
    }

    fun headerColors(dark: Boolean): List<Color> = when (this) {
        CLASSIC -> listOf(Color.Transparent, Color.Transparent)
        PEACH -> if (dark) listOf(Color(0xFF312825), Color(0xFF352A25))
            else listOf(Color(0xFFF8EBDD), Color(0xFFF5E6D8))
        LAVENDER -> if (dark) listOf(Color(0xFF2D2937), Color(0xFF302B3A))
            else listOf(Color(0xFFF0EAF7), Color(0xFFEDE5F5))
        SAGE -> if (dark) listOf(Color(0xFF2A322B), Color(0xFF2D362D))
            else listOf(Color(0xFFEDF2E5), Color(0xFFE8EFDF))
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
    background = Color(0xFFF8F3EC),
    surface = Color(0xFFFFFCF7),
    surfaceVariant = Color(0xFFF2E9DF),
    card = Color(0xFFFFFAF3),
    textPrimary = Color(0xFF302721),
    textSecondary = Color(0xFF62524A),
    textTertiary = Color(0xFF726053),
    divider = Color(0xFFE7DBCE),
)

private val peachDark = TickPalette(
    isDark = true,
    background = Color(0xFF201D1B),
    surface = Color(0xFF272220),
    surfaceVariant = Color(0xFF372D28),
    card = Color(0xFF2E2622),
    textPrimary = Color(0xFFF4ECE4),
    textSecondary = Color(0xFFCDC0B5),
    textTertiary = Color(0xFFB8A99D),
    divider = Color(0xFF493C35),
)

private val lavenderLight = TickPalette(
    isDark = false,
    background = Color(0xFFF5F2F8),
    surface = Color(0xFFFDFBFF),
    surfaceVariant = Color(0xFFEFE8F5),
    card = Color(0xFFFBF8FD),
    textPrimary = Color(0xFF292531),
    textSecondary = Color(0xFF5E546B),
    textTertiary = Color(0xFF6D6178),
    divider = Color(0xFFE3D9EA),
)

private val lavenderDark = TickPalette(
    isDark = true,
    background = Color(0xFF1E1C24),
    surface = Color(0xFF25222D),
    surfaceVariant = Color(0xFF35303F),
    card = Color(0xFF2B2734),
    textPrimary = Color(0xFFF1EDF6),
    textSecondary = Color(0xFFC9C2D4),
    textTertiary = Color(0xFFB4AAC2),
    divider = Color(0xFF443D51),
    focusAccent = Color(0xFFFFD464),
)

private val sageLight = TickPalette(
    isDark = false,
    background = Color(0xFFF1F4EB),
    surface = Color(0xFFFCFDF8),
    surfaceVariant = Color(0xFFE8EEE2),
    card = Color(0xFFFAFCF5),
    textPrimary = Color(0xFF29312A),
    textSecondary = Color(0xFF505D52),
    textTertiary = Color(0xFF5E6D60),
    divider = Color(0xFFDAE3D6),
)

private val sageDark = TickPalette(
    isDark = true,
    background = Color(0xFF1C211D),
    surface = Color(0xFF232A25),
    surfaceVariant = Color(0xFF313A32),
    card = Color(0xFF29322A),
    textPrimary = Color(0xFFEAF1E8),
    textSecondary = Color(0xFFBFCCC0),
    textTertiary = Color(0xFFA8BAAC),
    divider = Color(0xFF414E43),
)
