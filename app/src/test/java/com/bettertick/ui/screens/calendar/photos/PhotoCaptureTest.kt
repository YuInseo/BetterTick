package com.bettertick.ui.screens.calendar.photos

import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class PhotoCaptureTest {
    private val minute = LocalDateTime.of(2032, 2, 29, 14, 30)
    private val date = "2032:02:29 14:30:55"
    private val first = CalendarPhoto("image1", LocalDate.of(2034, 3, 1), "1", "꽃", "album")
    private val second = first.copy(id = "image2")

    @Test fun originalWallTimeWinsAndSecondsAreDropped() {
        val expected = PhotoCapture(minute, "서울 부근")
        assertEquals(expected, photoCapture(date, 37.5665, 126.978, 1L))
        assertEquals(expected, photoCapture("2032-02-29T14:30:12.123+02:00", 37.5665, 126.978))
        assertEquals("서울 부근 · 2032. 2. 29. 오후 2:30", expected.label)
        assertEquals("2032. 2. 29. 오후 2:30", photoCapture(date, null, null)?.label)
        assertEquals("부산 부근", photoCapture(null, 35.18, 129.08)?.label)
    }

    @Test fun badDateFallsBackOnlyToCaptureMillisAndUnsupportedCoordinatesStayHidden() {
        val millis = Instant.parse("2032-01-01T21:34:44Z").toEpochMilli()
        val local = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDateTime().withSecond(0)
        assertEquals(PhotoCapture(local, null), photoCapture("bad", 0.0, 0.0, millis))
        for (invalid in listOf(null, "", "2031:02:29 14:30:55", "0000:00:00 00:00:00", "2032:06:25 25:00:00")) {
            assertNull(photoCapture(invalid, null, null, 0L))
        }
        assertNull(photoCapture(null, 37.56, null))
        assertNull(photoCapture(null, Double.NaN, 127.04))
        assertNull(photoCapture(null, 33.05, 129.5))
        assertNull(photoCapture(null, 48.86, 2.35, -1L))
        assertNull(photoCapture(null, null, null, Long.MAX_VALUE))
    }

    @Test fun refreshedCaptureDoesNotBlockAnEditOrBypassRealConflicts() {
        val refreshed = first.copy(capture = PhotoCapture(minute, null))
        val photos = listOf(second, refreshed)
        assertSame(refreshed, photos.currentForWrite(first))
        for (changed in listOf(first.copy(version = "2"), first.copy(caption = "new"),
            first.copy(parentId = null), first.copy(id = "gone"), first.copy(date = first.date.plusDays(1)))) {
            val failure = runCatching { photos.currentForWrite(changed) }.exceptionOrNull()
            assertEquals(409, (failure as? DriveError)?.status)
        }
    }

    @Test fun deviceDetailsSurviveRefreshAndStayIsolatedByAccountAndAlbum() {
        val root = Files.createTempDirectory("photo-details").toFile()
        try {
            val account = "a@example.invalid"
            val store = PhotoCaptureStore(root, "A", account)
            val details = requireNotNull(photoCapture(date, 37.5665, 126.978))
            assertTrue(store.update(first.id, details))
            assertTrue(store.update(second.id, PhotoCapture(null, "부산 부근")))
            val updated = first.copy(version = "2", caption = "새 설명", parentId = "other")
            val photos = listOf(updated, second)
            assertEquals(photos, PhotoCaptureStore(root, "B", account).restore(photos))
            assertEquals(photos, PhotoCaptureStore(root, "A", "b@example.invalid").restore(photos))
            val reopened = PhotoCaptureStore(root, "A", " A@example.invalid ")
            assertEquals(updated.copy(capture = details), reopened.restore(listOf(updated)).single())
            val file = root.walk().single { it.isFile }
            assertFalse(file.name.contains(account))
            val content = file.readText()
            for (privateValue in listOf(account, "37.5665", "126.978", "14:30:55")) {
                assertFalse(content.contains(privateValue))
            }
            assertTrue(store.update(first.id, null))
            assertEquals(photos.map { if (it == second) it.copy(capture = PhotoCapture(null, "부산 부근")) else it },
                reopened.restore(photos))
            val withTime = second.copy(capture = PhotoCapture(minute, null))
            assertEquals(PhotoCapture(minute, "부산 부근"), reopened.restore(listOf(withTime)).single().capture)
        } finally {
            root.deleteRecursively()
        }
    }
}
