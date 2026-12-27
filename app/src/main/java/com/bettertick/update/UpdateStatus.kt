package com.bettertick.update

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import java.io.File
import java.util.concurrent.atomic.AtomicReference

/** The settings screen observes the same transfer as the worker and app-open check. */
internal sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data object Current : UpdateStatus
    data object Publishing : UpdateStatus
    data class Failed(val reason: String) : UpdateStatus
    data class Downloading(
        val version: String,
        val bytes: Long = 0,
        val total: Long = 0,
        val attempt: Int = 1,
        val delta: Boolean = false
    ) : UpdateStatus {
        val percent: Int? get() = when {
            total <= 0 -> null
            bytes == total -> 100
            else -> (bytes.toDouble() * 100 / total).toInt().coerceIn(0, 99)
        }
    }
    data class Verifying(val version: String) : UpdateStatus
    data class Preparing(val version: String, val sessionId: Int? = null) : UpdateStatus
    data class Ready(val apk: File, val release: AppUpdater.Release, val automatic: Boolean) : UpdateStatus
}

/** Leaving Settings detaches the install request, not the transfer. Never hold an Activity here. */
internal suspend fun <T> CoroutineScope.runManualTransfer(block: suspend (stillHere: () -> Boolean) -> T): T {
    val caller = AtomicReference(currentCoroutineContext().job)
    return try {
        async { block { caller.get()?.isActive == true } }.await()
    } finally {
        caller.set(null)
    }
}
