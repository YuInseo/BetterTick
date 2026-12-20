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
        PEACH -> if (dark) Color(0xFFEBB0B8) else Color(0xFF71283F)
        LAVENDER -> if (dark) Color(0xFFCDB5EB) else Color(0xFF50306E)
        SAGE -> if (dark) Color(0xFFA0D8BD) else Color(0xFF1A4738)
    }

    fun headerColors(dark: Boolean): List<Color> = when (this) {
        CLASSIC -> listOf(Color.Transparent, Color.Transparent)
        PEACH -> if (dark) listOf(Color(0xFF513441), Color(0xFF523840))
            else listOf(Color(0xFFBB9190), Color(0xFFC8A391))
        LAVENDER -> if (dark) listOf(Color(0xFF403450), Color(0xFF473A52))
            else listOf(Color(0xFFA393B7), Color(0xFFB79CAC))
        SAGE -> if (dark) listOf(Color(0xFF29433D), Color(0xFF31483F))
            else listOf(Color(0xFF87A998), Color(0xFFA7B191))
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
    background = Color(0xFFC4B0AC),
    surface = Color(0xFFD9C4BD),
    surfaceVariant = Color(0xFFC29E98),
    card = Color(0xFFD5B9B4),
    textPrimary = Color(0xFF302024),
    textSecondary = Color(0xFF4F3039),
    textTertiary = Color(0xFF5D3A42),
    divider = Color(0xFFAB8D89),
)

private val peachDark = TickPalette(
    isDark = true,
    background = Color(0xFF241E22),
    surface = Color(0xFF30272B),
    surfaceVariant = Color(0xFF503943),
    card = Color(0xFF402F36),
    textPrimary = Color(0xFFFFF2EE),
    textSecondary = Color(0xFFFFCCD4),
    textTertiary = Color(0xFFF3A6B8),
    divider = Color(0xFF6C4E59),
)

private val lavenderLight = TickPalette(
    isDark = false,
    background = Color(0xFFB9B1C5),
    surface = Color(0xFFCFC5D9),
    surfaceVariant = Color(0xFFAD9CC2),
    card = Color(0xFFC8BBD7),
    textPrimary = Color(0xFF281F35),
    textSecondary = Color(0xFF403153),
    textTertiary = Color(0xFF50395E),
    divider = Color(0xFF9586A8),
)

private val lavenderDark = TickPalette(
    isDark = true,
    background = Color(0xFF211E28),
    surface = Color(0xFF2C2735),
    surfaceVariant = Color(0xFF483A58),
    card = Color(0xFF393045),
    textPrimary = Color(0xFFFBF5FF),
    textSecondary = Color(0xFFE5D5FF),
    textTertiary = Color(0xFFCCB5F6),
    divider = Color(0xFF605173),
)

private val sageLight = TickPalette(
    isDark = false,
    background = Color(0xFFAABCB0),
    surface = Color(0xFFC0D0C4),
    surfaceVariant = Color(0xFF96AD9F),
    card = Color(0xFFB6CBBE),
    textPrimary = Color(0xFF162E26),
    textSecondary = Color(0xFF203F34),
    textTertiary = Color(0xFF2D483C),
    divider = Color(0xFF7B988B),
)

private val sageDark = TickPalette(
    isDark = true,
    background = Color(0xFF1A2321),
    surface = Color(0xFF23302C),
    surfaceVariant = Color(0xFF385046),
    card = Color(0xFF2C4038),
    textPrimary = Color(0xFFEDFFF7),
    textSecondary = Color(0xFFC3F5DF),
    textTertiary = Color(0xFF98DDC1),
    divider = Color(0xFF466757),
)
