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
    private val identity by lazy { Identity.getAuthorizationClient(app) }
    private val resolutions = Channel<PendingIntent>(Channel.BUFFERED)
    val requests = resolutions.receiveAsFlow()
    private var token: String? by mutableStateOf(null)
    private var drive: CalendarDrive? = null
    private var lastSync = 0L
    var email by mutableStateOf(prefs.getString(album, null))
        private set
    var photos by mutableStateOf<List<CalendarPhoto>>(emptyList())
        private set
    var progress by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    val connected get() = token != null
    private fun sameUser() = uid != null && auth.currentUser?.uid == uid

    private fun runAction(label: String, action: suspend () -> Unit) {
        if (progress != null || !sameUser()) return
        progress = label
        message = null
        viewModelScope.launch {
            try {
                action()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (e: Exception) {
                if (e is DriveError && e.status == 401) {
                    drive = null
                    token = null
                    photos = emptyList()
                }
                message = when {
                    e is ApiException && e.statusCode == 16 -> "Drive 연결을 취소했어요."
                    e is ApiException && e.statusCode == 10 -> "Google 인증 정보를 확인하지 못했어요. 공식 배포판에서 다시 시도해 주세요."
                    e is ApiException || e is DriveError && e.status == 401 -> "Google Drive를 다시 연결해 주세요."
                    e is DriveError && e.status == 403 -> "Drive 접근 권한과 남은 용량을 확인해 주세요."
                    e is DriveError && e.status == 404 -> "Drive에서 사진이나 폴더가 변경됐어요. 새로고침해 주세요."
                    else -> "처리하지 못했어요. 네트워크와 사진을 확인한 뒤 새로고침해 주세요."
                }
            } finally {
                progress = null
            }
        }
    }

    fun refresh(interactive: Boolean) {
        if (!interactive && (email == null || saved.contains("pickDay") || saved.contains("authorizing") ||
            connected && SystemClock.elapsedRealtime() - lastSync < 30_000)) return
        runAction("Drive 확인 중") {
            val request = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(PHOTO_SCOPE)))
            email?.let { request.setAccount(Account(it, "com.google")) }
            val result = identity.authorize(request.build()).await()
            if (result.hasResolution()) {
                token = null
                drive = null
                photos = emptyList()
                if (interactive) {
                    val intent = requireNotNull(result.pendingIntent)
                    saved["authorizing"] = album
                    resolutions.send(intent)
                } else message = "사진을 보려면 Google Drive를 다시 연결해 주세요."
            } else attach(result)
        }
    }

    fun authorized(intent: Intent?) {
        if (saved.remove<String>("authorizing") != album || !sameUser()) return
        if (intent == null) {
            message = "Drive 연결을 취소했어요."
            return
        }
        runAction("사진 목록을 불러오는 중") {
            attach(identity.getAuthorizationResultFromIntent(intent))
        }
    }

    private suspend fun attach(result: AuthorizationResult) {
        check(sameUser())
        val access = requireNotNull(result.accessToken)
        val api = CalendarDrive(album, access)
        val address = withContext(Dispatchers.IO) { api.email() }
        if (email != null && !address.equals(email, ignoreCase = true)) {
            drive = null
            token = null
            photos = emptyList()
            message = "기존 연결을 해제한 뒤 다른 계정을 선택해 주세요."
            return
        }
        val list = withContext(Dispatchers.IO) { api.list() }
        check(sameUser())
        prefs.edit().putString(album, address).apply()
        drive = api
        email = address
        token = access
        photos = list
        lastSync = SystemClock.elapsedRealtime()
    }

    fun disconnect() {
        if (progress != null) return
        saved.remove<String>("authorizing")
        prefs.edit().remove(album).apply()
        drive = null
        token = null
        photos = emptyList()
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

    fun picking(date: LocalDate) {
        saved["pickDay"] = date.toString()
        saved["pickAlbum"] = album
        saved["pickAccount"] = email
        message = null
    }

    fun pickerUnavailable() {
        picked(emptyList())
        message = "사진 선택 화면을 열 수 없어요. 기기의 사진 앱을 확인해 주세요."
    }

    fun picked(uris: List<Uri>) {
        val day = saved.remove<String>("pickDay") ?: return
        val target = saved.remove<String>("pickAlbum")
        val account = saved.remove<String>("pickAccount")
        if (uris.isEmpty() || target != album || account != email || account == null) return
        if (uris.size > MAX_PHOTOS) {
            message = "한 번에 ${MAX_PHOTOS}장까지 선택해 주세요."
            return
        }
        runAction("사진 준비 중") {
            if (!connected || SystemClock.elapsedRealtime() - lastSync > 45 * 60_000L) {
                val request = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(PHOTO_SCOPE)))
                    .setAccount(Account(account, "com.google")).build()
                val result = identity.authorize(request).await()
                if (result.hasResolution()) {
                    message = "Drive를 다시 연결한 뒤 사진을 선택해 주세요."
                    return@runAction
                }
                attach(result)
                if (!connected || email != account) return@runAction
            }
            val api = requireNotNull(drive)
            val date = LocalDate.parse(day)
            var failed = 0
            for ((index, uri) in uris.withIndex()) {
                progress = "사진 올리는 중  ${index + 1} / ${uris.size}"
                val photo = try {
                    withContext(Dispatchers.IO) {
                        val jpeg = calendarJpeg(app.contentResolver, uri)
                        check(sameUser())
                        api.upload(date, jpeg)
                    }
                } catch (cancel: CancellationException) { throw cancel }
                catch (error: DriveError) { throw error }
                catch (_: Exception) { failed++; continue }
                photos = listOf(photo) + photos
            }
            if (failed > 0) message = "${failed}장을 올리지 못했어요. 새로고침 후 확인해 주세요."
        }
    }

    fun remove(photo: CalendarPhoto) {
        val api = drive ?: return
        if (photo !in photos) return
        runAction("휴지통으로 옮기는 중") {
            withContext(Dispatchers.IO) { api.trash(photo) }
            photos = photos - photo
        }
    }
}
