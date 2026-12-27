package com.bettertick.ui.theme

import androidx.compose.ui.graphics.Color
import com.bettertick.R

/** Optional presentation only. The saved color theme and light/dark preference are independent. */
enum class StyleSkin(val key: String, val label: String, val paletteLabel: String, val mark: String) {
    CLASSIC("classic", "기본 스타일", "원래 디자인", ""),
    PEACH("peach", "복숭아 노트", "베리 소다", "✿"),
    LAVENDER("lavender", "라벤더 꿈", "별빛 보라", "✦"),
    SAGE("sage", "초록 정원", "레몬 정원", "❋"),
    OCEAN("ocean", "고래의 바다", "파도 소다", "≋"),
    MAPLE("maple", "여우의 숲", "메이플 라떼", "✧");

    val isCozy: Boolean get() = this != CLASSIC

    /** Small vector stickers can be used by Compose and by the home screen launcher. */
    val stickerRes: Int? get() = when (this) {
        CLASSIC -> null
        LAVENDER -> R.drawable.skin_moon_bunny
        PEACH -> R.drawable.skin_peach_kitten
        SAGE -> R.drawable.skin_garden_bear
        OCEAN -> R.drawable.skin_ocean_whale
        MAPLE -> R.drawable.skin_maple_fox
    }

    fun palette(dark: Boolean): TickPalette = when (this) {
        CLASSIC -> if (dark) TickDarkPalette else TickLightPalette
        PEACH -> if (dark) peachDark else peachLight
        LAVENDER -> if (dark) lavenderDark else lavenderLight
        SAGE -> if (dark) sageDark else sageLight
        OCEAN -> if (dark) oceanDark else oceanLight
        MAPLE -> if (dark) mapleDark else mapleLight
    }

    fun accent(dark: Boolean): Color? = when (this) {
        CLASSIC -> null
        PEACH -> if (dark) Color(0xFFFF9DBB) else Color(0xFFA61355)
        LAVENDER -> if (dark) Color(0xFFC4B3FF) else Color(0xFF4D39B1)
        SAGE -> if (dark) Color(0xFFFFD166) else Color(0xFF10644A)
        OCEAN -> if (dark) Color(0xFF7EE6FB) else Color(0xFF075397)
        MAPLE -> if (dark) Color(0xFFFFB77D) else Color(0xFF91360F)
    }

    fun onAccent(dark: Boolean): Color =
        if (isCozy && dark) palette(true).background else Color.White

    /** Character and palette share stable keys. Never apply a character palette to Classic. */
    internal fun resolveColors(savedKey: String?): StyleSkin =
        if (isCozy) fromKey(savedKey).takeIf { it.isCozy } ?: this else CLASSIC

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
    background = Color(0xFFF4F0FF),
    surface = Color(0xFFFFFAFF),
    surfaceVariant = Color(0xFF9FE6DE),
    card = Color(0xFFFFFEFF),
    textPrimary = Color(0xFF241F3C),
    textSecondary = Color(0xFF494568),
    textTertiary = Color(0xFF6B6081),
    divider = Color(0xFFDED8F2),
)

private val peachDark = TickPalette(
    isDark = true,
    background = Color(0xFF101529),
    surface = Color(0xFF1A233B),
    surfaceVariant = Color(0xFF135059),
    card = Color(0xFF263044),
    textPrimary = Color(0xFFFFF8FB),
    textSecondary = Color(0xFFC9D9F4),
    textTertiary = Color(0xFFA3B6DB),
    divider = Color(0xFF394963),
)

private val lavenderLight = TickPalette(
    isDark = false,
    background = Color(0xFFEAF3FF),
    surface = Color(0xFFF5FBFF),
    surfaceVariant = Color(0xFFE1D0FF),
    card = Color(0xFFFEFCFF),
    textPrimary = Color(0xFF251E4A),
    textSecondary = Color(0xFF464871),
    textTertiary = Color(0xFF60657E),
    divider = Color(0xFFCFDDF2),
)

private val lavenderDark = TickPalette(
    isDark = true,
    background = Color(0xFF1C152C),
    surface = Color(0xFF261F40),
    surfaceVariant = Color(0xFF383D75),
    card = Color(0xFF352A47),
    textPrimary = Color(0xFFFFF9FF),
    textSecondary = Color(0xFFE1D9FF),
    textTertiary = Color(0xFFB8ABDC),
    divider = Color(0xFF53486E),
    focusAccent = Color(0xFFFFD464),
)

private val sageLight = TickPalette(
    isDark = false,
    background = Color(0xFFFFF5E6),
    surface = Color(0xFFFFFBED),
    surfaceVariant = Color(0xFFFFDB7E),
    card = Color(0xFFFFFFFB),
    textPrimary = Color(0xFF19352E),
    textSecondary = Color(0xFF524E34),
    textTertiary = Color(0xFF716448),
    divider = Color(0xFFEADFC2),
)

private val sageDark = TickPalette(
    isDark = true,
    background = Color(0xFF0F1E1B),
    surface = Color(0xFF152F2B),
    surfaceVariant = Color(0xFF224D45),
    card = Color(0xFF1F3B34),
    textPrimary = Color(0xFFF5FFF3),
    textSecondary = Color(0xFFD4E6D7),
    textTertiary = Color(0xFFA4BFAF),
    divider = Color(0xFF35574B),
)

private val oceanLight = TickPalette(
    isDark = false,
    background = Color(0xFFE9F9FF),
    surface = Color(0xFFF4FDFF),
    surfaceVariant = Color(0xFFB3E4FF),
    card = Color(0xFFFCFFFF),
    textPrimary = Color(0xFF11304A),
    textSecondary = Color(0xFF284D67),
    textTertiary = Color(0xFF50677A),
    divider = Color(0xFFC1DFEF),
)

private val oceanDark = TickPalette(
    isDark = true,
    background = Color(0xFF0D1B25),
    surface = Color(0xFF132938),
    surfaceVariant = Color(0xFF164568),
    card = Color(0xFF21353D),
    textPrimary = Color(0xFFF0FDFF),
    textSecondary = Color(0xFFBDDDEB),
    textTertiary = Color(0xFF96BDD1),
    divider = Color(0xFF34566B),
)

private val mapleLight = TickPalette(
    isDark = false,
    background = Color(0xFFFFF0EA),
    surface = Color(0xFFFFF8F1),
    surfaceVariant = Color(0xFFFFD2B0),
    card = Color(0xFFFFFDFA),
    textPrimary = Color(0xFF40231F),
    textSecondary = Color(0xFF664331),
    textTertiary = Color(0xFF79594C),
    divider = Color(0xFFF0D2C5),
)

private val mapleDark = TickPalette(
    isDark = true,
    background = Color(0xFF231715),
    surface = Color(0xFF30201E),
    surfaceVariant = Color(0xFF643333),
    card = Color(0xFF452C2A),
    textPrimary = Color(0xFFFFF6E9),
    textSecondary = Color(0xFFF4D3BA),
    textTertiary = Color(0xFFD5AA97),
    divider = Color(0xFF704941),
)
