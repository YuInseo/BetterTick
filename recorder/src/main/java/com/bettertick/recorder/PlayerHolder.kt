package com.bettertick.recorder

import android.media.MediaPlayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

/** Owned on the UI thread by RecorderScreen, not by a recyclable list row. */
internal class PlayerHolder {
    var state by mutableStateOf(PlaybackUiState())
        private set
    private var mp: MediaPlayer? = null
    private val seeks = PlaybackSeekQueue()

    fun toggle(file: File) {
        if (state.fileName == file.name) setPlaying(!state.isPlaying)
        else playAt(file, 0)
    }

    /** Bookmarks start playback at their offset, including when the item was paused. */
    fun playAt(file: File, offsetMs: Long) {
        if (state.fileName == file.name) {
            seek(file, offsetMs)
            if (state.fileName == file.name) setPlaying(true)
            return
        }
        stop()
        val p = MediaPlayer()
        try {
            p.setDataSource(file.absolutePath)
            p.setOnCompletionListener { if (mp === p) stop() }
            p.setOnErrorListener { _, _, _ ->
                if (mp === p) stop()
                true
            }
            p.setOnSeekCompleteListener { player ->
                if (mp === player) onSeekComplete(player)
            }
            p.prepare()
            mp = p
            state = PlaybackUiState(
                fileName = file.name,
                durationMs = p.duration.toLong().coerceAtLeast(0L),
                isPlaying = true,
            )
            if (offsetMs > 0L && state.durationMs > 0L) seek(file, offsetMs)
            else p.start()
        } catch (_: Exception) {
            if (mp === p) stop() else runCatching { p.release() }
        }
    }

    fun seek(file: File, offsetMs: Long) {
        val p = mp ?: return
        if (state.fileName != file.name || state.durationMs <= 0L) return
        val target = clampPlaybackOffset(offsetMs, state.durationMs)
        state = state.copy(positionMs = target)
        if (seeks.request(target)) {
            runCatching { p.seekTo(target, MediaPlayer.SEEK_CLOSEST) }.onFailure { stop() }
        }
    }

    private fun onSeekComplete(p: MediaPlayer) {
        if (mp !== p || seeks.pending == null) return
        val next = seeks.complete()
        if (next != null) {
            runCatching { p.seekTo(next, MediaPlayer.SEEK_CLOSEST) }.onFailure { stop() }
            return
        }
        runCatching {
            if (state.isPlaying && !p.isPlaying) p.start()
            refreshPosition()
        }.onFailure { stop() }
    }

    private fun setPlaying(wanted: Boolean) {
        val p = mp ?: return
        state = state.copy(isPlaying = wanted)
        runCatching {
            if (wanted) {
                if (seeks.pending == null && !p.isPlaying) p.start()
            } else {
                if (p.isPlaying) p.pause()
            }
            refreshPosition()
        }.onFailure { stop() }
    }

    fun refreshPosition() {
        val p = mp ?: return
        // Keep the intended thumb position until Android acknowledges the seek.
        if (seeks.pending != null) return
        runCatching {
            val duration = p.duration.toLong().coerceAtLeast(0L)
            val position = p.currentPosition.toLong().coerceIn(0L, duration)
            state = state.copy(durationMs = duration, positionMs = position)
        }.onFailure { stop() }
    }

    fun stop() {
        val previous = mp
        mp = null
        seeks.clear()
        state = PlaybackUiState()
        previous?.let { runCatching { it.stop() }; runCatching { it.release() } }
    }
}
