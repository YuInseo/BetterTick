package com.bettertick.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.bettertick.data.model.SELECTABLE_LEAVE_TYPES
import com.bettertick.ui.screens.calendar.components.calendarLeaveInk
import com.bettertick.ui.screens.calendar.skinFilledChip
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

    @Test fun mutedSurfacesKeepCalendarLabelsReadable() {
        val samples = listOf(Color(0xFFF2994A), Color(0xFF5C6BC0), Color(0xFF8A94A6),
            Color(0xFF26A69A), Color(0xFFB997EB), Color.White, Color.Black)
        for (skin in StyleSkin.entries.filter { it.isCozy }) {
            val light = skin.palette(false)
            assertTrue(light.background.luminance() < .5f)
            assertTrue(light.card.luminance() < .6f)
            assertTrue(light.surface.luminance() < .65f)
            for (dark in listOf(false, true)) {
                val p = skin.palette(dark)
                for (kind in SELECTABLE_LEAVE_TYPES) {
                    val ink = calendarLeaveInk(kind, dark, cozy = true)
                    val selected = ink.copy(alpha = .12f).compositeOver(p.background)
                    assertTrue("$skin $dark $kind", contrast(ink, selected) >= 4.5)
                }
                for (base in samples + requireNotNull(skin.accent(dark))) {
                    for (completed in listOf(false, true)) {
                        val chip = skinFilledChip(base, completed, p)
                        if (dark && skin == StyleSkin.LAVENDER && !completed) {
                            assertEquals(p.background, chip.content)
                            assertTrue(chip.background.red > .85f && chip.background.green > .7f && chip.background.blue < .4f)
                        } else if (dark) assertTrue(chip.background.luminance() < .15f)
                        assertTrue("$skin $dark $base $completed", contrast(chip.content, chip.background) >= 4.5)
                    }
                }
            }
        }
    }

    @Test fun lavenderGoldIsSharedByActiveBlocksAndDarkWidgets() {
        val skin = StyleSkin.LAVENDER
        val p = skin.palette(true)
        val gold = Color(0xFFFFD849)
        val custom = Color(0xFF6B42C3)
        assertEquals(gold, skin.accent(true))
        assertEquals(gold, WidgetPalette.resolve("black", skin, false, TickBlue).accent)
        assertEquals(gold, skinFilledChip(gold, false, p).background)
        assertNull(skinFilledChip(gold, false, p).bar)
        assertEquals(custom, skinFilledChip(custom, false, p).bar)
        assertNotEquals(gold, skinFilledChip(gold, true, p).background)
        assertNull(skin.palette(false).solidAccent)
        StyleSkin.entries.filterNot { it == skin }.forEach { assertNull(it.palette(true).solidAccent) }
    }

    @Test fun darkCalendarKeepsActiveColoursDistinctFromFadedTasks() {
        fun spread(c: Color) = maxOf(c.red, c.green, c.blue) - minOf(c.red, c.green, c.blue)
        for (skin in StyleSkin.entries.filter { it.isCozy }) {
            val p = skin.palette(true)
            for (base in listOf(requireNotNull(skin.accent(true)), Color(0xFFB997EB), Color(0xFF26A69A))) {
                val active = skinFilledChip(base, false, p).background
                val completed = skinFilledChip(base, true, p).background
                assertTrue("$skin $base", spread(active) > spread(completed) + .15f)
            }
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
                    if (!night) {
                        for (tint in listOf(Color(0xFFF2994A), Color(0xFF5C6BC0), Color(0xFF5FCB8F), Color.White)) {
                            val pill = tint.copy(alpha = .22f).compositeOver(pal.background)
                            assertTrue(contrast(pal.label(tint), pill) >= 4.5)
                        }
                    }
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
