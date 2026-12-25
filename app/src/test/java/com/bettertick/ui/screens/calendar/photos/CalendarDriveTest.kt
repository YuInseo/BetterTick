package com.bettertick.ui.screens.calendar.photos

import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

/** Exercise the actual HTTP serialization without a live Google account. */
class CalendarDriveTest {
    private val day = LocalDate.of(2026, 12, 25)
    private fun drive(handler: (Request) -> Pair<Int, String>) = CalendarDrive("album_A", "fixture",
        OkHttpClient.Builder().addInterceptor {
            val request = it.request()
            assertEquals("www.googleapis.com", request.url.host)
            assertTrue(request.url.isHttps)
            assertEquals("Bearer fixture", request.header("Authorization"))
            assertFalse(request.url.toString().contains("fixture"))
            val (status, json) = handler(request)
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(status).message("fixture").body(json.toResponseBody()).build()
        }.build()
    )

    private val folder = """{"id":"folder","mimeType":"application/vnd.google-apps.folder","shared":false,
        "appProperties":{"daydriftAlbum":"album_A"}}"""
    private val photo = """{"id":"photo1","mimeType":"image/jpeg","version":"7",
        "appProperties":{"daydriftAlbum":"album_A","date":"2026-12-25"}}"""

    @Test fun uploadAndOpenOnSecondDeviceUseCalendarDayAndPrivateFolder() {
        var writes = 0
        val first = drive { request ->
            val body = Buffer().apply { request.body?.writeTo(this) }.readUtf8()
            if (request.url.encodedPath == "/drive/v3/files/folder") {
                assertEquals("GET", request.method)
                return@drive 200 to """{"shared":false,"trashed":false,"ownedByMe":true}"""
            }
            when (writes++) {
                0 -> {
                    assertEquals("GET", request.method)
                    assertTrue(request.url.queryParameter("q")!!.contains("trashed = false"))
                    200 to """{"files":[]}"""
                }
                1 -> {
                    assertEquals("POST", request.method)
                    assertTrue("Daydrift" in body && "application/vnd.google-apps.folder" in body)
                    200 to """{"id":"folder"}"""
                }
                else -> {
                    assertEquals("/upload/drive/v3/files", request.url.encodedPath)
                    assertEquals("multipart", request.url.queryParameter("uploadType"))
                    assertTrue(request.body!!.contentType().toString().startsWith("multipart/related"))
                    assertTrue(""""date":"2026-12-25"""" in body && """"parents":["folder"]""" in body)
                    assertTrue("sample pixels" in body && "album_A" in body)
                    200 to """{"id":"photo${writes - 2}","version":"7"}"""
                }
            }
        }
        assertTrue(first.list().isEmpty())
        val uploaded = List(2) { first.upload(day, "sample pixels".toByteArray()) }
        assertEquals(4, writes)
        val second = drive { request ->
            assertEquals("GET", request.method)
            assertTrue(request.url.queryParameter("q")!!.contains("album_A"))
            if (request.url.queryParameter("pageToken") == null)
                200 to """{"nextPageToken":"p+2","files":[$folder,$photo]}"""
            else {
                assertEquals("p+2", request.url.queryParameter("pageToken"))
                200 to """{"files":[${photo.replace("photo1", "photo2")}]}"""
            }
        }
        assertEquals(uploaded, second.list())
        assertEquals("https://www.googleapis.com/drive/v3/files/photo1?alt=media", uploaded.first().url)
    }

    @Test fun ignoresOtherAlbumsMalformedDatesAndSharedFolder() {
        val unsafe = listOf(folder.replace("false", "true"), photo.replace("album_A", "album_B"),
            photo.replace("2026-12-25", "2026-02-30"), photo.replace("photo1", "../private"))
        val client = drive {
            when (it.method) {
                "GET" -> 200 to """{"files":[${unsafe.joinToString()}]}"""
                else -> {
                    assertEquals("/drive/v3/files", it.url.encodedPath)
                    403 to "{}"
                }
            }
        }
        assertTrue(client.list().isEmpty())
        assertEquals(403, assertThrows(DriveError::class.java) { client.upload(day, byteArrayOf()) }.status)
    }

    @Test fun rechecksPrivacyIfFolderWasSharedAfterSync() {
        var checked = false
        val client = drive { request ->
            when (request.url.encodedPath) {
                "/drive/v3/files/folder" -> {
                    checked = true
                    200 to """{"shared":true,"trashed":false,"ownedByMe":true}"""
                }
                "/drive/v3/files" -> if (request.method == "GET") 200 to """{"files":[$folder]}"""
                    else 200 to """{"id":"privateFolder"}"""
                else -> {
                    val body = Buffer().apply { request.body!!.writeTo(this) }.readUtf8()
                    assertTrue(""""parents":["privateFolder"]""" in body)
                    200 to photo
                }
            }
        }
        client.list()
        assertEquals("photo1", client.upload(day, byteArrayOf(1)).id)
        assertTrue(checked)
    }

    @Test fun deleteMovesOnlyChosenFileToTrashAndPropagatesErrors() {
        val client = drive {
            assertEquals("PATCH", it.method)
            assertEquals("/drive/v3/files/photo1", it.url.encodedPath)
            assertEquals("""{"trashed":true}""", Buffer().apply { it.body!!.writeTo(this) }.readUtf8())
            200 to """{"trashed":true}"""
        }
        val item = CalendarPhoto("photo1", day, "7")
        client.trash(item)
        assertEquals(401, assertThrows(DriveError::class.java) {
            drive { 401 to "{}" }.trash(item)
        }.status)
        assertThrows(IllegalArgumentException::class.java) { item.copy(id = "other?alias") }
    }
}
