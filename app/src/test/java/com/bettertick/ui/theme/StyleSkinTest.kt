package com.bettertick.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.bettertick.data.model.SELECTABLE_LEAVE_TYPES
import com.bettertick.ui.screens.calendar.components.calendarLeaveInk
import com.bettertick.ui.screens.calendar.components.selectedDateBadgeTint
import com.bettertick.ui.screens.calendar.photos.photoRetryAccent
import com.bettertick.ui.screens.calendar.skinFilledChip
import com.bettertick.ui.screens.calendar.CalendarChipStyle
import com.bettertick.ui.screens.calendar.calendarChipColors
import com.bettertick.ui.screens.tasks.SwipeAction
import com.bettertick.ui.screens.tasks.components.tint
import com.bettertick.widget.theme.WidgetPalette
import org.junit.Assert.*
import org.junit.Test

class StyleSkinTest {
    @Test fun eachCharacterHasItsOwnArtworkAndReadableMenuSelection() {
        val skins = StyleSkin.entries.filter { it.isCozy }
        assertEquals(skins.size, skins.mapNotNull { it.stickerRes }.distinct().size)
        assertEquals(StyleSkin.OCEAN, StyleSkin.fromKey("ocean"))
        assertEquals(StyleSkin.MAPLE, StyleSkin.fromKey("maple"))
        for (skin in StyleSkin.entries) for (dark in listOf(false, true)) {
            val palette = skin.palette(dark)
            val accent = skin.accent(dark) ?: TickBlue
            val active = palette.tabFill(accent)
            assertTrue(contrast(accent.readableOn(active), active) >= 4.5)
            assertTrue(contrast(palette.textPrimary.readableOn(palette.card), palette.card) >= 4.5)
        }
    }

    @Test fun characterColorsHaveIndependentKeysAndSafeFallbacks() {
        val skins = StyleSkin.entries.filter { it.isCozy }
        assertEquals(skins.size, skins.map { it.paletteLabel }.distinct().size)
        for (skin in skins) {
            assertEquals(skin, skin.resolveColors(null))
            assertEquals(skin, skin.resolveColors("unknown"))
            assertEquals(skin, skin.resolveColors("classic"))
            assertEquals(StyleSkin.CLASSIC, StyleSkin.CLASSIC.resolveColors(skin.key))
            for (choice in skins) {
                val picked = skin.resolveColors(choice.key)
                assertEquals(choice, picked)
                for (night in listOf(false, true)) {
                    val p = picked.palette(night)
                    val accent = requireNotNull(picked.accent(night))
                    assertTrue(contrast(accent, p.surfaceVariant) >= 4.5)
                    assertTrue(contrast(accent, p.card) >= 4.5)
                    assertTrue(contrast(accent, p.tabFill(accent)) >= 4.5)
                    if (choice != skin) {
                        assertNotEquals(skin.palette(night).background, p.background)
                        assertNotEquals(skin.palette(night).surfaceVariant, p.surfaceVariant)
                        assertNotEquals(skin.accent(night), accent)
                    }
                }
            }
        }
    }

    @Test fun shiftSwitchesAndWorkerHeaderReadOnTheirActualSurfaces() {
        for (skin in StyleSkin.entries) for (dark in listOf(false, true)) {
            val p = skin.palette(dark)
            val card = if (!dark && !skin.isCozy) Color.White else p.card
            val header = if (skin.isCozy) p.surfaceVariant else if (dark) p.background else Color(0xFFF3F4F6)
            for (tone in listOf(p.textSecondary, skin.accent(dark) ?: TickBlue)) {
                val track = tone.controlOn(card)
                val fill = if (skin.isCozy) p.labelFill(track) else card
                assertTrue(contrast(track, card) >= 3.0)
                assertTrue(contrast(track.swatchInk, track) >= 3.0)
                assertTrue(contrast(track.controlOn(fill), fill) >= 3.0)
                assertTrue(contrast(tone.readableOn(header), header) >= 4.5)
            }
            assertTrue(contrast(p.textPrimary.readableOn(card), card) >= 4.5)
        }
    }

