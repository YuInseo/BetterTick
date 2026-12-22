package com.bettertick.recorder

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class InstallQueueTest {
    private val queue = InstallQueue()
    private var recorder = RecorderState.Status()
    private var replay = ReplayState.Status()
    private var foreground = true
    private var restoring = false
    private var prepared = 0
    private var committed = 0
    private var closed = 0

    private fun request(trigger: UpdateTrigger, silent: Boolean = true) {
        queue.enqueue(PendingInstall(File("update.apk"), "2", trigger, silent))
    }

    private fun retry(duringStaging: () -> Unit = {}): Boolean = runBlocking {
        queue.installIfReady(
            allowed = { it.allowed(recorder, replay, restoring, foreground) },
            prepare = {
                prepared++
                duringStaging()
                object : InstallQueue.PreparedInstall {
                    override fun commit() { committed++ }
                    override fun close() { closed++ }
                }
            },
        )
    }

    @Test fun automaticSplitKeepsSessionProtectedUntilFinalFileIsSaved() {
        foreground = false
        recorder = RecorderState.Status(recording = true, currentFile = "one.m4a.part", segmentIndex = 1)
        request(UpdateTrigger.APP_OPEN)
        assertFalse(retry())
        // First file finalized; RecordingService.rotateSegment has not opened the second yet.
        recorder = recorder.copy(currentFile = null, runningSince = null)
        assertFalse(retry())
        recorder = recorder.copy(currentFile = "two.m4a.part", segmentIndex = 2)
        assertFalse(retry())
        assertEquals(0, prepared)
        recorder = RecorderState.Status()
        assertTrue(retry())
        assertFalse(retry())
        assertEquals(1, committed)
    }

    @Test fun manualRequestSurvivesPauseBackgroundAndResumeThenInstallsInForeground() {
        recorder = RecorderState.Status(recording = true)
        request(UpdateTrigger.USER)
        assertFalse(retry())
        foreground = false
        recorder = recorder.copy(paused = true)
        assertFalse(retry())
        foreground = true
        recorder = recorder.copy(paused = false)
        assertFalse(retry())
        request(UpdateTrigger.APP_OPEN)
        recorder = RecorderState.Status()
        assertTrue(retry())
        assertEquals(1, committed)
    }

    @Test fun manualRequestWaitsForReplayCaptureAndOutstandingSave() {
        request(UpdateTrigger.USER)
        replay = ReplayState.Status(active = true, listening = true)
        assertFalse(retry())
        replay = replay.copy(listening = false, stopping = true, saving = true)
        assertFalse(retry())
        replay = ReplayState.Status(saving = true)
        assertFalse(retry())
        replay = ReplayState.Status()
        assertTrue(retry())
    }

    @Test fun automaticSilentInstallStillWaitsForBackgroundAfterStop() {
        request(UpdateTrigger.APP_OPEN)
        recorder = RecorderState.Status(recording = true)
        assertFalse(retry())
        recorder = RecorderState.Status()
        assertFalse(retry())
        foreground = false
        assertTrue(retry())
    }

    @Test fun manualAndInteractiveAutomaticInstallCanStartWhileIdleInForeground() {
        request(UpdateTrigger.USER)
        assertTrue(retry())
        request(UpdateTrigger.APP_OPEN, silent = false)
        assertTrue(retry())
    }

    @Test fun captureStartingWhileCopyingApkAbandonsSessionAndRetriesOnce() {
        request(UpdateTrigger.USER)
        assertFalse(retry { recorder = RecorderState.Status(recording = true) })
        assertEquals(1, closed)
        assertEquals(0, committed)
        recorder = RecorderState.Status()
        assertTrue(retry())
        assertFalse(retry())
        assertEquals(1, committed)
    }

    @Test fun failedSaveCancelsStagedUpdateEvenAfterServiceReturnsIdle() {
        request(UpdateTrigger.USER)
        assertFalse(retry { queue.saveFailed() })
        assertEquals(1L, queue.saveFailures)
        assertFalse(retry())
        assertEquals(0, committed)
    }

    @Test fun stickyRecordingRestartAndPausedStateBothBlockInstallation() {
        request(UpdateTrigger.USER)
        restoring = true
        assertFalse(retry())
        restoring = false
        recorder = RecorderState.Status(paused = true)
        assertFalse(retry())
        assertEquals(0, prepared)
    }
}
