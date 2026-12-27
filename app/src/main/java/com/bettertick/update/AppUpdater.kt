package com.bettertick.update

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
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
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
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
        val sizeBytes: Long,
        val sha256: String? = null,
        val delta: Delta? = null
    )

    data class Delta(val name: String, val baseCode: Long, val baseHash: String,
                     val hash: String, val size: Long)

    private fun parseDelta(metadata: JSONObject, installedCode: Long, targetCode: Long, size: Long): Delta? {
        val d = metadata.optJSONObject("delta") ?: return null
        val name = "Daydrift-$installedCode-$targetCode.ddp"
        val baseHash = d.optString("baseSha256")
        val hash = d.optString("sha256")
        val bytes = d.optLong("size")
        if (d.optLong("baseVersionCode") != installedCode || d.optString("name") != name ||
            !ApkDelta.validHash(baseHash) || !ApkDelta.validHash(hash) ||
            bytes <= 0 || bytes >= size || size > ApkDelta.MAX_APK) return null
        return Delta(name, installedCode, baseHash, hash, bytes)
    }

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

    // Most checks end with this one small manifest. Only a newer release needs the
    // optional second size check. Keep retries for transient network faults.
    internal suspend fun fetchLatest(client: UpdateTransport, installedCode: Long): Release? =
        withContext(Dispatchers.IO) {
            lastFetchError = null
            lastFetchPublishing = false
            repeat(2) { attempt ->
                try {
                    val metadata = JSONObject(client.text("$RELEASE_URL/version.json"))
                    val code = metadata.getLong("versionCode")
                    val name = metadata.getString("versionName")
                    if (code <= 0 || name.isBlank() || metadata.getString("apkUrl") != APK_URL) {
                        lastFetchError = "업데이트 정보를 확인할 수 없어요."
                        return@withContext null
                    }
                    coroutineContext.ensureActive()
                    val declaredSize = metadata.optLong("apkSize")
                    val hash = metadata.optString("apkSha256").takeIf(ApkDelta::validHash)
                    if ((metadata.has("apkSha256") || metadata.has("apkSize")) &&
                        (hash == null || declaredSize !in 1..ApkDelta.MAX_APK)) {
                        lastFetchError = "업데이트 무결성 정보가 올바르지 않아요."
                        return@withContext null
                    }
                    val size = if (!isNewer(code, installedCode)) 0L
                        else if (declaredSize in 1..ApkDelta.MAX_APK && hash != null) declaredSize
                        else assetSize(client)
                    val delta = if (hash != null) parseDelta(metadata, installedCode, code, size) else null
                    return@withContext Release(code, name, APK_URL, "Daydrift.apk", size, hash, delta)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Update check attempt ${attempt + 1} failed", e)
                    if (attempt == 0 && e is IOException && (e !is UpdateHttpException || e.code >= 500)) {
                        delay(500)
                    } else {
                        lastFetchPublishing = e is UpdateHttpException && e.code == 404
                        lastFetchError = if (lastFetchPublishing) PUBLISHING_MESSAGE else failureReason(e)
                        return@withContext null
                    }
                }
            }
            null
        }

    private fun assetSize(client: UpdateTransport): Long {
        // A rate limit on the API doesn't invalidate the published manifest.
        // The transfer still requires Content-Length and exact package + version.
        val json = try {
            client.text(API_URL, api = true)
        } catch (e: IOException) {
            if (e is UpdateHttpException && e.code == 404) throw e
            return 0L
        }
        val assets = JSONObject(json).getJSONArray("assets")
        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            if (asset.optString("name") == "Daydrift.apk") {
                return asset.optLong("size").takeIf { it > 0 } ?: throw UpdateHttpException(404)
            }
        }
        throw UpdateHttpException(404)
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
        /** Verified and waiting for a manual tap or a deferred automatic install. */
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
    private val transfers = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val status = MutableStateFlow<UpdateStatus>(UpdateStatus.Idle)
    internal val updates = status.asStateFlow()
    private class Paused : Exception()

    fun discardPending() {
        val ready = status.value as? UpdateStatus.Ready ?: return
        if (ready.automatic) status.compareAndSet(ready, UpdateStatus.Idle)
    }

    /** A late response from an older installer session must not clear a newer download. */
    internal fun installerResponded(id: Int) {
        val waiting = status.value as? UpdateStatus.Preparing ?: return
        if (waiting.sessionId == id) status.compareAndSet(waiting, UpdateStatus.Idle)
    }

    /** True while any activity of ours is started — kept by BetterTickApplication. */
    val isForeground: Boolean get() = InstallWindow.foreground

    // Rotation stops the Activity's polling timer, not a transfer which has already started.
    internal fun checkWhileOpen(context: Context) {
        val app = context.applicationContext
        transfers.launch { run(app, Trigger.APP_OPEN) }
    }

    suspend fun run(
        context: Context,
        trigger: Trigger,
        onDownloading: suspend (Release) -> Unit = {}
    ): Outcome {
        val app = context.applicationContext
        return if (trigger == Trigger.USER) {
            transfers.runManualTransfer { stillHere -> execute(app, trigger, stillHere) {} }
        } else {
            execute(app, trigger, { false }, onDownloading)
        }
    }

    /** Serialize every writer of the APK, including automatic checks and manual retries. */
    private suspend fun execute(
        app: Context,
        trigger: Trigger,
        manualActive: () -> Boolean,
        onDownloading: suspend (Release) -> Unit
    ): Outcome {
        if (!mutex.tryLock()) return Outcome.Busy
        try {
            if (status.value is UpdateStatus.Preparing) return Outcome.Busy
            if (trigger != Trigger.APP_OPEN) HotUiUpdates.refresh(app, trigger)
            val ready = status.value as? UpdateStatus.Ready
            // An unattended check must never claim a manually requested install.
            if (ready != null && trigger != Trigger.USER && ready.apk.isFile) return Outcome.Busy
            val outcome = try {
                runLocked(app, trigger, ready, manualActive, onDownloading)
            } catch (_: Paused) {
                Outcome.Paused
            } catch (e: CancellationException) {
                status.value = UpdateStatus.Idle
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "update run failed", e)
                Outcome.Failed("업데이트를 진행하지 못했어요. ${failureReason(e)}")
            }
            when (outcome) {
                is Outcome.UpToDate -> status.value = UpdateStatus.Current
                is Outcome.Failed -> status.value = UpdateStatus.Failed(outcome.message)
                Outcome.Publishing -> status.value = UpdateStatus.Publishing
                is Outcome.Ready, is Outcome.Installing -> Unit
                else -> status.value = UpdateStatus.Idle
            }
            return outcome
        } finally {
            mutex.unlock()
        }
    }

    private suspend fun runLocked(
        app: Context,
        trigger: Trigger,
        ready: UpdateStatus.Ready?,
        manualActive: () -> Boolean,
        onDownloading: suspend (Release) -> Unit
    ): Outcome = withContext(Dispatchers.IO) {
        val automatic = trigger != Trigger.USER
        fun checkAllowed() {
            if (automatic && !AutoUpdates.allowed(app, trigger)) throw Paused()
        }
        checkAllowed()
        val cached = ready?.takeIf { it.apk.isFile && !automatic }?.takeIf {
            status.value = UpdateStatus.Verifying(it.release.versionName)
            verify(app, it.apk, it.release) == null
        }
        val prepared = cached ?: run {
            status.value = UpdateStatus.Checking
            val current = currentVersionCode(app)
            val release = fetchLatest(transport, current)
                ?: return@withContext if (lastFetchPublishing) Outcome.Publishing
                else Outcome.Failed("버전을 확인하지 못했어요.\n${lastFetchError.orEmpty()}")
            if (!isNewer(release.versionCode, current)) {
                return@withContext Outcome.UpToDate(current, release.versionCode)
            }
            checkAllowed()
            status.value = UpdateStatus.Downloading(release.versionName)
            onDownloading(release)
            val apk = downloadVerified(app, release, ::checkAllowed)
                ?: return@withContext Outcome.Failed("파일을 받지 못했어요.\n${lastDownloadError.orEmpty()}")
            UpdateStatus.Ready(apk, release, automatic)
        }
        val version = prepared.release.versionName
        // Once the user has opened the app, all unattended installs go through
        // the quiet window, including devices that need system confirmation.
        fun mayInstall() = (!automatic || (!InstallWindow.hasShownUi && canInstallUnattended(app))) &&
            InstallWindow.mayCommit(automatic, manualActive())
        checkAllowed()
        if (mayInstall()) {
            if (!app.packageManager.canRequestPackageInstalls()) {
                if (!automatic && manualActive()) {
                    withContext(Dispatchers.Main.immediate) {
                        if (manualActive() && InstallWindow.mayCommit(false, true)) {
                            runCatching {
                                app.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    android.net.Uri.parse("package:${app.packageName}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                    }
                }
                status.value = prepared.copy(automatic = automatic || ready?.automatic == true)
                return@withContext Outcome.Ready(version)
            }
            status.value = UpdateStatus.Preparing(version)
            if (install(app, prepared.apk, version, automatic) {
                coroutineContext.ensureActive()
                checkAllowed()
                mayInstall()
            }) return@withContext Outcome.Installing(version)
        }
        // A manual transfer that outlived Settings always waits for another tap.
        status.value = prepared.copy(automatic = automatic)
        checkAllowed()
        Outcome.Ready(version)
    }

    /** Revalidate the exact file, preference and editor state after the grace period. */
    internal suspend fun installPending(context: Context, ready: UpdateStatus.Ready) {
        mutex.withLock {
            if (status.value != ready || !ready.automatic || !InstallWindow.mayCommit(true)) return
            val attempt = currentCoroutineContext().job
            val (apk, release) = ready
            val installed = runCatching {
                if (!canInstallUnattended(context)) return
                if (!apk.isFile || !AutoUpdates.read(context).enabled || verify(context, apk, release) != null) {
                    status.compareAndSet(ready, UpdateStatus.Idle)
                    return
                }
                install(context, apk, release.versionName, automatic = true) {
                    attempt.isActive && InstallWindow.mayCommit(true) && status.value == ready &&
                        AutoUpdates.read(context).enabled
                }
            }.onFailure { Log.w(TAG, "deferred install failed", it) }.getOrNull()
            if (installed != false) status.compareAndSet(ready, UpdateStatus.Idle)
        }
    }

    // Keep Ready accessible in the app when a required background confirmation
    // would otherwise disappear into a disabled notification channel.
    private fun canInstallUnattended(context: Context): Boolean {
        if (!context.packageManager.canRequestPackageInstalls()) return false
        if (canInstallSilently(context)) return true
        val notifications = context.getSystemService(android.app.NotificationManager::class.java)
        return notifications != null && notifications.areNotificationsEnabled() &&
            notifications.getNotificationChannel(AppUpdateWorker.UPDATE_CHANNEL_ID)?.importance !=
                android.app.NotificationManager.IMPORTANCE_NONE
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
            if (file.exists()) {
                status.value = UpdateStatus.Verifying(release.versionName)
                if (verify(context, file, release) == null) return@withContext file
            }
            file.delete()
            val guard = {
                coroutineContext.ensureActive()
                checkAllowed()
            }
            if (tryDelta(context, release, file, guard)) return@withContext file
            repeat(3) { attempt ->
                try {
                    val progress = UpdateStatus.Downloading(release.versionName, attempt = attempt + 1)
                    status.value = progress
                    transport.download(release.apkUrl, part, release.sizeBytes, onProgress = { bytes, total ->
                        status.value = progress.copy(bytes = bytes, total = total)
                    }) {
                        coroutineContext.ensureActive()
                        checkAllowed()
                    }
                    status.value = UpdateStatus.Verifying(release.versionName)
                    val problem = verify(context, part, release)
                    if (problem == null && part.renameTo(file)) {
                        lastDownloadError = null
                        return@withContext file
                    }
                    part.delete()
                    lastDownloadError = problem ?: "파일 저장 실패"
                    // A complete but invalid APK won't improve by fetching the same bytes twice more.
                    return@withContext null
                } catch (e: IOException) {
                    Log.w(TAG, "APK download attempt ${attempt + 1} failed", e)
                    lastDownloadError = failureReason(e)
                }
                if (attempt < 2) delay(1_000L * (attempt + 1))
            }
            null
        }

    /** A failed or unavailable delta never blocks a normal signed APK update. */
    private fun tryDelta(context: Context, release: Release, file: File, checkAllowed: () -> Unit): Boolean {
        val delta = release.delta ?: return false
        val base = File(context.applicationInfo.sourceDir)
        if (!context.applicationInfo.splitSourceDirs.isNullOrEmpty()) return false
        val patch = File(file.parentFile, delta.name + ".part")
        val rebuilt = File(file.parentFile, file.name + ".rebuilt")
        try {
            checkAllowed()
            if (ApkDelta.sha256(base, checkAllowed) != delta.baseHash) return false
            val progress = UpdateStatus.Downloading(release.versionName, delta = true)
            transport.download("$RELEASE_URL/${delta.name}", patch, delta.size, onProgress = { bytes, total ->
                status.value = progress.copy(bytes = bytes, total = total)
            }, checkAllowed = checkAllowed)
            status.value = UpdateStatus.Verifying(release.versionName)
            if (ApkDelta.sha256(patch, checkAllowed) != delta.hash) return false
            ApkDelta.apply(base, patch, rebuilt, release.sizeBytes, checkAllowed)
            checkAllowed()
            if (verify(context, rebuilt, release) != null) return false
            return rebuilt.renameTo(file)
        } catch (e: IOException) {
            Log.w(TAG, "Delta unavailable; falling back to complete APK", e)
            return false
        } finally {
            patch.delete()
            transport.validatorFor(patch).delete()
            rebuilt.delete()
        }
    }

    /** Null when [apk] is a complete APK of this app; else what is wrong. */
    private fun verify(context: Context, apk: File, release: Release): String? {
        if (release.sizeBytes > 0 && apk.length() != release.sizeBytes) {
            return "받은 파일 크기가 달라요 (${apk.length()} / ${release.sizeBytes} 바이트)"
        }
        if (release.sha256 != null && ApkDelta.sha256(apk) != release.sha256) {
            return "APK 무결성 검증 실패"
        }
        val flags = android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
        val info = context.packageManager.getPackageArchiveInfo(apk.path, flags)
            ?: return "APK를 읽을 수 없어요 (파일 손상)"
        val installed = context.packageManager.getPackageInfo(context.packageName, flags)
        val expected = installed.signingInfo?.apkContentsSigners?.toSet()
        val actual = info.signingInfo?.apkContentsSigners?.toSet()
        if (expected.isNullOrEmpty() || actual != expected) return "APK 서명이 설치된 앱과 달라요."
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
    private fun install(
        context: Context, apk: File, versionName: String, automatic: Boolean, mayCommit: () -> Boolean
    ): Boolean {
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
        var committed = false
        try {
            installer.openSession(id).use { session ->
                session.openWrite("base.apk", 0, apk.length()).use { out ->
                    apk.inputStream().use { it.copyTo(out, bufferSize = 128 * 1024) }
                    session.fsync(out)
                }
                val intent = Intent(context, UpdateInstallReceiver::class.java)
                    .putExtra(UpdateInstallReceiver.EXTRA_VERSION, versionName)
                    .putExtra(UpdateInstallReceiver.EXTRA_AUTOMATIC, automatic)
                    .putExtra(UpdateInstallReceiver.EXTRA_SESSION, id)
                val flags = android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= 31) android.app.PendingIntent.FLAG_MUTABLE else 0)
                val sender = android.app.PendingIntent.getBroadcast(context, id, intent, flags)
                if (!mayCommit()) return false
                status.value = UpdateStatus.Preparing(versionName, id)
                session.commit(sender.intentSender)
                committed = true
                return true
            }
        } finally {
            if (!committed) {
                installerResponded(id)
                runCatching { installer.abandonSession(id) }
            }
        }
    }
}
