package com.bettertick.update

import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test

class InstallWindowTest {
    private val ready = UpdateStatus.Ready(
        File("fixture.apk"), AppUpdater.Release(42, "0.0.42", "https://example.org/test.apk", "test.apk", 300),
        automatic = true
    )

    @Test fun repeatedForegroundChecksShareTheSameQuarterHourAcrossRecreations() {
        val clock = ForegroundUpdateSchedule()
        assertTrue(clock.claim(0))
        assertFalse(clock.claim(0))
        assertFalse(clock.claim(899_999))
        assertTrue(clock.claim(900_000))
        assertFalse(clock.claim(900_500))
        assertTrue(clock.claim(1_800_000))
    }

    @Test fun manualInstallRequiresAnAttachedVisibleCallerAndNoEditor() {
        val window = InstallGuard()
        assertTrue(window.mayCommit(automatic = true))
        assertFalse(window.hasShownUi)
        assertFalse(window.mayCommit(automatic = false, manualActive = true))
        window.foreground = true
        assertTrue(window.hasShownUi)
        assertFalse(window.mayCommit(automatic = true))
        assertFalse(window.mayCommit(automatic = false, manualActive = false))
        assertTrue(window.mayCommit(automatic = false, manualActive = true))
        window.enterEditor()
        assertFalse(window.mayCommit(automatic = false, manualActive = true))
        window.foreground = false
        assertTrue(window.hasShownUi)
        assertFalse(window.mayCommit(automatic = true))
    }

    @Test fun closingOneOfTwoEditorsWhileLockedDoesNotAllowInstallation() {
        val window = InstallGuard()
        window.foreground = true
        window.enterEditor()
        window.enterEditor()
        window.foreground = false
        window.leaveEditor()
        assertEquals(1, window.editors.value)
        assertFalse(window.mayCommit(automatic = true))
        window.leaveEditor()
        assertEquals(0, window.editors.value)
        assertTrue(window.mayCommit(automatic = true))
    }

    @Test fun returningOrDisablingUpdatesCancelsTheWaitAndManualFilesAreNeverClaimed() = runBlocking {
        val window = InstallGuard()
        val status = MutableStateFlow<UpdateStatus>(ready)
        class Timer {
            val end = CompletableDeferred<Unit>()
            val stopped = CompletableDeferred<Unit>()
        }
        val waits = Channel<Timer>(Channel.UNLIMITED)
        val installed = Channel<UpdateStatus.Ready>(Channel.UNLIMITED)
        val monitor = launch {
            window.monitor(status, waitForQuiet = {
                val timer = Timer()
                waits.send(timer)
                try { timer.end.await() } finally { timer.stopped.complete(Unit) }
            }) { installed.send(it) }
        }
        try {
            withTimeout(5_000) {
                val first = waits.receive()
                window.foreground = true
                first.stopped.await()
                window.foreground = false
                val second = waits.receive()
                status.value = UpdateStatus.Idle
                second.stopped.await()
                status.value = ready
                val third = waits.receive()
                status.value = ready.copy(automatic = false)
                third.stopped.await()
                status.value = ready
                val fourth = waits.receive()
                window.enterEditor()
                fourth.stopped.await()
                assertTrue(installed.tryReceive().isFailure)
                window.leaveEditor()
                waits.receive().end.complete(Unit)
                assertEquals(ready, installed.receive())
                assertTrue(installed.tryReceive().isFailure)
            }
        } finally {
            monitor.cancelAndJoin()
        }
    }
}
