package com.bettertick.recorder

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.workDataOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object BackupScheduler {
    private const val ONCE = "drive-backup"
    private const val PERIODIC = "drive-backup-periodic"
    internal const val MANUAL = "manual"

    private fun constraints(context: Context) = Constraints.Builder()
        .setRequiredNetworkType(
            if (Settings.get(context).wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
        )
        .build()

    /** 네트워크가 되면 바로 백업. 이미 예약돼 있으면 그 뒤에 한 번 더. */
    fun backupNow(context: Context, manual: Boolean = false) {
        val req = OneTimeWorkRequestBuilder<BackupWorker>()
            .setInputData(workDataOf(MANUAL to manual))
            .setConstraints(constraints(context))
            .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(ONCE, ExistingWorkPolicy.APPEND_OR_REPLACE, req)
    }

    /** 놓친 파일을 위해 6시간마다 한 번씩 확인. */
    fun schedulePeriodic(context: Context) {
        val req = PeriodicWorkRequestBuilder<BackupWorker>(6, TimeUnit.HOURS)
            .setConstraints(constraints(context))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    /** 설정(와이파이만 등)이 바뀌면 다시 예약. */
    fun reschedule(context: Context) {
        val settings = Settings.get(context)
        val account = settings.driveAccount
        if (account != null && (settings.autoBackup || settings.driveFirst ||
                RecordingStore.get(context).hasPendingDriveFirst(account))
        ) {
            schedulePeriodic(context)
            backupNow(context)
        } else {
            // Leave any explicit "지금 백업" request alone; the worker re-checks policy.
            WorkManager.getInstance(context).cancelUniqueWork(PERIODIC)
        }
    }
}

/** 아직 안 올라간 녹음 파일을 드라이브 "Daydrift 녹음" 폴더에 올린다. */
class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = uploadLock.withLock { runBackup() }

    private suspend fun runBackup(): Result {
        val ctx = applicationContext
        val settings = Settings.get(ctx)
        val store = RecordingStore.get(ctx)
        val account = settings.driveAccount ?: return Result.success()
        val manual = inputData.getBoolean(BackupScheduler.MANUAL, false)
        val attempted = mutableSetOf<String>()
        fun nextFile(): java.io.File? {
            val current = RecorderState.status.value.currentFile
            return (store.dir.listFiles { f -> f.isFile && f.name.endsWith(".m4a") } ?: emptyArray())
                .asSequence()
                .filter { it.absolutePath != current && it.name !in attempted &&
                    !store.isUploaded(it.name) && it.length() > 0 }
                .mapNotNull { file ->
                    val target = store.driveDestination(file.name)
                    // If destination metadata could not be written, keep the
                    // playable local file but never auto-redirect it elsewhere.
                    if (file.name.endsWith("_df.m4a") && target == null) return@mapNotNull null
                    backupPriority(target, account, manual || settings.autoBackup)?.let { file to it }
                }
                .minWithOrNull(compareBy<Pair<java.io.File, Int>> { it.second }.thenBy { it.first.name })
                ?.first
        }
        if (nextFile() == null) return Result.success()

        var token = try {
            DriveClient.token(ctx, account)
        } catch (e: CancellationException) {
            throw e
        } catch (e: DriveClient.AccountChangedException) {
            return Result.success()
        } catch (e: DriveClient.NeedsSignInException) {
            settings.setLastBackupMessage("드라이브에 다시 연결해 주세요")
            notifyNeedsSignIn(ctx)
            return Result.failure()
        } catch (e: Exception) {
            settings.setLastBackupMessage("백업 실패: ${e.message}")
            return Result.retry()
        }

        var done = 0
        var unverified = 0
        try {
            var folder = try {
                DriveClient.folderId(ctx, token, account)
            } catch (e: DriveClient.HttpException) {
                if (e.code != 401) throw e
                DriveClient.clearToken(ctx, token)
                token = DriveClient.token(ctx, account)
                DriveClient.folderId(ctx, token, account)
            }
            while (!isStopped && settings.driveAccount == account) {
                val file = nextFile() ?: break
                attempted += file.name
                if (!file.exists()) continue
                val result = try {
                    DriveClient.upload(file, folder, token)
                } catch (e: DriveClient.HttpException) {
                    when (e.code) {
                        401 -> {
                            DriveClient.clearToken(ctx, token)
                            token = DriveClient.token(ctx, account)
                            DriveClient.upload(file, folder, token)
                        }
                        404 -> {
                            // 폴더가 지워졌으면 다시 만든다.
                            if (settings.driveAccount != account) return Result.success()
                            settings.driveFolderId = null
                            folder = DriveClient.folderId(ctx, token, account)
                            DriveClient.upload(file, folder, token)
                        }
                        else -> throw e
                    }
                }
                if (isStopped || settings.driveAccount != account) return Result.success()
                val recorded = store.markUploaded(file.name, result.id)
                if (recorded && result.verified && settings.deleteAfterUpload && settings.driveAccount == account &&
                    !BookmarkStore(ctx).has(file.name)
                ) {
                    store.delete(file)
                }
                if (!recorded || !result.verified) unverified++
                done++
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: DriveClient.AccountChangedException) {
            return Result.success()
        } catch (e: DriveClient.NeedsSignInException) {
            settings.setLastBackupMessage("드라이브에 다시 연결해 주세요")
            notifyNeedsSignIn(ctx)
            return Result.failure()
        } catch (e: DriveClient.HttpException) {
            if (settings.driveAccount != account) return Result.success()
            settings.setLastBackupMessage(e.message)
            return if (e.code == 403 && !e.retryable) Result.failure() else Result.retry()
        } catch (e: Exception) {
            if (settings.driveAccount != account) return Result.success()
            settings.setLastBackupMessage("백업이 중단됐어요. 완료되지 않은 녹음은 휴대폰에 남아 있어요.")
            return Result.retry()
        }

        if (settings.driveAccount != account || isStopped) return Result.success()
        val time = SimpleDateFormat("M/d HH:mm", Locale.KOREA).format(Date())
        settings.setLastBackupMessage(
            if (unverified == 0) "$time 백업 완료 · ${done}개 올림"
            else "$time ${done}개 올림 · 확인하지 못한 ${unverified}개 원본은 휴대폰에 보관했어요"
        )
        return Result.success()
    }

    private companion object {
        val uploadLock = Mutex()
    }

    @android.annotation.SuppressLint("MissingPermission")
    private fun notifyNeedsSignIn(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            ctx, 10, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, RecorderApp.CHANNEL_BACKUP)
            .setSmallIcon(R.drawable.ic_mic)
            .setContentTitle("드라이브 백업이 멈췄어요")
            .setContentText("앱을 열어 구글 드라이브에 다시 연결해 주세요")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(ctx).notify(2, n)
    }
}
