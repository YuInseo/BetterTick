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
    private val photo = """{"id":"photo1","mimeType":"image/jpeg","version":"7","parents":["folder"],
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

    private val groupDetails = GroupDetails("빵집", "친구와 간 카페", "cafe")
    private val groupFile = """{"id":"buns","mimeType":"application/vnd.google-apps.folder","version":"3",
        "name":"빵집","description":"친구와 간 카페","shared":false,"ownedByMe":true,"trashed":false,
        "appProperties":{"daydriftAlbum":"album_A","daydriftGroup":"active","date":"2026-12-25","icon":"cafe"}}"""
    private val owned = photo.replace("{\"id\"", "{\"shared\":false,\"ownedByMe\":true,\"trashed\":false,\"id\"")
    private val group = PhotoGroup("buns", day, "3", groupDetails)
    private val item = CalendarPhoto("photo1", day, "7", parentId = "folder")

    @Test fun existingImageGetsCaptionAndGroupWithOneMetadataUpdateAndNoReupload() {
        val caption = "크리스마스 아침\n소금빵과 커피 ☕"
        var changes = 0
        val client = drive { request ->
            val path = request.url.encodedPath
            when {
                request.method == "GET" && path.endsWith("/photo1") -> 200 to owned
                request.method == "GET" && path.endsWith("/buns") -> 200 to groupFile
                else -> {
                    assertEquals("PATCH", request.method)
                    assertEquals("/drive/v3/files/photo1", path)
                    assertEquals("buns", request.url.queryParameter("addParents"))
                    assertEquals("folder", request.url.queryParameter("removeParents"))
                    val json = com.google.gson.JsonParser.parseString(Buffer().apply { request.body!!.writeTo(this) }.readUtf8()).asJsonObject
                    assertEquals(setOf("description"), json.keySet())
                    assertEquals(caption, json["description"].asString)
                    changes++
                    200 to """{"id":"photo1","version":"8"}"""
                }
            }
        }
        val changed = client.updatePhoto(item, caption, group, move = true)
        assertEquals(1, changes)
        val file = com.google.gson.JsonParser.parseString(owned.replace("folder", "buns")).asJsonObject
        file.addProperty("description", caption)
        file.addProperty("version", "8")
        val other = drive { 200 to """{"files":[$groupFile,$folder,$file]}""" }
        assertEquals(changed, other.list().single())
        assertEquals(group, other.groups.single())
        assertTrue(group.contains(changed))
        assertFalse(group.contains(changed.copy(date = day.plusDays(1))))
    }

    @Test fun uploadsIntoSelectedFolderAndClearsCaptionWhenMovingBackToTheDay() {
        val client = drive { request ->
            val path = request.url.encodedPath
            when {
                path.endsWith("/buns") -> 200 to groupFile
                path.endsWith("/folder") -> 200 to """{"ownedByMe":true,"shared":false,"trashed":false}"""
                request.method == "GET" && path.endsWith("/photo1") -> 200 to owned.replace("folder", "buns")
                request.method == "GET" -> 200 to """{"files":[$folder,$groupFile]}"""
                request.method == "POST" -> {
                    val body = Buffer().apply { request.body!!.writeTo(this) }.readUtf8()
                    assertTrue(""""parents":["buns"]""" in body)
                    200 to """{"id":"photo1","version":"7"}"""
                }
                else -> {
                    assertEquals("PATCH", request.method)
                    assertEquals("folder", request.url.queryParameter("addParents"))
                    assertEquals("buns", request.url.queryParameter("removeParents"))
                    assertEquals("""{"description":""}""", Buffer().apply { request.body!!.writeTo(this) }.readUtf8())
                    200 to """{"id":"photo1","version":"8"}"""
                }
            }
        }
        client.list()
        val added = client.upload(day, byteArrayOf(1), group)
        assertTrue(group.contains(added))
        val moved = client.updatePhoto(added.copy(caption = "아침"), "", null, true)
        assertEquals(item.copy(version = "8"), moved)
    }

    @Test fun editsDoNotOverwriteChangedOrSharedItemsOrMoveBetweenDates() {
        for ((status, response) in listOf(
            403 to owned.replace("\"shared\":false", "\"shared\":true"),
            409 to owned.replace("album_A", "album_B"),
            409 to owned.replace("\"7\"", "\"11\""),
            409 to owned.replace("\"trashed\":false", "\"trashed\":true")
        )) {
            val client = drive { assertEquals("GET", it.method); 200 to response }
            assertEquals(status, assertThrows(DriveError::class.java) {
                client.updatePhoto(item, "수정", null, false)
            }.status)
        }
        val client = drive { assertEquals("GET", it.method); 200 to owned }
        assertThrows(IllegalArgumentException::class.java) { client.upload(day.minusDays(1), byteArrayOf(1), group) }
        val shared = drive { assertEquals("GET", it.method); 200 to groupFile.replace("\"shared\":false", "\"shared\":true") }
        assertEquals(403, assertThrows(DriveError::class.java) { shared.upload(day, byteArrayOf(1), group) }.status)
    }

    @Test fun folderEditsAndDissolveNeverTrashTheFolderOrItsImages() {
        val verbs = mutableListOf<String>()
        val client = drive { request ->
            val path = request.url.encodedPath
            val body = Buffer().apply { request.body?.writeTo(this) }.readUtf8()
            if (request.method != "GET") verbs.add(request.method)
            when {
                path.endsWith("/folder") -> 200 to """{"ownedByMe":true,"shared":false,"trashed":false}"""
                request.method == "GET" && path.endsWith("/buns") -> 200 to groupFile
                request.method == "GET" -> 200 to """{"files":[$folder]}"""
                request.method == "POST" -> {
                    assertTrue(""""parents":["folder"]""" in body && "빵집" in body && "cafe" in body)
                    assertTrue("daydriftGroup" in body && "2026-12-25" in body && "album_A" in body)
                    200 to groupFile
                }
                else -> {
                    assertTrue(path.endsWith("/buns") && "trashed" !in body && "parents" !in body)
                    assertTrue("inactive" in body || ("여행" in body && "trip" in body))
                    200 to groupFile
                }
            }
        }
        client.list()
        assertEquals(group, client.saveGroup(day, null, groupDetails))
        val renamed = GroupDetails("여행", "함께한 날", "trip")
        assertEquals(renamed, client.saveGroup(day, group, renamed).details)
        client.dissolve(group)
        assertEquals(listOf("POST", "PATCH", "PATCH"), verbs)
        val archived = groupFile.replace("active", "inactive")
        val other = drive { 200 to """{"files":[$archived,${photo.replace("folder","buns")}]}""" }
        assertEquals("photo1", other.list().single().id)
        assertTrue(other.groups.isEmpty())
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
