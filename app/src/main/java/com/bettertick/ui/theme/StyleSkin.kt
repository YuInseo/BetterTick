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
        PEACH -> if (dark) Color(0xFFFF6796) else Color(0xFF830C3D)
        LAVENDER -> if (dark) lavenderDark.solidAccent else Color(0xFF551594)
        SAGE -> if (dark) Color(0xFF38DCA7) else Color(0xFF004939)
    }

    fun headerColors(dark: Boolean): List<Color> = when (this) {
        CLASSIC -> listOf(Color.Transparent, Color.Transparent)
        PEACH -> if (dark) listOf(Color(0xFF472157), Color(0xFF862947))
            else listOf(Color(0xFFDD719D), Color(0xFFFF997C))
        LAVENDER -> if (dark) listOf(Color(0xFF302571), Color(0xFF762F83))
            else listOf(Color(0xFF888AF3), Color(0xFFE481CF))
        SAGE -> if (dark) listOf(Color(0xFF064454), Color(0xFF106346))
            else listOf(Color(0xFF44B4AE), Color(0xFF8CCD8C))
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
    background = Color(0xFFDBA7AF),
    surface = Color(0xFFF8BAC1),
    surfaceVariant = Color(0xFFE48DA5),
    card = Color(0xFFF7ACB3),
    textPrimary = Color(0xFF2B0C1A),
    textSecondary = Color(0xFF53122A),
    textTertiary = Color(0xFF671C3E),
    divider = Color(0xFFB66882),
)

private val peachDark = TickPalette(
    isDark = true,
    background = Color(0xFF201728),
    surface = Color(0xFF33203D),
    surfaceVariant = Color(0xFF5D1A3E),
    card = Color(0xFF48213E),
    textPrimary = Color(0xFFFFEEF5),
    textSecondary = Color(0xFFFFCADF),
    textTertiary = Color(0xFFFFA7CD),
    divider = Color(0xFF873665),
)

private val lavenderLight = TickPalette(
    isDark = false,
    background = Color(0xFFB8ACEA),
    surface = Color(0xFFD6BFFB),
    surfaceVariant = Color(0xFFAD88E8),
    card = Color(0xFFCBB2FC),
    textPrimary = Color(0xFF210E39),
    textSecondary = Color(0xFF361865),
    textTertiary = Color(0xFF481876),
    divider = Color(0xFF8C66C3),
)

private val lavenderDark = TickPalette(
    isDark = true,
    background = Color(0xFF1C1831),
    surface = Color(0xFF2B2044),
    surfaceVariant = Color(0xFF432374),
    card = Color(0xFF392858),
    textPrimary = Color(0xFFFBF5FF),
    textSecondary = Color(0xFFE5D5FF),
    textTertiary = Color(0xFFCCB5F6),
    divider = Color(0xFF704EA1),
    solidAccent = Color(0xFFFFD849),
)

private val sageLight = TickPalette(
    isDark = false,
    background = Color(0xFF85C5AF),
    surface = Color(0xFFA2D9C0),
    surfaceVariant = Color(0xFF65BC9B),
    card = Color(0xFF91D6B4),
    textPrimary = Color(0xFF08291E),
    textSecondary = Color(0xFF09392F),
    textTertiary = Color(0xFF114538),
    divider = Color(0xFF408D7D),
)

private val sageDark = TickPalette(
    isDark = true,
    background = Color(0xFF0B2428),
    surface = Color(0xFF123538),
    surfaceVariant = Color(0xFF074541),
    card = Color(0xFF144439),
    textPrimary = Color(0xFFEDFFF7),
    textSecondary = Color(0xFFC3F5DF),
    textTertiary = Color(0xFF98DDC1),
    divider = Color(0xFF21816C),
)
