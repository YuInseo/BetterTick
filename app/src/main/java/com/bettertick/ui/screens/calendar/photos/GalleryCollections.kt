package com.bettertick.ui.screens.calendar.photos

import java.time.YearMonth

internal data class GalleryCollection(val key: String, val title: String, val photos: List<CalendarPhoto>)

internal fun galleryCollections(
    photos: List<CalendarPhoto>, groups: Map<String, PhotoGroup>
): List<GalleryCollection> {
    val byParent = photos.groupBy { it.parentId }
    val named = groups.values.sortedWith(compareByDescending<PhotoGroup> { it.date }.thenBy { it.id })
        .mapNotNull { group ->
            val images = byParent[group.id].orEmpty().filter(group::contains)
            if (images.isEmpty()) null else GalleryCollection("group-${group.id}", group.details.name, images)
        }
    val monthly = photos.groupBy { YearMonth.from(it.date) }.map { (month, images) ->
        GalleryCollection("month-$month", "${month.year}년 ${month.monthValue}월", images)
    }
    return named + monthly
}

private val galleryWords = Regex("\\s+")

/** Search saved text only; no photo inspection or requests. Keep the original viewer order. */
internal fun matchingGalleryPhotos(
    photos: List<CalendarPhoto>, groups: Map<String, PhotoGroup>, query: String
): List<CalendarPhoto> {
    val words = query.trim().split(galleryWords).filter(String::isNotBlank)
    if (words.isEmpty()) return photos
    return photos.filter { photo ->
        val d = photo.date
        val group = photo.parentId?.let(groups::get)?.takeIf { it.contains(photo) }?.details
        val corpus = listOf(
            photo.caption, d.toString(), "${d.year}년 ${d.monthValue}월 ${d.dayOfMonth}일",
            "${d.year}.${d.monthValue}.${d.dayOfMonth}", group?.name.orEmpty(), group?.description.orEmpty()
        ).joinToString(" ")
        words.all { corpus.contains(it, ignoreCase = true) }
    }
}
