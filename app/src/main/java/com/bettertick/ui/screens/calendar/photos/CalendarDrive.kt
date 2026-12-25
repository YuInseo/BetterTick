package com.bettertick.ui.screens.calendar.photos

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.TimeUnit

internal const val PHOTO_SCOPE = "https://www.googleapis.com/auth/drive.file"
private const val FOLDER = "application/vnd.google-apps.folder"
private val idPattern = Regex("[A-Za-z0-9_-]{1,256}")
private val jsonType = "application/json; charset=utf-8".toMediaType()

internal data class CalendarPhoto(val id: String, val date: LocalDate, val version: String) {
    init { require(idPattern.matches(id)) }
    val url get() = "https://www.googleapis.com/drive/v3/files/$id?alt=media"
}

internal class DriveError(val status: Int) : IOException("Drive HTTP $status")

/** Only files created by this client, owned by this Drive, in this Daydrift account's album.
 * The date lives on each file, so two devices never overwrite a shared index. */
internal class CalendarDrive(
    private val album: String,
    private val token: String,
    private val client: OkHttpClient = http
) {
    init { require(idPattern.matches(album)) }
    private var folderId: String? = null

    companion object {
        private const val API = "https://www.googleapis.com/drive/v3"
        private val http = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS).readTimeout(40, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS).callTimeout(90, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false).build()
    }

    private fun execute(request: Request.Builder): JsonObject {
        val call = request.header("Authorization", "Bearer $token").build()
        return client.newCall(call).execute().use { response ->
            if (!response.isSuccessful) throw DriveError(response.code)
            JsonParser.parseString(requireNotNull(response.body).string()).asJsonObject
        }
    }

    fun email(): String = execute(Request.Builder().url("$API/about?fields=user(emailAddress)"))
        .getAsJsonObject("user").get("emailAddress").asString.also { require(it.isNotBlank()) }

    fun list(): List<CalendarPhoto> {
        val photos = mutableListOf<CalendarPhoto>()
        var folder: String? = null
        var page: String? = null
        do {
            val url = "$API/files".toHttpUrl().newBuilder()
                .addQueryParameter("q", "trashed = false and 'me' in owners and " +
                    "appProperties has { key='daydriftAlbum' and value='$album' }")
                .addQueryParameter("spaces", "drive")
                .addQueryParameter("pageSize", "1000")
                .addQueryParameter("orderBy", "createdTime desc")
                .addQueryParameter("fields", "nextPageToken,files(id,mimeType,appProperties,version,shared)")
                .apply { page?.let { addQueryParameter("pageToken", it) } }.build()
            val result = execute(Request.Builder().url(url))
            for (entry in result.getAsJsonArray("files")) {
                val file = entry.asJsonObject
                val id = file["id"]?.asString ?: continue
                if (!idPattern.matches(id)) continue
                val props = file.getAsJsonObject("appProperties") ?: continue
                if (props["daydriftAlbum"]?.asString != album) continue
                when (file["mimeType"]?.asString) {
                    FOLDER -> if (folder == null && file["shared"]?.asBoolean == false) folder = id
                    "image/jpeg" -> {
                        val day = props["date"]?.asString ?: continue
                        val date = runCatching { LocalDate.parse(day) }.getOrNull() ?: continue
                        photos += CalendarPhoto(id, date, file["version"]?.asString.orEmpty())
                    }
                }
            }
            page = result["nextPageToken"]?.asString
        } while (!page.isNullOrBlank())
        folderId = folder
        return photos.distinctBy { it.id }
    }

    private fun metadata(name: String, mime: String, date: LocalDate? = null) = JsonObject().apply {
        addProperty("name", name)
        addProperty("mimeType", mime)
        add("appProperties", JsonObject().apply {
            addProperty("daydriftAlbum", album)
            if (date != null) addProperty("date", date.toString())
        })
    }

    private fun folder(): String {
        // A user can share the folder in Drive while the calendar stays open.
        // Recheck before putting any new image in an existing folder.
        folderId?.let { id ->
            val state = execute(Request.Builder().url("$API/files/$id?fields=shared,trashed,ownedByMe"))
            if (state["shared"]?.asBoolean == false && state["trashed"]?.asBoolean == false &&
                state["ownedByMe"]?.asBoolean == true) return id
            folderId = null
        }
        val body = metadata("Daydrift", FOLDER).toString().toRequestBody(jsonType)
        val id = execute(Request.Builder().url("$API/files?fields=id").post(body))["id"].asString
        require(idPattern.matches(id))
        folderId = id
        return id
    }

    fun upload(date: LocalDate, jpeg: ByteArray): CalendarPhoto {
        val mime = "image/jpeg"
        val name = "Daydrift-$date-${java.util.UUID.randomUUID().toString().take(8)}.jpg"
        val info = metadata(name, mime, date).apply {
            add("parents", com.google.gson.JsonArray().apply { add(folder()) })
        }
        val body = MultipartBody.Builder().setType("multipart/related".toMediaType())
            .addPart(info.toString().toRequestBody(jsonType))
            .addPart(jpeg.toRequestBody(mime.toMediaType())).build()
        val file = execute(Request.Builder()
            .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,version")
            .post(body))
        return CalendarPhoto(file["id"].asString, date, file["version"]?.asString.orEmpty())
    }

    fun trash(photo: CalendarPhoto) {
        val result = execute(Request.Builder().url("$API/files/${photo.id}?fields=trashed")
            .patch("""{"trashed":true}""".toRequestBody(jsonType)))
        check(result["trashed"]?.asBoolean == true)
    }
}
