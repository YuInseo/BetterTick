package com.bettertick.ui.screens.calendar.photos

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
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

internal data class CalendarPhoto(
    val id: String, val date: LocalDate, val version: String,
    val caption: String = "", val parentId: String? = null,
    val capture: PhotoCapture? = null
) {
    init { require(idPattern.matches(id)) }
    val url get() = "https://www.googleapis.com/drive/v3/files/$id?alt=media"
}

internal data class GroupDetails(val name: String, val description: String, val icon: String)
internal data class PhotoGroup(val id: String, val date: LocalDate, val version: String, val details: GroupDetails) {
    init { require(idPattern.matches(id)) }
    fun contains(photo: CalendarPhoto) = photo.date == date && photo.parentId == id
}

internal data class DaydriftUsage(val bytes: Long, val activePhotos: Int, val trashBytes: Long)

internal data class DriveStorage(
    val used: Long, val limit: Long?, val driveUsed: Long?, val daydrift: DaydriftUsage? = null
) {
    val fraction: Float? get() = limit?.takeIf { it > 0 }?.let {
        (used.toDouble() / it).coerceIn(0.0, 1.0).toFloat()
    }
}

internal class DriveError(val status: Int) : IOException("Drive HTTP $status")

/** A token refresh can fill in local camera details while an editor is open.
 * Compare all Drive fields and carry forward the refreshed display details. */
internal fun List<CalendarPhoto>.currentForWrite(original: CalendarPhoto): CalendarPhoto {
    val current = find { it.id == original.id } ?: throw DriveError(409)
    if (current != original.copy(capture = current.capture)) throw DriveError(409)
    return current
}

/** Optional, read-only camera data. Old re-encoded files often have none. */
private fun JsonObject.readCapture(): PhotoCapture? {
    val media = get("imageMediaMetadata")?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
    val location = media.get("location")?.takeIf { it.isJsonObject }?.asJsonObject
    fun number(name: String) = location?.get(name)?.takeIf { it.isJsonPrimitive }?.asString?.toDoubleOrNull()
    return photoCapture(media.get("time")?.takeIf { it.isJsonPrimitive }?.asString,
        number("latitude"), number("longitude"))
}

/** Only files created by this client, owned by this Drive, in this Daydrift account's album.
 * The date lives on each file, so two devices never overwrite a shared index. */