    @Test fun workerShortcutDateRingsAndLeaveTilesAcrossSkins() {
        for (skin in StyleSkin.entries) for (dark in listOf(false, true)) {
            val p = skin.palette(dark)
            val accent = skin.accent(dark) ?: TickBlue
            val neutral = p.textPrimary.copy(alpha = if (dark) .07f else .055f).compositeOver(p.surface)
            assertTrue(contrast(p.textPrimary.readableOn(neutral), neutral) >= 4.5)
            for (tone in SELECTABLE_LEAVE_TYPES.map { com.bettertick.ui.screens.tasks.components.leaveColor(it) } + accent) {
                val fill = p.labelFill(tone)
                assertTrue(contrast(tone.readableOn(fill), fill) >= 4.5)
                assertTrue(contrast(tone.controlOn(p.surface), p.surface) >= 3.0)
            }
            for (surface in listOf(p.card, Color.White)) {
                assertTrue(contrast(accent.controlOn(surface), surface) >= 3.0)
                for (code in listOf("주", "야", "비", "휴", "일근", "당직")) {
                    val tone = workShiftColor(code, dark) ?: p.textPrimary
                    assertTrue(contrast(tone.readableOn(surface), surface) >= 4.5)
                }
            }
        }
    }

    @Test fun listDestinationsHaveReadableLabelsAndFolderIcons() {
        for (skin in StyleSkin.entries) for (dark in listOf(false, true)) {
            val p = skin.palette(dark)
            val accent = skin.accent(dark) ?: TickBlue
            val selected = accent.readableOn(p.surface, 3.2f)
            assertTrue(contrast(selected.swatchInk, selected) >= 3.0)
            assertTrue(contrast(selected.readableOn(p.surfaceVariant), p.surfaceVariant) >= 4.5)
            assertTrue(contrast(OverdueRed.readableOn(p.background), p.background) >= 4.5)
            for (fill in listOf(p.surface, p.labelFill(accent), p.surfaceVariant)) {
                assertTrue(contrast(accent.readableOn(fill), fill) >= 4.5)
                assertTrue(contrast(p.textSecondary.readableOn(fill), fill) >= 4.5)
                for (ink in listOf(Color.White, Color.Black, Color(0xFFFF8C00), fill)) {
                    assertTrue(contrast(ink.readableOn(fill, 3.2f), fill) >= 3.0)
                }
            }
        }
    }

    @Test fun dateButtonsAndSelectedDayStayReadableAcrossSkins() {
        for (skin in StyleSkin.entries) for (dark in listOf(false, true)) {
            val p = skin.palette(dark)
            val primary = skin.accent(dark) ?: TickBlue
            val accent = primary.readableOn(p.surface)
            val fill = p.labelFill(accent)
            val card = p.surfaceVariant
            for (ink in listOf(p.textPrimary, p.textSecondary)) {
                assertTrue("duration info", contrast(ink.readableOn(card), card) >= 4.5)
            }
            for (ink in listOf(primary, p.textSecondary, p.textTertiary, Color.White, Color.Black)) {
                assertTrue("all day switch", contrast(ink.controlOn(card), card) >= 3.0)
            }
            assertTrue("series change title", contrast(p.textPrimary, p.surface) >= 4.5)
            assertTrue("series change scope", contrast(p.textSecondary.readableOn(p.surface), p.surface) >= 4.5)
            assertTrue("series confirmation", contrast(accent, p.surface) >= 4.5)
            assertTrue("invalid repeat end", contrast(OverdueRed.readableOn(p.surface), p.surface) >= 4.5)
            assertTrue(contrast(accent.readableOn(fill), fill) >= 4.5)
            assertTrue(contrast(p.textSecondary.readableOn(p.surface).readableOn(fill), fill) >= 4.5)
            assertTrue(contrast(skin.onAccent(dark).readableOn(primary), primary) >= 4.5)
        }
    }

    @Test fun recurringDeleteChoicesReadOnEverySurface() {
        for (skin in StyleSkin.entries) for (dark in listOf(false, true)) {
            val p = skin.palette(dark)
            for (ink in listOf(skin.accent(dark) ?: TickBlue, p.textSecondary, OverdueRed)) {
                assertTrue("$skin $dark", contrast(ink.readableOn(p.surface), p.surface) >= 4.5)
            }
        }
    }

    @Test fun variableActionsAndHeadersReadOnAllPastelSkins() {
        for (skin in StyleSkin.entries.filter { it.isCozy }) for (dark in listOf(false, true)) {
            val palette = skin.palette(dark)
            val accent = requireNotNull(skin.accent(dark))
            assertTrue(contrast(palette.textPrimary, palette.surfaceVariant) >= 4.5)
            assertTrue(contrast(accent, skin.onAccent(dark)) >= 4.5)
            assertTrue(contrast(accent, palette.card) >= 4.5)
            assertTrue(contrast(accent.readableOn(palette.labelFill(accent)), palette.labelFill(accent)) >= 4.5)
        }
    }

