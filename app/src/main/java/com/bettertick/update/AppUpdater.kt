package com.bettertick.update

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.withLock

/**
 * Polls the Daydrift repo's `latest-debug` Release, compares its
 * versionCode (from the version.json asset) against the installed APK's
 * versionCode, and if newer downloads Daydrift.apk and launches the
 * system installer prompt. Network + disk I/O on IO dispatcher.
 */
object AppUpdater {
    private const val TAG = "AppUpdater"
    private const val API_URL =
        "https://api.github.com/repos/YuInseo/BetterTick/releases/tags/latest-debug"
    private const val RELEASE_URL = "https://github.com/YuInseo/BetterTick/releases/download/latest-debug"
    const val APK_URL = "$RELEASE_URL/Daydrift.apk"
    private val transport = UpdateTransport()

    data class Release(
        val versionCode: Long,
        val versionName: String,
        val apkUrl: String,
        val apkName: String,
        val sizeBytes: Long
    )

    /** 마지막 fetchLatest 실패 사유. UI 진단용 — 성공 시 null. */
    @Volatile var lastFetchError: String? = null
        private set

    /**
     * True when the last check failed only because CI was re-publishing the
     * release (it is deleted and re-created on every push to main, so for a
     * minute the tag 404s or lacks the APK). Not a real error — try later.
     */
    @Volatile var lastFetchPublishing: Boolean = false
        private set

    const val PUBLISHING_MESSAGE = "새 버전을 배포하는 중이에요. 1~2분 뒤 다시 확인해 주세요."

    private fun failureReason(error: Exception): String = when (error) {
        is SocketTimeoutException -> "서버 응답 시간이 초과됐어요."
        is UnknownHostException -> "업데이트 서버에 연결할 수 없어요."
        is UpdateHttpException -> "서버가 요청을 처리하지 못했어요 (HTTP ${error.code})."
        else -> "네트워크 연결과 저장 공간을 확인해 주세요."
    }

    /** 마지막 downloadApk 실패 사유. UI 진단용 — 성공 시 null. */
    @Volatile var lastDownloadError: String? = null
        private set

    /** If the API times out or is rate-limited, retry the public release manifest directly. */
    suspend fun fetchLatest(): Release? = fetchLatest(transport)

    internal suspend fun fetchLatest(client: UpdateTransport): Release? = withContext(Dispatchers.IO) {
        lastFetchError = null
        lastFetchPublishing = false
        repeat(3) { attempt ->
            try {
                val release = fetchOnce(client, useApi = attempt == 0)
                lastFetchPublishing = false
                lastFetchError = null
                return@withContext release
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastFetchPublishing = e is UpdateHttpException && e.code == 404
                lastFetchError = if (lastFetchPublishing) PUBLISHING_MESSAGE else failureReason(e)
                Log.w(TAG, "Update check attempt ${attempt + 1} failed", e)
                if (attempt < 2) delay(if (lastFetchPublishing) 5_000L else 1_000L)
            }
        }
        null
    }

