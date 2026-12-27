package com.bettertick.ui.header

import com.bettertick.ui.header.HeaderTool.*
import com.bettertick.ui.screens.custom.CustomTab
import com.bettertick.ui.screens.custom.DashBlock
import com.bettertick.ui.screens.custom.DashBlockType
import org.junit.Assert.*
import org.junit.Test

class HeaderActionsTest {
    @Test fun orderedOverridesIgnoreRetiredAndUnrelatedToolsButEmptyIsIntentional() {
        val page = requireNotNull(headerPage("calendar"))
        assertEquals(listOf(TODAY, VIEWS), headerSelection(page, null))
        assertEquals(emptyList<HeaderTool>(), headerSelection(page, ""))
        assertEquals(listOf(DRAFTS, PHOTOS, VIEWS), headerSelection(page, "DRAFTS,PHOTOS,retired,VIEWS,PHOTOS,DELETE,CALENDAR"))
    }

    @Test fun nativeToolsNeverDisappearAndOptionalShortcutsHaveToBeChosen() {
        val page = requireNotNull(headerPage("calendar"))
        val layout = headerLayout(listOf(SEARCH, TODAY, DRAFTS), page.native, false)
        assertEquals(listOf(SEARCH, TODAY), layout.visible)
        assertEquals(DRAFTS, layout.overflow.first())
        assertEquals(listOf(DRAFTS) + (page.native - TODAY), layout.overflow)
        assertFalse(SETTINGS in layout.overflow)
        assertEquals(page.native, headerLayout(emptyList(), page.native, true).overflow)
    }

    @Test fun smallScreensReserveAnOverflowButton() {
        val pinned = listOf(STATS, OPTIONS, ADD)
        assertEquals(pinned, headerLayout(pinned, pinned, false).visible)
        assertEquals(HeaderLayout(pinned.take(2), listOf(ADD)), headerLayout(pinned, pinned, true))
    }

    @Test fun photoOptionsStayOneTapAwayOnSmallScreensUnlessTheUserMovesThem() {
        val photos = requireNotNull(headerPage("photos"))
        val compact = compactHeader(photos.key, 320)
        val defaults = headerLayout(photos.defaults, photos.native, compact)
        assertEquals(listOf(REFRESH, PHOTO_SEARCH, PHOTO_LAYOUT), defaults.visible)
        assertTrue(defaults.overflow.isEmpty())
        assertEquals(listOf(PHOTO_LAYOUT), headerLayout(photos.defaults - PHOTO_LAYOUT, photos.native, compact).overflow)
    }

    @Test fun customTabRenamesKeepButtonsButChangingBlocksHidesUnavailableOperations() {
        val tab = CustomTab("custom-1", "A", blocks = listOf(DashBlock(type = DashBlockType.WEEK_SHIFTS)))
        val roster = customHeaderPage(tab.copy(name = "B"))
        assertEquals(tab.id, roster.key)
        assertEquals(listOf(PERIOD, ROTATION, EDIT), roster.defaults)
        val saved = "ROTATION,SEARCH,PERIOD,EDIT"
        assertEquals(listOf(SEARCH, EDIT), headerSelection(customHeaderPage(tab.copy(blocks = emptyList())), saved))
        assertEquals(listOf(ROTATION, SEARCH, PERIOD, EDIT), headerSelection(roster, saved))
    }
}