    @Test fun swipeIconsUseTheActiveSkinAndStayLegibleOnTheirCircles() {
        for (skin in StyleSkin.entries) for (dark in listOf(false, true)) {
            val p = skin.palette(dark)
            val accent = skin.accent(dark) ?: TickBlue
            assertEquals(accent, SwipeAction.COMPLETE.tint(p, accent))
            assertNotEquals(SwipeAction.MOVE.tint(p, accent), SwipeAction.DELETE.tint(p, accent))
            for (action in SwipeAction.entries.filterNot { it == SwipeAction.NONE }) {
                val ink = action.tint(p, accent)
                val fill = p.labelFill(ink)
                assertTrue("$skin $action", contrast(ink.readableOn(fill), fill) >= 4.5f)
            }
        }
    }

    @Test fun quickAddDatesKeepContrastAcrossSkins() {
        for (skin in StyleSkin.entries) for (dark in listOf(false, true)) {
            val p = skin.palette(dark)
            for (tint in listOfNotNull(skin.accent(dark), p.focusAccent, TickBlue, OverdueRed, Color.White, Color.Black, Color(0xFFD5DBDB))) {
                val fill = tint.copy(alpha = .15f).compositeOver(p.surface)
                assertTrue("$skin $dark quick add date", contrast(tint.readableOn(fill), fill) >= 4.5)
            }
        }
    }

    @Test fun photoGroupLabelsAndEditorControlsKeepContrast() {
        for (skin in StyleSkin.entries) for (dark in listOf(false, true)) {
            val p = skin.palette(dark)
            assertTrue(contrast(p.textSecondary.readableOn(p.surfaceVariant), p.surfaceVariant) >= 4.5)
            assertTrue(contrast(p.textSecondary.controlOn(p.surfaceVariant), p.surfaceVariant) >= 3.0)
            assertTrue(contrast(p.textTertiary.controlOn(p.surface), p.surface) >= 3.0)
            assertTrue("photo caption", contrast(p.textPrimary, p.surface) >= 4.5)
            assertTrue("trash notice", contrast(p.textSecondary.readableOn(p.surface), p.surface) >= 4.5)
            assertTrue("photo conflict", contrast(OverdueRed.readableOn(p.surface), p.surface) >= 4.5)
            for (accent in listOfNotNull(skin.accent(dark), Color.White, Color.Black, Color(0xFFD5DBDB), TickBlue)) {
                val fill = p.labelFill(accent)
                assertTrue("group draft notice", contrast(p.textPrimary.readableOn(fill), fill) >= 4.5)
                assertTrue("save group copy", contrast(accent.readableOn(fill), fill) >= 4.5)
                assertTrue(contrast(accent.controlOn(fill), fill) >= 3.0)
                assertTrue(contrast(accent.readableOn(p.background), p.background) >= 4.5)
                assertTrue(contrast(p.surface, accent.readableOn(p.surface)) >= 4.5)
            }
        }
    }

    @Test fun calendarPhotoMarkersActionsAndDriveSheetStayLegible() {
        for (skin in StyleSkin.entries) for (dark in listOf(false, true)) {
            val p = skin.palette(dark)
            assertTrue(contrast(p.textPrimary, p.surface) >= 4.5)
            assertTrue(contrast(p.textPrimary, p.surfaceVariant) >= 4.5)
            assertTrue(contrast(p.textSecondary.readableOn(p.surface), p.surface) >= 4.5)
            assertTrue(contrast(p.textSecondary.readableOn(p.surfaceVariant), p.surfaceVariant) >= 4.5)
            val card = if (!skin.isCozy && !dark) Color.White else p.card
            assertTrue("Drive file label", contrast(p.textSecondary.readableOn(card), card) >= 4.5)
            for (accent in listOfNotNull(skin.accent(dark), p.focusAccent, Color.White, Color.Black, Color(0xFFD5DBDB), TickBlue)) {
                val usage = accent.readableOn(card)
                val track = p.labelFill(usage)
                assertTrue("Daydrift usage", contrast(usage, card) >= 4.5)
                assertTrue("Photo retry", contrast(photoRetryAccent(accent), Color.Black) >= 4.5)
                assertTrue("Guide icons", contrast(accent.controlOn(p.surface), p.surface) >= 3.0)
                val folder = accent.readableOn(p.surface).controlOn(p.surfaceVariant)
                assertTrue("Drive folder", contrast(folder, p.surfaceVariant) >= 3.0)
                assertTrue("Drive progress", contrast(usage.controlOn(track), track) >= 3.0)
                assertTrue("Google progress", contrast(usage.copy(alpha = .6f).controlOn(track), track) >= 3.0)
                assertTrue("photo marker on $skin, dark=$dark", contrast(accent.readableOn(p.background), p.background) >= 4.5)
                assertTrue(contrast(p.surface, accent.readableOn(p.surface)) >= 4.5)
            }
        }
    }

