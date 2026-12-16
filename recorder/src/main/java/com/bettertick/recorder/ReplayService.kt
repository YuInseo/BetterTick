package com.bettertick.recorder

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

internal object ReplayState {
    data class Status(
        val active: Boolean = false,
        val listening: Boolean = false,
        val stopping: Boolean = false,
        val saving: Boolean = false,
        val seconds: Int = 30,
        val availableMs: Long = 0,
        val message: String? = null,
        val error: Boolean = false,
    )
    val status = MutableStateFlow(Status())
}

internal val replayIntervals = listOf(15, 30, 60, 120)

class ReplayService : Service() {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var captureWanted = false
    private var buffer: ReplayBuffer? = null
    private var captureFinished = true
    private var destroyed = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val bookmarks by lazy { BookmarkStore(this) }
    private val bookmarkTriggers by lazy { BookmarkTriggers(this, ::addBookmark) }
    private val marks = mutableListOf<ReplayBookmark>()
    private var bookmarkGate = BookmarkGate()
    private var bookmarkJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            START -> arm(intent.getIntExtra(WINDOW, 30))
            SAVE -> if (buffer != null) saveRecent() else stopSelf()
            MARK -> if (buffer != null) addBookmark(BookmarkKind.MANUAL) else stopSelf()
            STOP -> if (buffer != null) stopListening() else stopSelf()
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun arm(requested: Int) {
        if (buffer != null) return
        if (RecorderState.status.value.recording) {
            ReplayState.status.value = ReplayState.Status(message = "일반 녹음을 중지한 뒤 켜 주세요.", error = true)
            stopSelf()
            return
        }
        if (!notificationsVisible(this)) {
            ReplayState.status.value = ReplayState.Status(message = "리플레이 상태와 종료 버튼을 표시하려면 알림을 허용해 주세요.", error = true)
            stopSelf()
            return
        }
        val seconds = requested.takeIf { it in replayIntervals } ?: 30
        ReplayState.status.value = ReplayState.Status(active = true, seconds = seconds)
        try {
            ServiceCompat.startForeground(
                this, ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
        } catch (_: RuntimeException) {
            ReplayState.status.value = ReplayState.Status(
                seconds = seconds, message = "리플레이를 시작하지 못했어요. 마이크 권한을 확인해 주세요.", error = true,
            )
            stopSelf()
            return
        }
        val ring = ReplayBuffer(RATE * seconds)
        buffer = ring
        captureFinished = false
        captureWanted = true
        marks.clear()
        bookmarkGate = BookmarkGate()
        bookmarkJob = scope.launch {
            Settings.get(this@ReplayService).state.collect {
                bookmarkTriggers.apply(it.bookmarkShake, it.bookmarkScreen)
            }
        }
        Thread({ capture(ring) }, "daydrift-replay-capture").start()
    }

    @SuppressLint("MissingPermission")
    private fun capture(ring: ReplayBuffer) {
        var device: AudioRecord? = null
        var wakeLock: PowerManager.WakeLock? = null
        var failure: String? = null
        try {
            if (!captureWanted) return
            wakeLock = getSystemService(PowerManager::class.java).newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK, "Daydrift:replay",
            ).apply { setReferenceCounted(false); acquire() }
            val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            check(min > 0)
            val input = AudioRecord(
                MediaRecorder.AudioSource.MIC, RATE, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT, maxOf(min * 2, RATE * 2),
            )
            device = input
            check(input.state == AudioRecord.STATE_INITIALIZED)
            input.startRecording()
            check(input.recordingState == AudioRecord.RECORDSTATE_RECORDING)
            main.post {
                if (!destroyed && captureWanted && buffer === ring) {
                    ReplayState.status.value = ReplayState.status.value.copy(listening = true)
                    refreshNotification()
                }
            }
            val chunk = ShortArray(800)
            var lastPost = 0L
            while (captureWanted) {
                val n = input.read(chunk, 0, chunk.size, AudioRecord.READ_BLOCKING)
                if (n < 0) error("capture ended")
                if (!captureWanted) break
                if (n == 0) {
                    Thread.sleep(20)
                    continue
                }
                ring.append(chunk, n)
                val now = SystemClock.elapsedRealtime()
                if (now - lastPost >= 200) {
                    lastPost = now
                    val ms = ring.size() * 1000L / RATE
                    main.post {
                        if (!destroyed && captureWanted && buffer === ring) {
                            ReplayState.status.value = ReplayState.status.value.copy(availableMs = ms)
                        }
                    }
                }
            }
            chunk.fill(0)
        } catch (_: Exception) {
            if (captureWanted) failure = "마이크 입력이 끊겨 리플레이가 종료됐어요."
        } finally {
            runCatching { device?.stop() }
            runCatching { device?.release() }
            wakeLock?.let { if (it.isHeld) it.release() }
            ring.clear()
            main.post {
                if (!destroyed && buffer === ring) {
                    captureFinished = true
                    stopBookmarkTriggers()
                    captureWanted = false
                    val s = ReplayState.status.value
                    ReplayState.status.value = s.copy(
                        listening = false, stopping = true, availableMs = 0,
                        message = failure ?: s.message, error = failure != null || s.error,
                    )
                    endIfIdle()
                }
            }
        }
    }

    private fun stopBookmarkTriggers() {
        bookmarkJob?.cancel()
        bookmarkTriggers.close()
    }

