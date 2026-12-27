package com.bettertick.ui.screens.calendar.photos

import android.accounts.Account
import android.app.Application
import android.app.PendingIntent
import android.content.ContentResolver
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.request.ImageRequest
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.firebase.auth.FirebaseAuth
import com.bettertick.update.InstallWindow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.time.LocalDate
import javax.inject.Inject

internal const val MAX_PHOTOS = 8

/** Date is a calendar day, never a timestamp. Only the chosen image pixels leave the device. */
internal fun calendarJpeg(resolver: ContentResolver, uri: Uri): ByteArray {
    require(uri.scheme == ContentResolver.SCHEME_CONTENT)
    val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
        val w = info.size.width
        val h = info.size.height
        val scale = minOf(1f, 2048f / maxOf(w, h))
        decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
    try {
        val opaque = if (!bitmap.hasAlpha()) bitmap else {
            Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888).also {
                Canvas(it).apply {
                    drawColor(android.graphics.Color.WHITE)
                    drawBitmap(bitmap, 0f, 0f, null)
                }
            }
        }
        try {
            return ByteArrayOutputStream().use {
                check(opaque.compress(Bitmap.CompressFormat.JPEG, 88, it))
                it.toByteArray()
            }
        } finally {
            if (opaque !== bitmap) opaque.recycle()
        }
    } finally {
        bitmap.recycle()
    }
}

// Another device may have edited or retired the group since the last sync. Read once
// on a conflict, but never replay the write or switch the draft to the new version.
internal suspend fun <T : Any> CalendarDrive.editGroupOrRefresh(
    original: PhotoGroup?, onRefresh: (List<CalendarPhoto>, List<PhotoGroup>) -> Unit,
    write: CalendarDrive.() -> T
): T? {
    return try {
        withContext(Dispatchers.IO) { write() }
    } catch (error: DriveError) {
        if (original == null || (error.status != 404 && error.status != 409)) throw error
        val photos = withContext(Dispatchers.IO) { list() }
        if (groups.any { it.id == original.id && it.version == original.version }) throw error
        onRefresh(photos, groups)
        null
    }
}