    @Test fun diaryDatesMoodOutlinesAndDraftActionsKeepContrast() {
        for (skin in StyleSkin.entries) for (dark in listOf(false, true)) {
            val p = skin.palette(dark)
            val strip = if (skin.isCozy) p.surface else p.background
            val paper = if (skin.isCozy) p.surface else p.card
            assertTrue(contrast(p.textTertiary.readableOn(paper), paper) >= 4.5)
            for (saved in listOf(Color.White, Color.Black, Color(0xFFD5DBDB), TickBlue)) {
                val accent = skin.accent(dark) ?: saved
                val selected = if (skin.isCozy) accent.copy(alpha = if (dark) .22f else .15f)
                    .compositeOver(p.surface) else accent
                val banner = p.labelFill(accent)
                assertTrue(contrast(p.textPrimary.readableOn(selected), selected) >= 4.5)
                assertTrue(contrast(accent.readableOn(strip), strip) >= 4.5)
                assertTrue(contrast(accent.controlOn(strip), strip) >= 3)
                assertTrue(contrast(accent.controlOn(paper), paper) >= 3)
                assertTrue(contrast(accent.controlOn(banner), banner) >= 3)
                assertTrue(contrast(p.textPrimary, banner) >= 4.5)
                assertTrue(contrast(accent.readableOn(banner), banner) >= 4.5)
                assertTrue(contrast(p.textSecondary.readableOn(banner), banner) >= 4.5)
            }
        }
    }

    @Test fun darkCardsStandOutAndActiveTabsReadDirectlyOnTheBar() {
        for (skin in StyleSkin.entries) {
            val dark = skin.palette(true)
            assertTrue("$skin dark card", contrast(dark.background, dark.card) >= 1.25)
            assertTrue("$skin dark header", dark.surfaceVariant.luminance() > dark.card.luminance())
            for (night in listOf(false, true)) {
                val p = skin.palette(night)
                val bar = if (skin.isCozy) p.surface else p.background
                val ink = p.focusAccent ?: skin.accent(night) ?: TickBlue
                assertTrue(contrast(ink.readableOn(bar), bar) >= 4.5)
                assertTrue(contrast(p.plannerSecondary, bar) >= 4.5)
            }
        }
    }

    @Test fun relativeDayBadgesCalendarButtonsAndHoveredTabsStayReadable() {
        for (skin in StyleSkin.entries) for (dark in listOf(false, true)) {
            val p = skin.palette(dark)
            assertTrue(contrast(p.textPrimary, p.background) >= 4.5)
            assertTrue(contrast(p.textSecondary.readableOn(p.background), p.background) >= 4.5)
            assertTrue(contrast(p.textPrimary, p.card) >= 4.5)
            for (saved in listOf(Color.White, Color.Black, TickBlue, Color(0xFFD5DBDB))) {
                val accent = skin.accent(dark) ?: saved
                val bar = if (skin.isCozy) p.surface else p.background
                assertTrue("$skin $dark hovered tab", contrast(accent.readableOn(bar), bar) >= 4.5)
                assertTrue(contrast(accent.readableOn(p.background), p.background) >= 4.5)
                for (color in listOfNotNull(accent, p.focusAccent)) {
                    val fill = p.labelFill(color)
                    assertTrue("$skin $dark relative date and calendar view", contrast(color.readableOn(fill), fill) >= 4.5)
                }
                assertTrue(contrast(accent.readableOn(p.card, 3f), p.card) >= 3)
            }
        }
    }

