package com.bettertick.ui.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * App-wide appearance state, mirroring TickTick's 설정 > 외관:
 *  - a color theme (accent) — 기본값 is TickTick blue on a light page,
 *  - light vs dark (어둠) pages,
 *  - "시스템 어두운 모드 따르기" which switches to dark when the OS is dark.
 *
 * Backed by snapshot state so every token getter in Color.kt recomposes
 * when the user applies a theme, and persisted to SharedPreferences so the
 * choice survives restarts.
 */
object ThemeState {
    private const val PREFS = "bettertick_theme"
    private const val KEY_ACCENT = "accent"
    private const val KEY_DARK = "dark"
    private const val KEY_FOLLOW_SYSTEM = "follow_system"
    private const val KEY_NAME = "name"
    private const val KEY_SKIN = "style_skin"

    const val DEFAULT_THEME_NAME = "기본값"
    const val DARK_THEME_NAME = "어둠"

    private var baseAccentColor by mutableStateOf(TickBlue)
    var styleSkin by mutableStateOf(StyleSkin.CLASSIC)
        private set
    val colorThemeAccent: Color get() = baseAccentColor
    private var paletteChoices by mutableStateOf(emptyMap<StyleSkin, StyleSkin>())
    private fun paletteKey(skin: StyleSkin) = "palette_for_" + skin.key
    internal fun colorsFor(skin: StyleSkin): StyleSkin = paletteChoices[skin] ?: skin
    internal val paletteSkin: StyleSkin get() = colorsFor(styleSkin)
    val accentColor: Color get() = paletteSkin.accent(isDark) ?: baseAccentColor
    val onAccentColor: Color get() = paletteSkin.onAccent(isDark)
    var themeName by mutableStateOf(DEFAULT_THEME_NAME)
        private set
    /** User picked a dark theme (어둠). */
    var darkTheme by mutableStateOf(false)
        private set
    var followSystemDark by mutableStateOf(false)
        private set
    /** Updated by [BetterTickTheme] from the OS configuration. */
    var systemInDark by mutableStateOf(false)

    val isDark: Boolean get() = darkTheme || (followSystemDark && systemInDark)
    val palette: TickPalette get() = paletteSkin.palette(isDark)

    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        baseAccentColor = Color(prefs.getInt(KEY_ACCENT, TickBlue.toArgb()))
        styleSkin = StyleSkin.fromKey(prefs.getString(KEY_SKIN, null))
        paletteChoices = StyleSkin.entries.filter { it.isCozy }.associateWith { skin ->
            skin.resolveColors(prefs.getString(paletteKey(skin), null))
        }
        darkTheme = prefs.getBoolean(KEY_DARK, false)
        followSystemDark = prefs.getBoolean(KEY_FOLLOW_SYSTEM, false)
        themeName = prefs.getString(KEY_NAME, null)
            ?: if (darkTheme) DARK_THEME_NAME else DEFAULT_THEME_NAME
    }

    /** Apply a color theme. [dark] = true for the 어둠 theme. */
    fun applyTheme(name: String, accent: Color, dark: Boolean) {
        themeName = name
        baseAccentColor = accent
        darkTheme = dark
        save()
    }

    fun updateFollowSystemDark(enabled: Boolean) {
        followSystemDark = enabled
        save()
    }

    /** Back-compat: change only the accent, keeping the current mode. */
    fun setTheme(color: Color) {
        baseAccentColor = color
        save()
    }

    fun applyStyleSkin(skin: StyleSkin) {
        styleSkin = skin
        save()
    }

    /** Remember colors per character without rewriting the original theme or day/night mode. */
    internal fun applyPalette(colors: StyleSkin) {
        val skin = styleSkin
        if (!skin.isCozy || !colors.isCozy || colors == paletteSkin) return
        paletteChoices = paletteChoices + (skin to colors)
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()
            ?.putString(paletteKey(skin), colors.key)?.apply()
    }

    private fun save() {
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()
            ?.putInt(KEY_ACCENT, baseAccentColor.toArgb())
            ?.putBoolean(KEY_DARK, darkTheme)
            ?.putBoolean(KEY_FOLLOW_SYSTEM, followSystemDark)
            ?.putString(KEY_NAME, themeName)
            ?.putString(KEY_SKIN, styleSkin.key)
            ?.apply()
    }
}
