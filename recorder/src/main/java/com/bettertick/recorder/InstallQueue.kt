package com.bettertick.recorder

import java.io.File

enum class UpdateTrigger { APP_OPEN, USER }

internal class PendingInstall(val apk: File, val versionName: String, trigger: UpdateTrigger, silent: Boolean) {
    val backgroundOnly = trigger == UpdateTrigger.APP_OPEN && silent

    fun allowed(
        recorder: RecorderState.Status,
        replay: ReplayState.Status,
        restoringRecording: Boolean,
        foreground: Boolean,
    ): Boolean = !recorder.blocksInstallation && !restoringRecording &&
        !replay.active && !replay.stopping && !replay.saving && !(backgroundOnly && foreground)
}

/** All queue operations and commit run on Main, alongside both services' state transitions. */
internal class InstallQueue {
    private var pending: PendingInstall? = null
    var saveFailures = 0L
        private set

    fun enqueue(update: PendingInstall) {
        // An automatic check for the same APK must preserve an earlier manual request.
        val previous = pending
        pending = if (previous?.apk == update.apk && !previous.backgroundOnly) previous else update
    }

    fun saveFailed() {
        saveFailures++
        pending = null
    }

    suspend fun installIfReady(
        allowed: (PendingInstall) -> Boolean,
        prepare: suspend (PendingInstall) -> PreparedInstall,
    ): Boolean {
        val update = pending ?: return false
        if (!allowed(update)) return false
        prepare(update).use { session ->
            // APK staging uses I/O. A capture, save failure or foreground change may have intervened.
            if (pending !== update || !allowed(update)) return false
            session.commit()
            pending = null
            return true
        }
    }

    interface PreparedInstall : AutoCloseable {
        fun commit()
    }
}