    @Test fun taskDrawerShortcutsAndCountsStayLegibleAcrossSkins() {
        for (skin in StyleSkin.entries) for (dark in listOf(false, true)) {
            val palette = skin.palette(dark)
            val grouped = !dark && !skin.isCozy
            val page = if (grouped) Color(0xFFF3F4F6) else palette.background
            val card = if (grouped) Color.White else palette.card
            for (accent in listOfNotNull(skin.accent(dark), TickBlue, Color(0xFFD5DBDB), Color.White, Color.Black)) {
                val fill = palette.labelFill(accent)
                for (surface in listOf(page, card, fill, palette.surfaceVariant)) {
                    assertTrue("count tint", contrast(palette.textTertiary.readableOn(surface), surface) >= 4.5)
                    assertTrue("selection", contrast(accent.readableOn(surface), surface) >= 4.5)
                    assertTrue("count", contrast(palette.textSecondary.readableOn(surface), surface) >= 4.5)
                    assertTrue("name", contrast(palette.textPrimary.readableOn(surface), surface) >= 4.5)
                    for (icon in listOf(accent, Color(0xFFF6BD82), Color(0xFF55968A))) {
                        assertTrue("list icon", contrast(icon.controlOn(surface), surface) >= 3.0)
                    }
                }
            }
        }
    }

    @Test fun settingsOverviewKeepsProfileIconsAndActiveAppearanceReadable() {
        for (skin in StyleSkin.entries) for (dark in listOf(false, true)) {
            val palette = skin.palette(dark)
            val grouped = !dark && !skin.isCozy
            val page = if (grouped) Color(0xFFF3F4F6) else palette.background
            val card = if (grouped) Color.White else palette.card
            for (surface in listOf(page, card)) {
                assertTrue(contrast(palette.textSecondary.readableOn(surface), surface) >= 4.5)
            }
            assertTrue(contrast(OverdueRed.readableOn(card), card) >= 4.5)
            assertTrue("option descriptions", contrast(palette.textTertiary.readableOn(card), card) >= 4.5)
            assertTrue("category arrows", contrast(palette.textTertiary.controlOn(card), card) >= 3.0)
            for (swatch in listOf(Color(0xFFF2994A), Color(0xFFF2C94C), Color.White, Color.Black)) {
                assertTrue("shift selection", contrast(Color.White.readableOn(swatch), swatch) >= 4.5)
            }
            for (accent in listOfNotNull(skin.accent(dark), TickBlue, Color(0xFFD5DBDB), Color.White, Color.Black)) {
                val fill = palette.labelFill(accent)
                assertTrue("profile", contrast(accent.readableOn(fill), fill) >= 4.5)
                assertTrue("settings icon", contrast(accent.controlOn(fill), fill) >= 3.0)
                assertTrue("theme name", contrast(accent.readableOn(card), card) >= 4.5)
                assertTrue("theme outline", contrast(accent.controlOn(card), card) >= 3.0)
            }
        }
    }

    @Test fun searchTextAndControlsKeepContrastAcrossSkins() {
        for (skin in StyleSkin.entries) for (dark in listOf(false, true)) {
            val p = skin.palette(dark)
            val accents = listOfNotNull(skin.accent(dark), TickBlue, Color(0xFFD5DBDB), Color(0xFF262222))
            for (surface in listOf(p.background, p.card)) {
                assertTrue(contrast(p.textPrimary, surface) >= 4.5)
                assertTrue(contrast(p.textSecondary.readableOn(surface), surface) >= 4.5)
                for (tint in accents) {
                    assertTrue(contrast(tint.readableOn(surface), surface) >= 4.5)
                    assertTrue(contrast(tint.controlOn(surface), surface) >= 3.0)
                }
            }
            for (tint in accents) {
                val fill = p.labelFill(tint)
                assertTrue(contrast(tint.readableOn(fill), fill) >= 4.5)
            }
        }
    }

    @Test fun previewTextAndSelectionsStayLegibleOnSavedAndPresetColors() {
        val grays = (0..255).map { Color(it, it, it) }
        val swatches = grays + listOf(TickBlue, Color(0xFFD5DBDB), Color(0xFF3FB7A0), Color(0xFFF0B27A))
        for (accent in swatches) {
            assertTrue("preview label on $accent", contrast(accent.swatchInk, accent) >= 4.5)
            for (skin in StyleSkin.entries) for (dark in listOf(false, true)) {
                val p = skin.palette(dark)
                val muted = p.labelFill(accent)
                assertTrue("applied theme", contrast(accent.readableOn(muted), muted) >= 4.5)
                assertTrue("selection outline", contrast(accent.controlOn(p.background), p.background) >= 3.0)
            }
        }
    }

