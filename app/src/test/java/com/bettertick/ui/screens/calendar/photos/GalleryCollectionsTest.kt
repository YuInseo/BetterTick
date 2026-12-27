package com.bettertick.ui.screens.calendar.photos

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class GalleryCollectionsTest {
    private val day = LocalDate.of(2026, 12, 27)
    private val group = PhotoGroup("group1", day, "1", GroupDetails("겨울 산책", "눈 오는 날", "walk"))
    private val newest = CalendarPhoto("new", day, "1", "Snow", group.id)
    private val earlier = CalendarPhoto("old", day.minusDays(1), "1", "첫눈", group.id)
    private val otherMonth = CalendarPhoto("prev", day.minusMonths(1), "1", "장보기")
    private val photos = listOf(newest, earlier, otherMonth)
    private val groups = mapOf(group.id to group)

    @Test fun groupRequiresTheSameDateAndMonthlyAlbumsKeepInputOrder() {
        val groupsAndMonths = galleryCollections(photos, groups)
        assertEquals(listOf("겨울 산책", "2026년 12월", "2026년 11월"), groupsAndMonths.map { it.title })
        assertEquals(listOf(listOf(newest), listOf(newest, earlier), listOf(otherMonth)), groupsAndMonths.map { it.photos })
    }

    @Test fun searchMatchesSavedCaptionDateAndGroupOnlyWithinTheSuppliedPhotos() {
        assertEquals(listOf(newest), matchingGalleryPhotos(photos, groups, "snow 겨울"))
        assertEquals(listOf(newest, earlier), matchingGalleryPhotos(photos, groups, "12월"))
        assertEquals(listOf(earlier), matchingGalleryPhotos(photos, groups, "2026-12-26"))
        assertEquals(emptyList<CalendarPhoto>(), matchingGalleryPhotos(listOf(earlier), groups, "산책"))
        assertEquals(photos, matchingGalleryPhotos(photos, groups, " "))
    }
}
