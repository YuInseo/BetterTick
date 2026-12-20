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
        PEACH -> if (dark) Color(0xFFF3A9C0) else Color(0xFFA34668)
        LAVENDER -> if (dark) Color(0xFFCCB0FF) else Color(0xFF7650A1)
        SAGE -> if (dark) Color(0xFFA7D8B2) else Color(0xFF3F7457)
    }

    fun onAccent(dark: Boolean): Color =
        if (isCozy && dark) palette(true).background else Color.White

    companion object {
        fun fromKey(key: String?): StyleSkin = entries.firstOrNull { it.key == key } ?: CLASSIC
    }
}

private val peachLight = TickPalette(
    isDark = false,
    background = Color(0xFFFFF8F4),
    surface = Color(0xFFFFFCFA),
    surfaceVariant = Color(0xFFF5E6E2),
    card = Color(0xFFFFF0E9),
    textPrimary = Color(0xFF30262B),
    textSecondary = Color(0xFF6C535D),
    textTertiary = Color(0xFF82676E),
    divider = Color(0xFFE8D5D4),
)

private val peachDark = TickPalette(
    isDark = true,
    background = Color(0xFF21191F),
    surface = Color(0xFF2D222B),
    surfaceVariant = Color(0xFF3C2935),
    card = Color(0xFF372733),
    textPrimary = Color(0xFFF6EBF1),
    textSecondary = Color(0xFFD4B9C8),
    textTertiary = Color(0xFFB696AA),
    divider = Color(0xFF4D3946),
)

private val lavenderLight = TickPalette(
    isDark = false,
    background = Color(0xFFF8F5FF),
    surface = Color(0xFFFFFCFF),
    surfaceVariant = Color(0xFFEDE6F7),
    card = Color(0xFFF2EAFB),
    textPrimary = Color(0xFF2F273D),
    textSecondary = Color(0xFF62566F),
    textTertiary = Color(0xFF796783),
    divider = Color(0xFFDED3EE),
)

private val lavenderDark = TickPalette(
    isDark = true,
    background = Color(0xFF201C2A),
    surface = Color(0xFF2B2537),
    surfaceVariant = Color(0xFF393048),
    card = Color(0xFF32293F),
    textPrimary = Color(0xFFF1EBFC),
    textSecondary = Color(0xFFC9B9DD),
    textTertiary = Color(0xFFAE9EC5),
    divider = Color(0xFF4B405D),
)

private val sageLight = TickPalette(
    isDark = false,
    background = Color(0xFFF5F8F0),
    surface = Color(0xFFFFFDF5),
    surfaceVariant = Color(0xFFE6EEDC),
    card = Color(0xFFEDF3E4),
    textPrimary = Color(0xFF25352B),
    textSecondary = Color(0xFF4F6455),
    textTertiary = Color(0xFF607767),
    divider = Color(0xFFD8E4CF),
)

private val sageDark = TickPalette(
    isDark = true,
    background = Color(0xFF1C261F),
    surface = Color(0xFF26332A),
    surfaceVariant = Color(0xFF354439),
    card = Color(0xFF2C392E),
    textPrimary = Color(0xFFECF4E9),
    textSecondary = Color(0xFFBCD1BE),
    textTertiary = Color(0xFF9BB6A0),
    divider = Color(0xFF425747),
)