    @Test fun appearanceControlsStayVisibleWithLightAndDarkSavedAccents() {
        for (skin in StyleSkin.entries) for (dark in listOf(false, true)) {
            val palette = skin.palette(dark)
            val card = if (!dark && !skin.isCozy) Color.White else palette.card
            val offThumb = palette.textSecondary.controlOn(palette.surfaceVariant)
            assertTrue(contrast(offThumb, palette.surfaceVariant) >= 3.0)
            assertTrue(contrast(offThumb, card) >= 3.0)
            assertTrue(contrast(palette.textSecondary.readableOn(palette.background), palette.background) >= 4.5)
            for (saved in listOf(Color.White, Color.Black, TickBlue, Color(0xFFD5DBDB), Color(0xFF28C76F))) {
                for (surface in listOf(card, palette.background)) {
                    val fill = (skin.accent(dark) ?: saved).controlOn(surface)
                    val check = skin.onAccent(dark).controlOn(fill)
                    assertTrue("$skin $dark border", contrast(fill, surface) >= 3.0)
                    assertTrue("$skin $dark check", contrast(check, fill) >= 3.0)
                }
            }
        }
    }

    @Test fun plannerLabelsAndActionsStayReadableWithCustomColors() {
        val swatches = listOf(Color.White, Color.Black, Color.Yellow, TickBlue, PriorityMedium,
            PriorityHigh, Color(0xFF35B36A), Color(0xFF5C6BC0), Color(0xFFFFC4D6))
        for (skin in StyleSkin.entries) for (dark in listOf(false, true)) {
            val p = skin.palette(dark)
            for (surface in listOf(p.background, p.card, p.surface, p.surfaceVariant)) {
                assertTrue("secondary $skin $dark", contrast(p.plannerSecondary, surface) >= 4.5)
                assertTrue("overdue $skin $dark", contrast(p.plannerError, surface) >= 4.5)
            }
            assertTrue(contrast(p.saturdayInk, p.background) >= 4.5)
            assertTrue(contrast(p.sundayInk, p.background) >= 4.5)
            for (swatch in swatches + listOfNotNull(skin.accent(dark), p.focusAccent)) {
                val label = p.labelFill(swatch)
                assertEquals(1f, label.alpha, 0f)
                assertTrue(contrast(swatch.readableOn(label), label) >= 4.5)
                assertTrue(contrast(swatch.readableOn(p.card, 3f), p.card) >= 3.0)
                val button = swatch.readableOn(p.background, 3f)
                assertTrue(contrast(button, p.background) >= 3.0)
                assertTrue(contrast(skin.onAccent(dark).readableOn(button, 3f), button) >= 3.0)
                assertTrue(contrast(skin.onAccent(dark).readableOn(button), button) >= 4.5)
            }
        }
    }

    @Test fun skinHeadersAndCalendarPreviewsStayReadable() {
        for (skin in StyleSkin.entries) for (dark in listOf(false, true)) {
            val p = skin.palette(dark)
            val card = if (!skin.isCozy && !dark) Color.White else p.card
            val page = if (!skin.isCozy && !dark) Color(0xFFF3F4F6) else p.background
            val header = if (skin.isCozy) p.surfaceVariant else p.background
            assertTrue("$skin day number and calendar actions", contrast(p.textPrimary, header) >= 4.5)
            assertTrue(contrast(p.textSecondary.readableOn(page), page) >= 4.5)
            skin.accent(dark)?.let { accent ->
                for (surface in listOf(p.background, p.surface, p.surfaceVariant)) {
                    assertTrue("$skin header", contrast(p.textPrimary, surface) >= 4.5)
                    assertTrue("$skin action", contrast(accent, surface) >= 4.5)
                    assertTrue("$skin secondary", contrast(p.textSecondary, surface) >= 4.5)
                }
            }
            for (accent in listOfNotNull(skin.accent(dark), Color.White, Color.Black, Color(0xFFD5DBDB), TickBlue)) {
                val selected = accent.copy(alpha = .08f).compositeOver(card)
                assertTrue(contrast(accent.readableOn(selected), selected) >= 4.5)
                assertTrue(contrast(accent.controlOn(selected), selected) >= 3.0)
                assertTrue(contrast(p.textSecondary.readableOn(selected), selected) >= 4.5)
            }
        }
    }