    private fun addBookmark(kind: BookmarkKind) {
        val s = ReplayState.status.value
        val ring = buffer ?: return
        if (!s.listening || !captureWanted || ring.size() == 0) return
        if (!bookmarkGate.allow(SystemClock.elapsedRealtime())) return
        val at = ring.frameAt()
        val firstRetained = at - s.seconds * RATE
        marks.removeAll { it.atFrame < firstRetained }
        marks += ReplayBookmark(at - 1, System.currentTimeMillis(), kind)
        // Preserve any save progress feedback already being displayed.
        if (!s.saving) ReplayState.status.value = s.copy(message = "책갈피를 표시했어요. 이 구간을 저장하면 같이 남아요.", error = false)
    }

    private fun saveRecent() {
        val s = ReplayState.status.value
        if (!s.listening || s.stopping || s.saving || !captureWanted) return
        val (endFrame, samples) = buffer?.capture() ?: return
        if (samples.size < RATE / 10) {
            samples.fill(0)
            ReplayState.status.value = s.copy(message = "최근 소리가 쌓인 뒤에 저장할 수 있어요.")
            return
        }
        val capturedAt = Date()
        val selectedMarks = replayBookmarksFor(marks, endFrame, samples.size, RATE)
        ReplayState.status.value = s.copy(saving = true, error = false, message = null)
        refreshNotification()
        // Capture continues during I/O; this immutable snapshot ends at the button press.
        Thread({
            val duration = samples.size * 1000L / RATE
            val ok = try {
                val store = RecordingStore.get(this)
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(capturedAt)
                val name = "replay_${stamp}_${UUID.randomUUID().toString().take(8)}.wav"
                val file = store.newFile(name)
                val partial = File(file.parentFile, "$name.part")
                try {
                    FileOutputStream(partial).use { out ->
                        writeReplayWav(out, samples, RATE)
                        out.fd.sync()
                    }
                    check(!file.exists() && partial.renameTo(file))
                } finally {
                    if (partial.exists()) partial.delete()
                }
                bookmarks.set(file.name, selectedMarks)
                store.refresh()
                true
            } catch (_: Exception) {
                false
            } finally {
                samples.fill(0)
            }
            main.post {
                if (!destroyed) {
                    val current = ReplayState.status.value
                    ReplayState.status.value = current.copy(
                        saving = false,
                        message = if (ok) "직전 ${formatDuration(duration)}을 목록에 저장했어요."
                            else "리플레이 저장에 실패했어요. 저장 공간을 확인해 주세요.",
                        error = !ok,
                    )
                    if (captureFinished) endIfIdle() else refreshNotification()
                }
            }
        }, "daydrift-replay-save").start()
    }

    private fun stopListening() {
        captureWanted = false
        stopBookmarkTriggers()
        ReplayState.status.value = ReplayState.status.value.copy(listening = false, stopping = true)
        if (captureFinished) endIfIdle() else refreshNotification()
    }

    private fun endIfIdle() {
        val s = ReplayState.status.value
        if (!captureFinished || s.saving) {
            refreshNotification()
            return
        }
        buffer = null
        marks.clear()
        ReplayState.status.value = s.copy(active = false, listening = false, stopping = false, availableMs = 0)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
        if (!Updater.isForeground) Updater.onAppBackground(this)
    }

    @SuppressLint("MissingPermission")
    private fun refreshNotification() {
        if (notificationsVisible(this)) NotificationManagerCompat.from(this).notify(ID, notification())
    }

    private fun notification(): Notification {
        val s = ReplayState.status.value
        val open = PendingIntent.getActivity(
            this, ID, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val builder = NotificationCompat.Builder(this, RecorderApp.CHANNEL_REPLAY)
            .setSmallIcon(R.drawable.ic_mic)
            .setContentTitle("리플레이 녹음")
            .setContentText(when {
                s.saving -> "선택한 리플레이 저장 중"
                s.stopping -> "마이크 종료 중"
                else -> "마이크 사용 중 · 버튼을 누른 구간만 저장"
            })
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (s.listening && !s.saving) builder.addAction(0, "직전 ${s.seconds}초 저장", action(SAVE, 21))
        if (s.listening) builder.addAction(0, "책갈피", action(MARK, 23))
        if (!s.stopping) builder.addAction(0, "끄기", action(STOP, 22))
        return builder.build()
    }

    private fun action(command: String, req: Int): PendingIntent = PendingIntent.getService(
        this, req, Intent(this, ReplayService::class.java).setAction(command),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    override fun onDestroy() {
        destroyed = true
        stopBookmarkTriggers()
        scope.cancel()
        marks.clear()
        captureWanted = false
        buffer?.clear()
        buffer = null
        val s = ReplayState.status.value
        if (s.active) ReplayState.status.value = s.copy(active = false, listening = false, stopping = false, saving = false, availableMs = 0)
        super.onDestroy()
    }

    companion object {
        private const val RATE = 16_000
        private const val ID = 14
        const val START = "replay.start"
        const val SAVE = "replay.save"
        const val MARK = "replay.mark"
        const val STOP = "replay.stop"
        private const val WINDOW = "window"

        fun notificationsVisible(context: Context): Boolean {
            val manager = context.getSystemService(NotificationManager::class.java)
            return NotificationManagerCompat.from(context).areNotificationsEnabled() &&
                manager?.getNotificationChannel(RecorderApp.CHANNEL_REPLAY)?.importance != NotificationManager.IMPORTANCE_NONE
        }

        fun send(context: Context, command: String, seconds: Int = 30) {
            val i = Intent(context, ReplayService::class.java).setAction(command).putExtra(WINDOW, seconds)
            if (command == START) ContextCompat.startForegroundService(context, i)
            else context.startService(i)
        }
    }
}
