package com.bettertick.update

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Editors outlive Activity.onStop, e.g. while the photo picker covers a task.
 * Track the lifetime of each editor, including nested dialogs, without retaining
 * activities, text or any reference to the document.
 */
internal class InstallGuard {
    private val active = MutableStateFlow(0)
    val editors = active.asStateFlow()
    private val visible = MutableStateFlow(false)
    var foreground: Boolean
        get() = visible.value
        set(value) {
            if (value) hasShownUi = true
            visible.value = value
        }

    // A cold background worker should finish the install before returning to WorkManager.
    @Volatile var hasShownUi = false
        private set

    fun enterEditor() = active.update { it + 1 }
    fun leaveEditor() = active.update { it - 1 }

    fun mayCommit(automatic: Boolean, manualActive: Boolean = false): Boolean =
        active.value == 0 && if (automatic) !foreground else foreground && manualActive

    // A brief app switch, another editor, or disabling auto updates cancels the countdown.
    suspend fun monitor(
        status: StateFlow<UpdateStatus>,
        waitForQuiet: suspend () -> Unit = { delay(10_000L) },
        install: suspend (UpdateStatus.Ready) -> Unit
    ) {
        val ready = status.map { (it as? UpdateStatus.Ready)?.takeIf { r -> r.automatic } }
            .distinctUntilChanged()
        combine(ready, visible, editors) { release, shown, count ->
            release?.takeIf { !shown && count == 0 }
        }.distinctUntilChanged().collectLatest { pending ->
            if (pending != null) {
                waitForQuiet()
                if (status.value == pending && mayCommit(automatic = true)) install(pending)
            }
        }
    }
}

internal val InstallWindow = InstallGuard()

@Composable
internal fun ProtectEditFromUpdate() {
    DisposableEffect(Unit) {
        InstallWindow.enterEditor()
        onDispose { InstallWindow.leaveEditor() }
    }
}

/** Use uptime so changing the device's date or rotating a screen cannot defeat the interval. */
internal class ForegroundUpdateSchedule {
    private var lastCheck: Long? = null

    fun claim(elapsedMillis: Long): Boolean {
        val last = lastCheck
        if (last != null && elapsedMillis - last < INTERVAL_MS) return false
        lastCheck = elapsedMillis
        return true
    }

    companion object { const val INTERVAL_MS = 15 * 60 * 1000L }
}