    @Test fun calendarLabelsKeepContrastInEveryStyle() {
        for (skin in StyleSkin.entries) for (dark in listOf(false, true)) {
            val palette = skin.palette(dark)
            for (style in CalendarChipStyle.entries) for (done in listOf(false, true)) {
                for (base in listOfNotNull(skin.accent(dark), Color.White, Color.Black, Color.Yellow,
                    Color(0xFFD5DBDB), TickBlue, PriorityHigh, Color(0xFF26A69A))) {
                    val chip = calendarChipColors(base, done, false, style, palette, skin.isCozy)
                    assertTrue("$skin $dark $style $done $base",
                        contrast(chip.content, chip.background.compositeOver(palette.background)) >= 4.5)
                    if (style == CalendarChipStyle.OUTLINED) {
                        assertTrue("$skin $dark stripe", contrast(requireNotNull(chip.bar), chip.background) >= 3.0)
                    }
                }
            }
        }
    }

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
                val badgeAccent = p.focusAccent ?: accent
                val selectedDate = selectedDateBadgeTint(badgeAccent).compositeOver(p.background)
                assertTrue(contrast(p.textPrimary, selectedDate) >= 4.5)
                assertTrue(contrast(badgeAccent, selectedDate) >= 3.0)
                assertTrue(contrast(accent.copy(alpha = .78f).compositeOver(p.background), p.background) >= 3.0)
                val tab = p.tabFill(accent)
                assertTrue(contrast(p.focusAccent ?: accent, tab) >= 4.5)
            }
            assertNotEquals(skin.palette(false), skin.palette(true))
        }
    }

    @Test fun cozyMaterialSurfacesAndControlsStayReadableAcrossTheApp() {
        for (skin in StyleSkin.entries.filter { it.isCozy }) for (dark in listOf(false, true)) {
            val p = skin.palette(dark)
            val accent = requireNotNull(skin.accent(dark))
            val colors = daydriftColorScheme(p, accent, skin.onAccent(dark), cozy = true)
            assertEquals(p.background, colors.surfaceContainerLowest)
            assertEquals(p.surface, colors.surfaceContainerLow)
            assertEquals(p.card, colors.surfaceContainer)
            assertEquals(p.card, colors.surfaceContainerHigh)
            assertEquals(p.surfaceVariant, colors.surfaceContainerHighest)
            assertEquals(Color.Transparent, colors.surfaceTint)
            for (surface in listOf(p.background, p.surface, p.card, p.surfaceVariant)) {
                assertTrue("$skin $dark secondary text", contrast(p.textSecondary, surface) >= 4.5)
                assertTrue("$skin $dark error text", contrast(colors.error, surface) >= 4.5)
            }
            for ((ink, fill) in listOf(
                colors.onPrimaryContainer to colors.primaryContainer,
                colors.onSecondaryContainer to colors.secondaryContainer,
                colors.onErrorContainer to colors.errorContainer,
                colors.onError to colors.error,
                colors.inverseOnSurface to colors.inverseSurface,
            )) {
                assertEquals(1f, fill.alpha, 0f)
                assertTrue("$skin $dark $ink on $fill", contrast(ink, fill) >= 4.5)
            }
            assertTrue("$skin $dark selected outline", contrast(accent, colors.primaryContainer) >= 3.0)
        }
    }

    @Test fun mutedSurfacesKeepCalendarLabelsReadable() {
        val samples = listOf(Color(0xFFF2994A), Color(0xFF5C6BC0), Color(0xFF8A94A6),
            Color(0xFF26A69A), Color(0xFFB997EB), Color.White, Color.Black)
        for (skin in StyleSkin.entries.filter { it.isCozy }) {
            for (dark in listOf(false, true)) {
                val p = skin.palette(dark)
                assertTrue(spread(p.background) < .10f)
                assertTrue(spread(p.card) < .12f)
                assertTrue(p.card.luminance() > p.background.luminance())
                for (kind in SELECTABLE_LEAVE_TYPES) {
                    val ink = calendarLeaveInk(kind, dark, cozy = true)
                    val selected = selectedDateBadgeTint(ink).compositeOver(p.background)
                    assertTrue("$skin $dark $kind", contrast(ink, selected) >= 4.5)
                }
                for (base in samples + requireNotNull(skin.accent(dark))) {
                    for (completed in listOf(false, true)) {
                        val chip = skinFilledChip(base, completed, p)
                        if (dark) assertTrue(chip.background.luminance() < .15f)
                        assertTrue("$skin $dark $base $completed", contrast(chip.content, chip.background) >= 4.5)
                    }
                }
            }
        }
    }

    @Test fun focusedTasksKeepTheirCategoryHueAndReserveGoldForTheDate() {
        val gold = Color(0xFFFFD464)
        for (skin in StyleSkin.entries) for (dark in listOf(false, true)) {
            val p = skin.palette(dark)
            val base = skin.accent(dark) ?: TickBlue
            val normal = skinFilledChip(base, false, p)
            val focused = skinFilledChip(base, false, p, focused = true)
            assertNotEquals(gold, base)
            assertNotEquals(gold, normal.background)
            assertNotEquals(gold, focused.background)
            assertEquals(skinFilledChip(base, true, p), skinFilledChip(base, true, p, focused = true))
            if (skin == StyleSkin.LAVENDER && dark) {
                assertEquals(gold, p.focusAccent)
                assertNotEquals(normal.background, focused.background)
                assertTrue(focused.background.blue > focused.background.red)
                for (hue in listOf(base, Color(0xFF84B799), Color(0xFFE66C6C), Color.Black, Color.White)) {
                    val chip = skinFilledChip(hue, false, p, focused = true)
                    assertNotEquals(gold, chip.background)
                    assertTrue(contrast(chip.content, chip.background) >= 4.5)
                    assertTrue(contrast(requireNotNull(chip.bar), chip.background) >= 3.0)
                }
            } else assertEquals(normal, focused)
        }
    }

    @Test fun darkCalendarKeepsActiveColoursDistinctFromFadedTasks() {
        for (skin in StyleSkin.entries.filter { it.isCozy }) {
            val p = skin.palette(true)
            val annual = Color(0xFF35B36A)
            val sick = Color(0xFFE5483F)
            val activeAnnual = skinFilledChip(annual, false, p).background
            val activeSick = skinFilledChip(sick, false, p).background
            val completedSick = skinFilledChip(sick, true, p).background
            assertTrue(activeAnnual.green > activeAnnual.red)
            assertTrue(activeSick.red > activeSick.green)
            assertTrue(spread(activeSick) > spread(completedSick))
            assertTrue(spread(activeSick) < spread(sick) * .55f)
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

    @Test fun reminderWidgetMutedDateAndTodayAccentsStayReadable() {
        for (skin in StyleSkin.entries) for (dark in listOf(false, true)) {
            for (theme in listOf("app", "black", "gray", "white")) {
                for (swatch in listOf(TickBlue, Color.White, Color(0xFF191A1D))) {
                    val palette = WidgetPalette.resolve(theme, skin, dark, swatch)
                    assertTrue(contrast(palette.calendarSelectionInk, palette.calendarSelection) >= 4.5)
                    assertTrue(contrast(palette.calendarTodayInk, palette.background) >= 4.5)
                    assertEquals(1f, palette.calendarSelection.alpha, .001f)
                    assertTrue(contrast(palette.dateFill, palette.background) >= 3.0)
                    assertTrue(contrast(palette.dateInk, palette.dateFill) >= 4.5)
                    for (tint in listOf(Color.White, Color.Black, TickBlue, palette.complete, palette.accent)) {
                        val chip = palette.chipFill(tint)
                        assertEquals(1f, chip.alpha, .001f)
                        assertTrue(contrast(tint.readableOn(chip, 4.6f), chip) >= 4.5)
                    }
                }
            }
        }
    }

    @Test fun peachSeparatesWarmSurfacesAndBrighterActions() {
        for (dark in listOf(false, true)) {
            val skin = StyleSkin.PEACH
            val p = skin.palette(dark)
            val accent = requireNotNull(skin.accent(dark))
            for (surface in listOf(p.background, p.surface, p.card, p.surfaceVariant)) {
                assertTrue(spread(accent) > spread(surface))
                assertTrue(contrast(p.textPrimary, surface) >= 4.5)
            }
            assertTrue(spread(p.surfaceVariant) > spread(p.card))
            assertTrue(spread(p.surfaceVariant) > spread(p.background))
            assertTrue("Peach header separates from canvas", contrast(p.surfaceVariant, p.background) >= if (dark) 1.65 else 1.20)
            assertTrue("Peach card separates from canvas", contrast(p.card, p.background) >= if (dark) 1.26 else 1.08)
            assertTrue("Peach accent ink", contrast(accent.readableOn(p.surfaceVariant), p.surfaceVariant) >= 4.5)
            assertTrue(contrast(p.textSecondary, p.surfaceVariant) >= 4.5)
            assertTrue(contrast(accent, skin.onAccent(dark)) >= 4.5)
            val selected = p.labelFill(accent)
            assertTrue(contrast(accent.readableOn(selected), selected) >= 4.5)
        }
    }

    private fun spread(c: Color) = maxOf(c.red, c.green, c.blue) - minOf(c.red, c.green, c.blue)

    private fun contrast(a: Color, b: Color): Double {
        val high = maxOf(a.luminance(), b.luminance()).toDouble()
        val low = minOf(a.luminance(), b.luminance()).toDouble()
        return (high + 0.05) / (low + 0.05)
    }
}