internal class CalendarDrive(
    private val album: String,
    private val token: String,
    private val client: OkHttpClient = http
) {
    init { require(idPattern.matches(album)) }
    private var folderId: String? = null
    private data class Directory(val parent: String, val date: LocalDate, val kind: String)
    private val directories = mutableMapOf<Directory, String>()
    var groups: List<PhotoGroup> = emptyList()
        private set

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

    fun storage(): DriveStorage {
        val fields = "storageQuota(limit,usage,usageInDrive)"
        val quota = execute(Request.Builder().url("$API/about?fields=$fields")).getAsJsonObject("storageQuota")
        fun bytes(key: String) = quota[key]?.takeUnless { it.isJsonNull }?.asString?.toLongOrNull()?.takeIf { it >= 0 }
        return DriveStorage(requireNotNull(bytes("usage")), bytes("limit"), bytes("usageInDrive"))
    }

    private val ownedAlbumQuery = "'me' in owners and appProperties has { key='daydriftAlbum' and value='$album' }"

    /** Drive counts trashed files towards quota. Read only usage metadata, including
     * grouped and legacy photos, without loading the gallery or changing its state. */
    suspend fun daydriftUsage(): DaydriftUsage {
        var used = 0L
        var trash = 0L
        var count = 0
        val seen = hashSetOf<String>()
        val pages = hashSetOf<String>()
        var page: String? = null
        do {
            currentCoroutineContext().ensureActive()
            val url = "$API/files".toHttpUrl().newBuilder()
                .addQueryParameter("q", "$ownedAlbumQuery and mimeType = 'image/jpeg'")
                .addQueryParameter("spaces", "drive")
                .addQueryParameter("pageSize", "1000")
                .addQueryParameter("fields", "nextPageToken,incompleteSearch,files(id,trashed,quotaBytesUsed)")
                .apply { page?.let { addQueryParameter("pageToken", it) } }.build()
            val response = execute(Request.Builder().url(url))
            check(response["incompleteSearch"]?.asBoolean != true)
            for (entry in requireNotNull(response.getAsJsonArray("files"))) {
                val file = entry.asJsonObject
                val id = file["id"].asString
                require(idPattern.matches(id))
                if (!seen.add(id)) continue
                // An unknown size must not appear to be a zero-byte file.
                val bytes = requireNotNull(file["quotaBytesUsed"]?.asString?.toLongOrNull())
                require(bytes >= 0L)
                used = Math.addExact(used, bytes)
                if (file["trashed"].asBoolean) trash += bytes else count++
            }
            page = response["nextPageToken"]?.takeUnless { it.isJsonNull }?.asString
            if (!page.isNullOrBlank()) check(pages.add(page))
        } while (!page.isNullOrBlank())
        return DaydriftUsage(used, count, trash)
    }

    fun list(): List<CalendarPhoto> {
        val discovered = mutableMapOf<Directory, String>()
        val photos = mutableListOf<CalendarPhoto>()
        val folders = mutableListOf<PhotoGroup>()
        var folder: String? = null
        var page: String? = null
        do {
            val url = "$API/files".toHttpUrl().newBuilder()
                .addQueryParameter("q", "trashed = false and $ownedAlbumQuery")
                .addQueryParameter("spaces", "drive")
                .addQueryParameter("pageSize", "1000")
                .addQueryParameter("orderBy", "createdTime desc")
                .addQueryParameter("fields", "nextPageToken,files(id,name,description,parents,mimeType,appProperties," +
                    "version,shared,imageMediaMetadata(time,location(latitude,longitude)))")
                .apply { page?.let { addQueryParameter("pageToken", it) } }.build()
            val result = execute(Request.Builder().url(url))
            for (entry in result.getAsJsonArray("files")) {
                val file = entry.asJsonObject
                val id = file["id"]?.asString ?: continue
                if (!idPattern.matches(id)) continue
                val props = file.getAsJsonObject("appProperties") ?: continue
                if (props["daydriftAlbum"]?.asString != album) continue
                val mime = file["mimeType"]?.asString
                val day = props["date"]?.asString
                if (day == null) {
                    if (mime == FOLDER && folder == null && file["shared"]?.asBoolean == false) folder = id
                    continue
                }
                val date = runCatching { LocalDate.parse(day) }.getOrNull() ?: continue
                val version = file["version"]?.asString.orEmpty()
                val description = file["description"]?.asString.orEmpty()
                when (mime) {
                    FOLDER -> if (props.has("directory") && file["shared"]?.asBoolean == false) {
                        val parent = file.getAsJsonArray("parents")?.firstOrNull()?.asString ?: continue
                        val kind = props["directory"].asString
                        if (kind == "day" || kind == "photos") discovered[Directory(parent, date, kind)] = id
                    } else if (props["daydriftGroup"]?.asString == "active") {
                        val name = file["name"]?.asString ?: continue
                        val icon = props["icon"]?.asString.orEmpty()
                        folders += PhotoGroup(id, date, version, GroupDetails(name, description, icon))
                    }
                    "image/jpeg" -> {
                        val parent = file.getAsJsonArray("parents")?.firstOrNull()?.asString
                        photos += CalendarPhoto(id, date, version, description, parent, file.readCapture())
                    }
                }
            }
            page = result["nextPageToken"]?.asString
        } while (!page.isNullOrBlank())
        folderId = folder
        directories.clear()
        directories.putAll(discovered)
        groups = folders.distinctBy { it.id }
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

    // Re-read the owner, album and version before changing a Drive item. Never
    // publish a caption or move a photo into a folder that has become shared.
    private fun verify(id: String, day: LocalDate, version: String?, group: Boolean) {
        require(idPattern.matches(id))
        val file = execute(Request.Builder().url(
            "$API/files/$id?fields=shared,trashed,ownedByMe,appProperties,version,mimeType"))
        if (file["shared"]?.asBoolean != false || file["ownedByMe"]?.asBoolean != true) throw DriveError(403)
        val props = file.getAsJsonObject("appProperties")
        if (file["trashed"]?.asBoolean != false || props?.get("daydriftAlbum")?.asString != album ||
            props["date"]?.asString != day.toString() || (version != null && file["version"]?.asString != version) ||
            file["mimeType"]?.asString != (if (group) FOLDER else "image/jpeg") ||
            (group && props["daydriftGroup"]?.asString != "active")) throw DriveError(409)
    }

    private fun childFolder(key: Directory, name: String): String {
        // A folder may have been moved, shared or trashed since the last sync.
        directories[key]?.let { id ->
            val fields = "shared,trashed,ownedByMe,parents,appProperties,mimeType,name"
            val file = execute(Request.Builder().url("$API/files/$id?fields=$fields"))
            val props = file.getAsJsonObject("appProperties")
            if (file["shared"]?.asBoolean == false && file["trashed"]?.asBoolean == false &&
                file["ownedByMe"]?.asBoolean == true && file["mimeType"]?.asString == FOLDER &&
                file["name"]?.asString == name && file.getAsJsonArray("parents")?.firstOrNull()?.asString == key.parent &&
                props?.get("daydriftAlbum")?.asString == album && props["directory"]?.asString == key.kind &&
                props["date"]?.asString == key.date.toString()) return id
        }
        val body = metadata(name, FOLDER, key.date).apply {
            add("parents", com.google.gson.JsonArray().apply { add(key.parent) })
            getAsJsonObject("appProperties").addProperty("directory", key.kind)
        }.toString().toRequestBody(jsonType)
        val id = execute(Request.Builder().url("$API/files?fields=id").post(body))["id"].asString
        require(idPattern.matches(id))
        directories[key] = id
        return id
    }

    private fun photoFolder(date: LocalDate): String {
        val day = childFolder(Directory(folder(), date, "day"), date.toString())
        return childFolder(Directory(day, date, "photos"), "사진들")
    }

    private fun destination(date: LocalDate, group: PhotoGroup?): String {
        if (group == null) return photoFolder(date)
        require(date == group.date)
        verify(group.id, date, version = null, group = true)
        return group.id
    }

    fun saveGroup(date: LocalDate, original: PhotoGroup?, details: GroupDetails): PhotoGroup {
        require(details.name.isNotBlank() && details.name.length <= 60 && details.description.length <= 1000)
        val body = metadata(details.name, FOLDER, date).apply {
            if (original == null) add("parents", com.google.gson.JsonArray().apply { add(photoFolder(date)) })
            else remove("mimeType")
            addProperty("description", details.description)
            getAsJsonObject("appProperties").apply {
                addProperty("daydriftGroup", "active")
                addProperty("icon", details.icon)
            }
        }.toString().toRequestBody(jsonType)
        val request = if (original == null) Request.Builder().url("$API/files?fields=id,version").post(body)
        else {
            require(date == original.date)
            verify(original.id, date, original.version, group = true)
            Request.Builder().url("$API/files/${original.id}?fields=id,version").patch(body)
        }
        val result = execute(request)
        return PhotoGroup(result["id"].asString, date, result["version"].asString, details)
    }

    fun dissolve(group: PhotoGroup) {
        verify(group.id, group.date, group.version, group = true)
        // The Drive folder may also contain personal files we cannot see.
        // Only retire the calendar grouping, never trash or walk that folder.
        val body = """{"appProperties":{"daydriftGroup":"inactive"}}""".toRequestBody(jsonType)
        execute(Request.Builder().url("$API/files/${group.id}?fields=id").patch(body))
    }

    fun updatePhoto(photo: CalendarPhoto, caption: String, group: PhotoGroup?, move: Boolean): CalendarPhoto {
        require(caption.length <= 1000 || caption == photo.caption)
        verify(photo.id, photo.date, photo.version, group = false)
        val url = "$API/files/${photo.id}?fields=id,version".toHttpUrl().newBuilder()
        val parent = if (move) destination(photo.date, group) else photo.parentId
        if (parent != photo.parentId) {
            url.addQueryParameter("addParents", requireNotNull(parent))
            photo.parentId?.let { url.addQueryParameter("removeParents", it) }
        }
        val body = JsonObject().apply {
            if (caption != photo.caption) addProperty("description", caption)
        }.toString().toRequestBody(jsonType)
        val result = execute(Request.Builder().url(url.build()).patch(body))
        return photo.copy(caption = caption, parentId = parent, version = result["version"].asString)
    }

    fun upload(date: LocalDate, jpeg: ByteArray, group: PhotoGroup? = null): CalendarPhoto {
        val parent = destination(date, group)
        val mime = "image/jpeg"
        val name = "Daydrift-$date-${java.util.UUID.randomUUID().toString().take(8)}.jpg"
        val info = metadata(name, mime, date).apply {
            add("parents", com.google.gson.JsonArray().apply { add(parent) })
        }
        val body = MultipartBody.Builder().setType("multipart/related".toMediaType())
            .addPart(info.toString().toRequestBody(jsonType))
            .addPart(jpeg.toRequestBody(mime.toMediaType())).build()
        val file = execute(Request.Builder()
            .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,version")
            .post(body))
        return CalendarPhoto(file["id"].asString, date, file["version"]?.asString.orEmpty(), parentId = parent)
    }

    fun trash(photo: CalendarPhoto) {
        // Recheck the version the user confirmed, even if the calendar was just synced.
        verify(photo.id, photo.date, photo.version, group = false)
        val result = execute(Request.Builder().url("$API/files/${photo.id}?fields=trashed")
            .patch("""{"trashed":true}""".toRequestBody(jsonType)))
        check(result["trashed"]?.asBoolean == true)
    }
}
