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
        PEACH -> if (dark) Color(0xFFFFAB94) else Color(0xFFA43E39)
        LAVENDER -> if (dark) Color(0xFFC9AFFF) else Color(0xFF6E44A6)
        SAGE -> if (dark) Color(0xFF8DE2B9) else Color(0xFF14664C)
    }

    fun headerColors(dark: Boolean): List<Color> = when (this) {
        CLASSIC -> listOf(Color.Transparent, Color.Transparent)
        PEACH -> if (dark) listOf(Color(0xFF43282F), Color(0xFF402B28), Color(0xFF392928))
            else listOf(Color(0xFFFFDAD6), Color(0xFFFFE3CE), Color(0xFFFFF0D8))
        LAVENDER -> if (dark) listOf(Color(0xFF292952), Color(0xFF382D54), Color(0xFF402B4A))
            else listOf(Color(0xFFDDDCFF), Color(0xFFE9DCFF), Color(0xFFFBE2F4))
        SAGE -> if (dark) listOf(Color(0xFF1D4036), Color(0xFF263F30), Color(0xFF383923))
            else listOf(Color(0xFFCCEFD9), Color(0xFFDFF1CB), Color(0xFFFFF1CA))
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
    background = Color(0xFFFFF1EB),
    surface = Color(0xFFFFFAF7),
    surfaceVariant = Color(0xFFFAE3DC),
    card = Color(0xFFFFFCF9),
    textPrimary = Color(0xFF40272B),
    textSecondary = Color(0xFF705052),
    textTertiary = Color(0xFF81585A),
    divider = Color(0xFFEFD8D1),
)

private val peachDark = TickPalette(
    isDark = true,
    background = Color(0xFF21191B),
    surface = Color(0xFF2B2022),
    surfaceVariant = Color(0xFF422D30),
    card = Color(0xFF36272A),
    textPrimary = Color(0xFFFFF0E9),
    textSecondary = Color(0xFFE1C4BC),
    textTertiary = Color(0xFFC8A7A1),
    divider = Color(0xFF543B3C),
)

private val lavenderLight = TickPalette(
    isDark = false,
    background = Color(0xFFF2EFFE),
    surface = Color(0xFFFAF8FF),
    surfaceVariant = Color(0xFFE9E3FC),
    card = Color(0xFFFEFCFF),
    textPrimary = Color(0xFF2F2343),
    textSecondary = Color(0xFF5B5074),
    textTertiary = Color(0xFF715D83),
    divider = Color(0xFFE1D9F3),
)

private val lavenderDark = TickPalette(
    isDark = true,
    background = Color(0xFF1A172A),
    surface = Color(0xFF221E34),
    surfaceVariant = Color(0xFF372F50),
    card = Color(0xFF2B2540),
    textPrimary = Color(0xFFF5F0FF),
    textSecondary = Color(0xFFD2C8EB),
    textTertiary = Color(0xFFB8ABCE),
    divider = Color(0xFF493E64),
    focusAccent = Color(0xFFFFD464),
)

private val sageLight = TickPalette(
    isDark = false,
    background = Color(0xFFEDF7F0),
    surface = Color(0xFFF7FDF8),
    surfaceVariant = Color(0xFFDDEFE4),
    card = Color(0xFFFCFFFB),
    textPrimary = Color(0xFF203831),
    textSecondary = Color(0xFF425F55),
    textTertiary = Color(0xFF4F6E63),
    divider = Color(0xFFD3E6DB),
)

private val sageDark = TickPalette(
    isDark = true,
    background = Color(0xFF14211D),
    surface = Color(0xFF192C25),
    surfaceVariant = Color(0xFF294039),
    card = Color(0xFF21342E),
    textPrimary = Color(0xFFEBFFF3),
    textSecondary = Color(0xFFC0DBCF),
    textTertiary = Color(0xFFA2BDB1),
    divider = Color(0xFF385347),
)