    private fun fetchOnce(client: UpdateTransport, useApi: Boolean): Release {
        var size = 0L
        if (useApi) {
            val assets = JSONObject(client.text(API_URL, api = true)).getJSONArray("assets")
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (asset.optString("name") == "Daydrift.apk") size = asset.optLong("size")
            }
            if (size <= 0) throw UpdateHttpException(404)
        }
        // CI publishes both assets under this fixed tag. On the fallback path the transfer
        // validates Content-Length and the exact package version without needing the API.
        val metadata = JSONObject(client.text("$RELEASE_URL/version.json"))
        val code = metadata.getLong("versionCode")
        val name = metadata.getString("versionName")
        if (code <= 0 || name.isBlank() || metadata.getString("apkUrl") != APK_URL) {
            throw IOException("업데이트 정보를 확인할 수 없어요.")
        }
        return Release(code, name, APK_URL, "Daydrift.apk", size)
    }

    fun currentVersionCode(context: Context): Long {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return if (Build.VERSION.SDK_INT >= 28) info.longVersionCode
        else @Suppress("DEPRECATION") info.versionCode.toLong()
    }

    fun currentVersionName(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0.0.0"

    fun isNewer(latestCode: Long, currentCode: Long): Boolean = latestCode > currentCode

    /** Result of [run], for the UI. */
    sealed class Outcome {
        data class UpToDate(val current: Long, val latest: Long) : Outcome()
        data class Failed(val message: String) : Outcome()
        object Publishing : Outcome()
        object Busy : Outcome()
        object Paused : Outcome()
        /** Downloaded; installs when the app goes to the background. */
        data class Ready(val versionName: String) : Outcome()
        /** Handed to the system installer (silent, or its confirm screen). */
        data class Installing(val versionName: String) : Outcome()
    }

    enum class Trigger {
        /** App opened — quiet; a silent update waits until the app is left. */
        APP_OPEN,
        /** 설정 > 업데이트 확인 — install right away. */
        USER,
        /** Periodic worker, app not on screen. */
        BACKGROUND
    }

    private val mutex = kotlinx.coroutines.sync.Mutex()
    private class Paused : Exception()

    fun discardPending() { pending = null }

    /** A verified APK waiting for the app to leave the screen (silent update). */
    @Volatile private var pending: Pair<File, String>? = null

    /** True while any activity of ours is started — kept by BetterTickApplication. */
    @Volatile var isForeground: Boolean = false

    /**
     * Check → download → verify → install, one run at a time (an app-open
     * check, the worker and the settings button used to download into the
     * same file at once and the installer got a half-written APK —
     * "앱 파일에 문제가 있습니다").
     */
    suspend fun run(
        context: Context,
        trigger: Trigger,
        onDownloading: suspend (Release) -> Unit = {}
    ): Outcome {
        val app = context.applicationContext
        fun checkAllowed() {
            if (trigger != Trigger.USER && !AutoUpdates.allowed(app, trigger)) throw Paused()
        }
        if (!mutex.tryLock()) return Outcome.Busy
        try {
            checkAllowed()
            val release = fetchLatest()
                ?: return if (lastFetchPublishing) Outcome.Publishing
                else Outcome.Failed("버전을 확인하지 못했어요.\n${lastFetchError.orEmpty()}")
            val current = currentVersionCode(app)
            if (!isNewer(release.versionCode, current)) return Outcome.UpToDate(current, release.versionCode)

            checkAllowed()
            onDownloading(release)
            val apk = downloadVerified(app, release, ::checkAllowed)
                ?: return Outcome.Failed("파일을 받지 못했어요.\n${lastDownloadError.orEmpty()}")

            checkAllowed()
            // A self-update can close the app. Only the manual button may interrupt editing.
            pending = null
            if (trigger != Trigger.USER && canInstallSilently(app) && isForeground) {
                pending = apk to release.versionName
                if (isForeground) return Outcome.Ready(release.versionName)
                pending = null
            }
            withContext(Dispatchers.IO) {
                checkAllowed()
                install(app, apk, release.versionName)
            }
            return Outcome.Installing(release.versionName)
        } catch (_: Paused) {
            return Outcome.Paused
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "update run failed", e)
            return Outcome.Failed("업데이트를 진행하지 못했어요. ${failureReason(e)}")
        } finally {
            mutex.unlock()
        }
    }

    /** The app left the screen — install a silent update that was waiting. */
    suspend fun onAppBackground(context: Context) {
        if (pending == null) return
        // Use the same lock as manual and scheduled downloads. Do not install a stale file.
        mutex.withLock {
            val (apk, name) = pending ?: return
            if (isForeground) return
            pending = null
            if (apk.isFile && AutoUpdates.read(context).enabled) {
                runCatching { install(context, apk, name) }
                    .onFailure { Log.w(TAG, "deferred install failed", it) }
            }
        }
    }

    // A self-update can qualify even if the first APK came from the browser. Android
    // still decides whether to ask for confirmation in UpdateInstallReceiver.
    fun canInstallSilently(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return false
        return context.packageManager.canRequestPackageInstalls() &&
            (Build.VERSION.SDK_INT < 37 || context.applicationInfo.targetSdkVersion >= 35)
    }

    /**
     * Downloads [release] to updates/Daydrift-<code>.apk and checks it is a
     * whole APK of this app (size + the package manager can read it). A file
     * already downloaded for that version is reused. A network interruption keeps
     * only this release's partial file and its strong validator for the next attempt.
     */
    private suspend fun downloadVerified(context: Context, release: Release, checkAllowed: () -> Unit): File? =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val file = File(dir, "Daydrift-${release.versionCode}.apk")
            val part = File(dir, file.name + ".part")
            val validator = transport.validatorFor(part)
            dir.listFiles()?.forEach { if (it != file && it != part && it != validator) it.delete() }
            lastDownloadError = null
            if (file.exists() && verify(context, file, release) == null) return@withContext file
            file.delete()
            repeat(3) { attempt ->
                try {
                    transport.download(release.apkUrl, part, release.sizeBytes) {
                        coroutineContext.ensureActive()
                        checkAllowed()
                    }
                    val problem = verify(context, part, release)
                    if (problem == null && part.renameTo(file)) {
                        lastDownloadError = null
                        return@withContext file
                    }
                    part.delete()
                    lastDownloadError = problem ?: "파일 저장 실패"
                } catch (e: IOException) {
                    Log.w(TAG, "APK download attempt ${attempt + 1} failed", e)
                    lastDownloadError = failureReason(e)
                }
                if (attempt < 2) delay(1_000L * (attempt + 1))
            }
            null
        }

    /** Null when [apk] is a complete APK of this app; else what is wrong. */
    private fun verify(context: Context, apk: File, release: Release): String? {
        if (release.sizeBytes > 0 && apk.length() != release.sizeBytes) {
            return "받은 파일 크기가 달라요 (${apk.length()} / ${release.sizeBytes} 바이트)"
        }
        val info = context.packageManager.getPackageArchiveInfo(apk.path, 0)
            ?: return "APK를 읽을 수 없어요 (파일 손상)"
        if (info.packageName != context.packageName) return "다른 앱의 APK예요 (${info.packageName})"
        val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode
        else @Suppress("DEPRECATION") info.versionCode.toLong()
        if (code != release.versionCode) return "배포 버전이 바뀌었어요. 다시 확인해 주세요."
        if (code <= currentVersionCode(context)) return "APK 버전($code)이 설치된 버전보다 높지 않아요"
        return null
    }

    /**
     * Hands [apk] to the system through a PackageInstaller session. The bytes
     * are copied into the session first, so later checks can't spoil them.
     * Without a prompt when allowed ([canInstallSilently]); otherwise
     * [UpdateInstallReceiver] shows the system confirm screen.
     */
    fun install(context: Context, apk: File, versionName: String) {
        val installer = context.packageManager.packageInstaller
        val params = android.content.pm.PackageInstaller.SessionParams(
            android.content.pm.PackageInstaller.SessionParams.MODE_FULL_INSTALL
        ).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
            if (Build.VERSION.SDK_INT >= 31) {
                setRequireUserAction(android.content.pm.PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val intent = Intent(context, UpdateInstallReceiver::class.java)
                .putExtra(UpdateInstallReceiver.EXTRA_VERSION, versionName)
            val flags = android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 31) android.app.PendingIntent.FLAG_MUTABLE else 0)
            val sender = android.app.PendingIntent.getBroadcast(context, id, intent, flags)
            session.commit(sender.intentSender)
        }
    }
}
