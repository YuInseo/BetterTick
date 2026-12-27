package com.bettertick.ui.screens.calendar.photos

import kotlinx.coroutines.runBlocking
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

    private fun directory(kind: String, parent: String) = """
        {"id":"$kind","name":"${if (kind == "day") day.toString() else "사진들"}","parents":["$parent"],
         "mimeType":"application/vnd.google-apps.folder","ownedByMe":true,"shared":false,"trashed":false,
         "appProperties":{"daydriftAlbum":"album_A","date":"$day","directory":"$kind"}}
    """.trimIndent()
    private val dayDir = directory("day", "folder")
    private val photosDir = directory("photos", "day")

    @Test fun existingPhotoMetadataIsReadInTheListAndNeverWrittenWithTheCaption() {
        val detailed = photo.dropLast(1) + ""","description":"꽃",
            "imageMediaMetadata":{"time":"2032:02:29 14:30:55","location":{"latitude":37.5665,"longitude":126.978}}}"""
        val invalid = photo.replace("photo1", "bad").dropLast(1) +
            ""","imageMediaMetadata":{"time":[],"location":{"latitude":{},"longitude":null}}}"""
        var calls = 0
        val api = drive { request ->
            when (++calls) {
                1 -> {
                    assertEquals("GET", request.method)
                    assertTrue("imageMediaMetadata(time,location(latitude,longitude))" in
                        request.url.queryParameter("fields").orEmpty())
                    200 to """{"files":[$folder,$detailed,$invalid]}"""
                }
                2 -> 200 to owned
                3 -> {
                    assertEquals("PATCH", request.method)
                    assertEquals("""{"description":"꽃길"}""", Buffer().apply { request.body!!.writeTo(this) }.readUtf8())
                    200 to """{"id":"photo1","version":"8"}"""
                }
                else -> error("Unexpected request")
            }
        }
        val photos = api.list()
        assertEquals(2, photos.size)
        assertNull(photos.single { it.id == "bad" }.capture)
        val picked = photos.single { it.id == "photo1" }
        assertEquals(day, picked.date)
        assertEquals("꽃", picked.caption)
        assertEquals("서울 부근 · 2032. 2. 29. 오후 2:30", picked.capture?.label)
        assertEquals(picked.copy(version = "8", caption = "꽃길"), api.updatePhoto(picked, "꽃길", null, false))
        assertEquals(3, calls)
    }

    @Test fun quotaDistinguishesDriveFromTotalUsageAndHandlesMissingLimits() {
        val api = drive { request ->
            assertEquals("GET", request.method)
            assertEquals("/drive/v3/about", request.url.encodedPath)
            assertTrue("usageInDrive" in request.url.queryParameter("fields").orEmpty())
            200 to """{"storageQuota":{"usage":"8589934592","limit":"17179869184","usageInDrive":"3221225472"}}"""
        }
        assertEquals(DriveStorage(8589934592L, 17179869184L, 3221225472L), api.storage())
        assertEquals(.5f, api.storage().fraction)
        assertNull(drive { 200 to """{"storageQuota":{"usage":"45"}}""" }.storage().fraction)
        assertNull(DriveStorage(5, 0, 2).fraction)
        assertEquals(1f, DriveStorage(17, 15, 5).fraction)
    }

    @Test fun usageReadsOnlyOwnedAlbumMetadataAndCountsEachPhotoOnce() = runBlocking {
        var requests = 0
        val api = drive { request ->
            assertEquals("GET", request.method)
            assertEquals("/drive/v3/files", request.url.encodedPath)
            assertEquals("drive", request.url.queryParameter("spaces"))
            val q = request.url.queryParameter("q").orEmpty()
            assertTrue("'me' in owners" in q && "key='daydriftAlbum' and value='album_A'" in q)
            assertTrue("mimeType = 'image/jpeg'" in q)
            assertFalse("trashed = false" in q)
            assertEquals("nextPageToken,incompleteSearch,files(id,trashed,quotaBytesUsed)", request.url.queryParameter("fields"))
            when (requests++) {
                0 -> {
                    assertNull(request.url.queryParameter("pageToken"))
                    200 to """{"files":[{"id":"active","quotaBytesUsed":"4294967296","trashed":false}],"nextPageToken":"a+b"}"""
                }
                1 -> {
                    assertEquals("a+b", request.url.queryParameter("pageToken"))
                    200 to """{"files":[],"nextPageToken":"last"}"""
                }
                else -> {
                    assertEquals("last", request.url.queryParameter("pageToken"))
                    200 to """{"files":[{"id":"active","quotaBytesUsed":"4294967296","trashed":false},
                        {"id":"grouped","quotaBytesUsed":"4096","trashed":false},
                        {"id":"trash","quotaBytesUsed":"2048","trashed":true}]}"""
                }
            }
        }
        assertEquals(DaydriftUsage(4294973440L, 2, 2048L), api.daydriftUsage())
        assertEquals(3, requests)
    }

    @Test fun emptyAlbumAndPartialResultsAreDistinguished() = runBlocking {
        assertEquals(DaydriftUsage(0, 0, 0), drive { 200 to """{"files":[]}""" }.daydriftUsage())
        for (response in listOf(
            503 to "{}",
            200 to """{"files":[],"incompleteSearch":true}""",
            200 to """{"files":[],"nextPageToken":"again"}""",
            200 to """{"files":[{"id":"missing","trashed":false}]}""",
            200 to """{"files":[{"id":"invalid","trashed":true,"quotaBytesUsed":"-1"}]}"""
        )) {
            var calls = 0
            val api = drive {
                when (++calls) {
                    1 -> 200 to """{"files":[{"id":"a","quotaBytesUsed":"24","trashed":false}],"nextPageToken":"again"}"""
                    2 -> response
                    else -> throw AssertionError("Repeated page token")
                }
            }
            val failure = try { api.daydriftUsage(); null } catch (e: Exception) { e }
            assertNotNull("Must not report a partial album", failure)
            assertEquals(2, calls)
        }
    }

    @Test fun uploadAndOpenOnSecondDeviceUseCalendarDayAndPrivateFolder() {
        var writes = 0
        val first = drive { request ->
            val body = Buffer().apply { request.body?.writeTo(this) }.readUtf8()
            if (request.url.encodedPath == "/drive/v3/files/folder") {
                assertEquals("GET", request.method)
                return@drive 200 to """{"shared":false,"trashed":false,"ownedByMe":true}"""
            }
            if (request.url.encodedPath.endsWith("/day")) return@drive 200 to dayDir
            if (request.url.encodedPath.endsWith("/photos")) return@drive 200 to photosDir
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
                2 -> {
                    assertTrue(""""name":"2026-12-25"""" in body && """"parents":["folder"]""" in body)
                    200 to dayDir
                }
                3 -> {
                    assertTrue("사진들" in body && """"parents":["day"]""" in body)
                    200 to photosDir
                }
                else -> {
                    assertEquals("/upload/drive/v3/files", request.url.encodedPath)
                    assertEquals("multipart", request.url.queryParameter("uploadType"))
                    assertTrue(request.body!!.contentType().toString().startsWith("multipart/related"))
                    assertTrue(""""date":"2026-12-25"""" in body && """"parents":["photos"]""" in body)
                    assertTrue("sample pixels" in body && "album_A" in body)
                    200 to """{"id":"photo${writes - 4}","version":"7"}"""
                }
            }
        }
        assertTrue(first.list().isEmpty())
        val uploaded = List(2) { first.upload(day, "sample pixels".toByteArray()) }
        assertEquals(6, writes)
        val newPhoto = photo.replace("folder", "photos")
        val second = drive { request ->
            assertEquals("GET", request.method)
            assertTrue(request.url.queryParameter("q")!!.contains("album_A"))
            if (request.url.queryParameter("pageToken") == null)
                200 to """{"nextPageToken":"p+2","files":[$folder,$dayDir,$photosDir,$newPhoto]}"""
            else {
                assertEquals("p+2", request.url.queryParameter("pageToken"))
                200 to """{"files":[${newPhoto.replace("photo1", "photo2")}]}"""
            }
        }
        assertEquals(uploaded, second.list())
        assertTrue(second.groups.isEmpty())
        assertEquals(item, drive { 200 to """{"files":[$folder,$photo]}""" }.list().single())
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
                    else {
                        val body = Buffer().apply { request.body!!.writeTo(this) }.readUtf8()
                        when {
                            "사진들" in body -> 200 to """{"id":"privatePhotos"}"""
                            "2026-12-25" in body -> 200 to """{"id":"privateDay"}"""
                            else -> 200 to """{"id":"privateFolder"}"""
                        }
                    }
                else -> {
                    val body = Buffer().apply { request.body!!.writeTo(this) }.readUtf8()
                    assertTrue(""""parents":["privatePhotos"]""" in body)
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
                path.endsWith("/day") -> 200 to dayDir
                path.endsWith("/photos") -> 200 to photosDir
                path.endsWith("/folder") -> 200 to """{"ownedByMe":true,"shared":false,"trashed":false}"""
                request.method == "GET" && path.endsWith("/photo1") -> 200 to owned.replace("folder", "buns")
                request.method == "GET" -> 200 to """{"files":[$folder,$groupFile,$dayDir,$photosDir]}"""
                request.method == "POST" -> {
                    val body = Buffer().apply { request.body!!.writeTo(this) }.readUtf8()
                    assertTrue(""""parents":["buns"]""" in body)
                    200 to """{"id":"photo1","version":"7"}"""
                }
                else -> {
                    assertEquals("PATCH", request.method)
                    assertEquals("photos", request.url.queryParameter("addParents"))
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
        assertEquals(item.copy(version = "8", parentId = "photos"), moved)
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

    @Test fun staleGroupEditAndRemovalReloadOnceWithoutRetryingTheWrite() = runBlocking {
        val newer = groupFile.replace("\"3\"", "\"4\"")
        for (gone in listOf(false, true)) {
            val requests = mutableListOf<String>()
            val client = drive { request ->
                assertEquals("GET", request.method)
                val path = request.url.encodedPath
                requests.add(path)
                if (path.endsWith("/buns")) {
                    if (gone) 404 to "{}" else 200 to newer
                } else if (gone) 200 to """{"files":[$photo]}"""
                else 200 to """{"files":[$photo,$newer]}"""
            }
            var refreshed = false
            val result = client.editGroupOrRefresh(group, { photos, groups ->
                assertEquals(listOf(item), photos)
                assertEquals(if (gone) emptyList() else listOf(group.copy(version = "4")), groups)
                refreshed = true
            }) {
                if (gone) dissolve(group) else saveGroup(day, group, groupDetails.copy(name = "새 이름"))
            }
            assertNull(result)
            assertTrue(refreshed)
            assertEquals(listOf("/drive/v3/files/buns", "/drive/v3/files"), requests)
        }
    }

    @Test fun groupRecoveryDoesNotMaskPermissionErrorsOrUnconfirmedConflicts() = runBlocking {
        for (status in listOf(403, 409, 503)) {
            var reads = 0
            val client = drive {
                assertEquals("GET", it.method)
                if (it.url.encodedPath.endsWith("/buns")) status to "{}"
                else {
                    reads++
                    200 to """{"files":[$groupFile]}"""
                }
            }
            val error = runCatching {
                client.editGroupOrRefresh(group, { _, _ -> fail("no confirmed change") }) { dissolve(group) }
            }.exceptionOrNull()
            assertEquals(status, (error as DriveError).status)
            assertEquals(if (status == 409) 1 else 0, reads)
        }
    }

    @Test fun folderEditsAndDissolveNeverTrashTheFolderOrItsImages() {
        val verbs = mutableListOf<String>()
        val client = drive { request ->
            val path = request.url.encodedPath
            val body = Buffer().apply { request.body?.writeTo(this) }.readUtf8()
            if (request.method != "GET") verbs.add(request.method)
            when {
                path.endsWith("/day") -> 200 to dayDir
                path.endsWith("/photos") -> 200 to photosDir
                path.endsWith("/folder") -> 200 to """{"ownedByMe":true,"shared":false,"trashed":false}"""
                request.method == "GET" && path.endsWith("/buns") -> 200 to groupFile
                request.method == "GET" -> 200 to """{"files":[$folder,$dayDir,$photosDir]}"""
                request.method == "POST" -> {
                    assertTrue(""""parents":["photos"]""" in body && "빵집" in body && "cafe" in body)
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

    @Test fun trashRefusesChangesSinceThePhotoWasOpened() {
        for ((status, metadata) in listOf(
            403 to owned.replace("\"shared\":false", "\"shared\":true"),
            403 to owned.replace("\"ownedByMe\":true", "\"ownedByMe\":false"),
            409 to owned.replace("album_A", "album_B"),
            409 to owned.replace("\"7\"", "\"8\""),
            409 to owned.replace("2026-12-25", "2026-12-26"),
            409 to owned.replace("image/jpeg", "text/plain"),
            409 to owned.replace("\"trashed\":false", "\"trashed\":true")
        )) {
            val client = drive {
                assertEquals("GET", it.method)
                200 to metadata
            }
            assertEquals(status, assertThrows(DriveError::class.java) { client.trash(item) }.status)
        }
    }

    @Test fun deleteMovesOnlyChosenFileToTrashAndPropagatesErrors() {
        val methods = mutableListOf<String>()
        val client = drive {
            methods += it.method
            assertEquals("/drive/v3/files/photo1", it.url.encodedPath)
            if (it.method == "GET") return@drive 200 to owned
            assertEquals("PATCH", it.method)
            assertEquals("""{"trashed":true}""", Buffer().apply { it.body!!.writeTo(this) }.readUtf8())
            200 to """{"trashed":true}"""
        }
        val item = CalendarPhoto("photo1", day, "7")
        client.trash(item)
        assertEquals(listOf("GET", "PATCH"), methods)
        assertEquals(401, assertThrows(DriveError::class.java) {
            drive { 401 to "{}" }.trash(item)
        }.status)
        assertThrows(IllegalArgumentException::class.java) { item.copy(id = "other?alias") }
    }
}