@HiltViewModel
internal class CalendarPhotoViewModel @Inject constructor(
    private val app: Application,
    private val auth: FirebaseAuth,
    private val saved: SavedStateHandle
) : ViewModel() {
    private val uid = auth.currentUser?.uid
    private val album = android.util.Base64.encodeToString(
        MessageDigest.getInstance("SHA-256").digest("daydrift-calendar:$uid".toByteArray()),
        android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING
    )
    private val prefs = app.getSharedPreferences("calendar_drive", 0)
    private fun captures(account: String) = PhotoCaptureStore(app.noBackupFilesDir, album, account)
    internal val uploadGuide = PhotoUploadGuide(prefs, album)
    private val identity by lazy { Identity.getAuthorizationClient(app) }
    private val resolutions = Channel<PendingIntent>(Channel.BUFFERED)
    val requests = resolutions.receiveAsFlow()
    private var token: String? by mutableStateOf(null)
    private var drive: CalendarDrive? = null
    private var lastSync = 0L
    var email by mutableStateOf(prefs.getString(album, null))
        private set
    private val usage = mutableMapOf<String, DriveStorageCache>()
    fun storageFor(account: String): DriveStorageCache? {
        if (!sameUser() || account.isBlank()) return null
        return usage.getOrPut(account) { DriveStorageCache(prefs, album, account) }
    }
    var photos by mutableStateOf<List<CalendarPhoto>>(emptyList())
        private set
    var groups by mutableStateOf<List<PhotoGroup>>(emptyList())
        private set
    var progress by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    val connected get() = token != null
    private fun sameUser() = uid != null && auth.currentUser?.uid == uid

    private fun runAction(
        label: String, storageAccount: String? = null, writing: Boolean = true, action: suspend () -> Unit
    ) {
        if (progress != null || !sameUser()) return
        progress = label
        message = null
        viewModelScope.launch {
            // The upload can outlive the picker or the sheet that started it.
            if (writing) InstallWindow.enterEditor()
            try {
                action()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (e: Exception) {
                if (e is DriveError && e.status == 401) {
                    (storageAccount ?: email)?.let { storageFor(it)?.invalidate() }
                    drive = null
                    token = null
                    photos = emptyList()
                    groups = emptyList()
                }
                message = when {
                    e is ApiException && e.statusCode == 16 -> "Drive 연결을 취소했어요."
                    e is ApiException && e.statusCode == 10 -> "Google 인증 정보를 확인하지 못했어요. 공식 배포판에서 다시 시도해 주세요."
                    e is ApiException || e is DriveError && e.status == 401 -> "Google Drive를 다시 연결해 주세요."
                    e is DriveError && e.status == 403 -> "Drive의 공유 설정과 접근 권한, 남은 용량을 확인해 주세요."
                    e is DriveError && e.status == 409 -> "Drive에서 내용이 바뀌었어요. 새로고침한 다음 다시 편집해 주세요."
                    e is DriveError && e.status == 404 -> "Drive에서 사진이나 폴더가 변경됐어요. 새로고침해 주세요."
                    else -> "처리하지 못했어요. 네트워크와 사진을 확인한 뒤 새로고침해 주세요."
                }
            } finally {
                if (writing) InstallWindow.leaveEditor()
                progress = null
            }
        }
    }

    // The account screen has its own navigation-scoped model. Only inspect quota there.
    fun refresh(interactive: Boolean, storageAccount: String? = null) {
        val account = email ?: storageAccount?.takeIf { it.isNotBlank() }
        if (progress != null || !sameUser() || (!interactive && saved.contains("authorizing"))) return
        if (storageAccount != null) {
            val cache = storageFor(storageAccount) ?: return
            if (!cache.beginRefresh(force = interactive)) {
                message = null
                return
            }
        } else if (!interactive && (account == null || saved.contains("pickDay") ||
            connected && SystemClock.elapsedRealtime() - lastSync < 30_000)) return
        runAction("Drive 확인 중", storageAccount, writing = false) {
            val request = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(PHOTO_SCOPE)))
            account?.let { request.setAccount(Account(it, "com.google")) }
            val result = identity.authorize(request.build()).await()
            if (result.hasResolution()) {
                token = null
                drive = null
                photos = emptyList()
                groups = emptyList()
                storageAccount?.let { storageFor(it)?.invalidate() }
                if (interactive) {
                    val intent = requireNotNull(result.pendingIntent)
                    saved["authorizing"] = album
                    resolutions.send(intent)
                } else message = if (storageAccount == null) "사진을 보려면 Google Drive를 다시 연결해 주세요."
                    else "저장용량을 확인하려면 Drive 연결이 필요해요."
            } else attach(result, storageAccount)
        }
    }

    fun authorized(intent: Intent?, storageAccount: String? = null) {
        if (saved.remove<String>("authorizing") != album || !sameUser()) return
        if (intent == null) {
            message = "Drive 연결을 취소했어요."
            return
        }
        storageAccount?.let { storageFor(it)?.beginRefresh(force = true) }
        runAction(if (storageAccount == null) "사진 목록을 불러오는 중" else "저장용량 확인 중", storageAccount, writing = false) {
            attach(identity.getAuthorizationResultFromIntent(intent), storageAccount)
        }
    }

    private suspend fun attach(result: AuthorizationResult, storageAccount: String?) {
        check(sameUser())
        val access = requireNotNull(result.accessToken)
        val api = CalendarDrive(album, access)
        val address = withContext(Dispatchers.IO) { api.email() }
        val expected = email ?: storageAccount?.takeIf { it.isNotBlank() }
        if (expected != null && !address.equals(expected, ignoreCase = true)) {
            drive = null
            token = null
            photos = emptyList()
            groups = emptyList()
            storageAccount?.let { storageFor(it)?.invalidate() }
            message = "기존 연결을 해제한 뒤 다른 계정을 선택해 주세요."
            return
        }
        if (storageAccount != null) {
            val cache = storageFor(storageAccount) ?: return
            val quota = withContext(Dispatchers.IO) { api.storage() }
            check(sameUser())
            cache.showTotal(quota)
            val usage = withContext(Dispatchers.IO) { api.daydriftUsage() }
            check(sameUser())
            cache.complete(quota, usage)
            return
        }
        val list = withContext(Dispatchers.IO) { captures(address).restore(api.list()) }
        check(sameUser())
        storageFor(address)?.reconcile(list.size)
        prefs.edit().putString(album, address).apply()
        drive = api
        email = address
        token = access
        groups = api.groups
        photos = list
        lastSync = SystemClock.elapsedRealtime()
    }

    fun disconnect() {
        if (progress != null) return
        saved.remove<String>("authorizing")
        email?.let { storageFor(it)?.invalidate() }
        prefs.edit().remove(album).apply()
        drive = null
        token = null
        photos = emptyList()
        groups = emptyList()
        email = null
        message = null
    }

    fun image(photo: CalendarPhoto): ImageRequest? {
        val access = token ?: return null
        if (!sameUser()) return null
        val key = "calendar/$album/${photo.id}/${photo.version}"
        return ImageRequest.Builder(app).data(photo.url).addHeader("Authorization", "Bearer $access")
            .diskCacheKey(key).build()
    }

    fun picking(date: LocalDate, groupId: String?) {
        saved["pickGroup"] = groupId
        saved["pickDay"] = date.toString()
        saved["pickAlbum"] = album
        saved["pickAccount"] = email
        message = null
    }

    fun pickerUnavailable() {
        picked(emptyList())
        message = "사진 선택 화면을 열 수 없어요. 기기의 사진 앱을 확인해 주세요."
    }

    private suspend fun driveForWrite(): CalendarDrive {
        val account = email ?: throw DriveError(401)
        if (!connected || SystemClock.elapsedRealtime() - lastSync > 45 * 60_000L) {
            val request = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(PHOTO_SCOPE)))
                .setAccount(Account(account, "com.google")).build()
            val result = identity.authorize(request).await()
            if (result.hasResolution()) throw DriveError(401)
            attach(result, storageAccount = null)
        }
        check(sameUser() && account == email)
        return drive ?: throw DriveError(401)
    }

    fun picked(uris: List<Uri>) {
        val day = saved.remove<String>("pickDay") ?: return
        val groupId = saved.remove<String>("pickGroup")
        val target = saved.remove<String>("pickAlbum")
        val account = saved.remove<String>("pickAccount")
        if (uris.isEmpty() || target != album || account != email || account == null) return
        if (uris.size > MAX_PHOTOS) {
            message = "한 번에 ${MAX_PHOTOS}장까지 선택해 주세요."
            return
        }
        runAction("사진 준비 중") {
            val api = driveForWrite()
            val date = LocalDate.parse(day)
            val details = captures(account)
            val group = groupId?.let { id -> groups.find { it.id == id && it.date == date } ?: throw DriveError(409) }
            var failed = 0
            for ((index, uri) in uris.withIndex()) {
                progress = "사진 올리는 중  ${index + 1} / ${uris.size}"
                val photo = try {
                    withContext(Dispatchers.IO) {
                        val capture = readPhotoCapture(app.contentResolver, uri)
                        val jpeg = calendarJpeg(app.contentResolver, uri)
                        check(sameUser())
                        val uploaded = api.upload(date, jpeg, group)
                        if (capture != null) details.update(uploaded.id, capture)
                        uploaded.copy(capture = capture)
                    }
                } catch (cancel: CancellationException) { throw cancel }
                catch (error: DriveError) { throw error }
                catch (_: Exception) { failed++; continue }
                storageFor(account)?.invalidate()
                photos = listOf(photo) + photos
            }
            if (failed > 0) message = "${failed}장을 올리지 못했어요. 새로고침 후 확인해 주세요."
        }
    }

    private fun showGroupRefresh(list: List<CalendarPhoto>, latest: List<PhotoGroup>) {
        check(sameUser())
        email?.let { storageFor(it)?.reconcile(list.size) }
        // A group conflict refreshes the same files without a new device import.
        val previous = photos.associateBy { it.id }
        photos = list.map { photo ->
            previous[photo.id]?.capture?.let { photo.copy(capture = it) } ?: photo
        }
        groups = latest
    }

    fun saveGroup(date: LocalDate, original: PhotoGroup?, details: GroupDetails, onSaved: (PhotoGroup) -> Unit) {
        runAction("그룹 저장 중") {
            val api = driveForWrite()
            if (original != null && original !in groups) return@runAction
            val savedGroup = api.editGroupOrRefresh(original, ::showGroupRefresh) {
                saveGroup(date, original, details)
            } ?: return@runAction
            check(sameUser())
            groups = if (original == null) listOf(savedGroup) + groups
                else groups.map { if (it.id == savedGroup.id) savedGroup else it }
            onSaved(savedGroup)
        }
    }

    fun dissolve(group: PhotoGroup, onSaved: () -> Unit) {
        runAction("그룹 해제 중") {
            val api = driveForWrite()
            if (group !in groups) return@runAction
            api.editGroupOrRefresh(group, ::showGroupRefresh) { dissolve(group) } ?: return@runAction
            check(sameUser())
            groups = groups - group
            onSaved()
        }
    }

    fun savePhoto(photo: CalendarPhoto, caption: String, groupId: String?, onSaved: () -> Unit) {
        runAction("사진 정보 저장 중") {
            val api = driveForWrite()
            val latest = photos.currentForWrite(photo)
            val current = groups.find { it.contains(latest) }
            val target = groupId?.let { id ->
                groups.find { it.id == id && it.date == photo.date } ?: throw DriveError(409)
            }
            val updated = withContext(Dispatchers.IO) {
                api.updatePhoto(latest, caption, target, move = current?.id != groupId)
            }
            check(sameUser())
            photos = photos.map { if (it.id == updated.id) updated else it }
            onSaved()
        }
    }

    fun collect(group: PhotoGroup, ids: Set<String>, onSaved: () -> Unit) {
        runAction("사진 묶는 중") {
            val api = driveForWrite()
            if (group !in groups) throw DriveError(409)
            val selected = photos.filter { it.id in ids && it.date == group.date && !group.contains(it) }
            if (selected.size != ids.size) throw DriveError(409)
            selected.forEachIndexed { index, photo ->
                progress = "사진 묶는 중  ${index + 1} / ${selected.size}"
                check(sameUser())
                val updated = withContext(Dispatchers.IO) { api.updatePhoto(photo, photo.caption, group, move = true) }
                photos = photos.map { if (it.id == photo.id) updated else it }
            }
            onSaved()
        }
    }

    fun remove(photo: CalendarPhoto) {
        runAction("휴지통으로 옮기는 중") {
            val api = driveForWrite()
            val latest = photos.currentForWrite(photo)
            val account = email
            withContext(Dispatchers.IO) {
                api.trash(latest)
                account?.let { captures(it).update(latest.id, null) }
            }
            email?.let { storageFor(it)?.invalidate() }
            photos = photos - latest
        }
    }
}
