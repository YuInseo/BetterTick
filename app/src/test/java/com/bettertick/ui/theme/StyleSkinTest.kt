package com.bettertick.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.bettertick.widget.theme.WidgetPalette
import org.junit.Assert.*
import org.junit.Test

class StyleSkinTest {
    @Test fun stableKeysAndUnknownPreferenceFallback() {
        assertEquals(StyleSkin.CLASSIC, StyleSkin.fromKey(null))
        assertEquals(StyleSkin.CLASSIC, StyleSkin.fromKey("obsolete"))
        StyleSkin.entries.forEach { assertEquals(it, StyleSkin.fromKey(it.key)) }
        assertEquals(StyleSkin.entries.size, StyleSkin.entries.map { it.key }.toSet().size)
    }

    @Test fun classicLeavesOriginalPaletteAndAccentUnchanged() {
        assertEquals(TickLightPalette, StyleSkin.CLASSIC.palette(false))
        assertEquals(TickDarkPalette, StyleSkin.CLASSIC.palette(true))
        assertNull(StyleSkin.CLASSIC.accent(false))
        assertNull(StyleSkin.CLASSIC.accent(true))
    }

    @Test fun cozySkinsHaveReadableTextAndSelectedDateInLightAndDark() {
        for (skin in StyleSkin.entries.filter { it.isCozy }) {
            for (dark in listOf(false, true)) {
                val p = skin.palette(dark)
                val accent = requireNotNull(skin.accent(dark))
                assertEquals(dark, p.isDark)
                assertTrue(contrast(p.textPrimary, p.background) >= 4.5)
                assertTrue(contrast(p.textSecondary, p.card) >= 4.5)
                assertTrue(contrast(accent, skin.onAccent(dark)) >= 4.5)
                assertTrue(contrast(accent, p.background) >= 4.5)
                assertTrue(contrast(p.textTertiary, p.background) >= 4.5)
                assertTrue(contrast(p.textPrimary, p.surface) >= 4.5)
                assertTrue(contrast(p.textPrimary, p.surfaceVariant) >= 4.5)
                assertTrue(contrast(accent, p.card) >= 4.5)
                skin.headerColors(dark).forEach { assertTrue(contrast(p.textPrimary, it) >= 4.5) }
            }
            assertNotEquals(skin.palette(false), skin.palette(true))
        }
    }

    @Test fun widgetSkinsKeepOpacityAndContrastWithIndependentBrightness() {
        for (skin in StyleSkin.entries.filter { it.isCozy }) {
            for (dark in listOf(false, true)) {
                for (theme in listOf("app", "black", "gray", "white")) {
                    val pal = WidgetPalette.resolve(theme, skin, dark, TickBlue)
                    val night = when (theme) {
                        "black", "gray" -> true
                        "white" -> false
                        else -> dark
                    }
                    assertEquals(skin.accent(night), pal.accent)
                    assertEquals(skin.palette(night).textPrimary, pal.text)
                    assertTrue(contrast(pal.text, pal.background) >= 4.5)
                    assertTrue(contrast(pal.text2, pal.background) >= 4.5)
                    assertTrue(contrast(pal.accent, pal.background) >= 4.5)
                    assertTrue(contrast(pal.text, pal.menu) >= 4.5)
                    assertTrue(contrast(pal.complete, pal.background) >= 4.5)
                    for (ink in listOf(pal.sunday, pal.saturday)) {
                        assertTrue(contrast(ink, pal.menu) >= 4.5)
                        assertTrue(contrast(ink, pal.background) >= 4.5)
                    }
                    assertEquals(0f, pal.backdrop(-1).alpha, 0f)
                    assertEquals(.6f, pal.backdrop(60).alpha, .005f)
                    assertEquals(pal.background, pal.backdrop(120))
                }
            }
        }
        val original = WidgetPalette.resolve("app", StyleSkin.CLASSIC, false, TickBlue)
        assertEquals(Color(0xFF191A1D), original.background)
        assertEquals(TickBlue, original.accent)
    }

    private fun contrast(a: Color, b: Color): Double {
        val high = maxOf(a.luminance(), b.luminance()).toDouble()
        val low = minOf(a.luminance(), b.luminance()).toDouble()
        return (high + 0.05) / (low + 0.05)
    }
}
