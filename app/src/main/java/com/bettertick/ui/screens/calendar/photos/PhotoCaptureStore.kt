package com.bettertick.ui.screens.calendar.photos

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.LocalDateTime
import java.util.Base64
import java.util.Locale
import java.util.Properties

/** Per Drive account and Daydrift album, in noBackupFilesDir. Only the local minute
 * and coarse area name survive. A cache failure must never retry a successful upload. */
internal class PhotoCaptureStore(noBackup: File, album: String, account: String) {
    private val file: File

    init {
        require(album.isNotBlank() && account.isNotBlank())
        val input = "$album/${account.trim().lowercase(Locale.ROOT)}".encodeToByteArray()
        val key = Base64.getUrlEncoder().withoutPadding().encodeToString(
            MessageDigest.getInstance("SHA-256").digest(input))
        file = File(noBackup, "photo-details/$key.properties")
    }

    private fun read() = Properties().apply {
        if (file.exists()) file.inputStream().buffered().use { load(it) }
    }

    fun restore(photos: List<CalendarPhoto>): List<CalendarPhoto> = synchronized(lock) {
        if (photos.isEmpty()) return photos
        val saved = runCatching { read() }.getOrNull() ?: return photos
        if (saved.isEmpty) return photos
        photos.map { photo ->
            val row = saved.getProperty(photo.id) ?: return@map photo
            val time = row.substringBefore('|').takeIf { it.isNotEmpty() }?.let {
                runCatching { LocalDateTime.parse(it) }.getOrNull()
            } ?: photo.capture?.takenAt
            val area = row.substringAfter('|', "").takeIf { it.endsWith(" 부근") && it.length < 30 }
                ?: photo.capture?.area
            if (time == null && area == null) photo else photo.copy(capture = PhotoCapture(time, area))
        }
    }

    /** Null removes only a confirmed deletion, never on a partial list response. */
    fun update(id: String, capture: PhotoCapture?): Boolean = synchronized(lock) {
        runCatching {
            val saved = read()
            if (capture == null) {
                if (saved.remove(id) == null) return true
            } else saved.setProperty(id, "${capture.takenAt ?: ""}|${capture.area.orEmpty()}")
            val dir = requireNotNull(file.parentFile)
            check(dir.isDirectory || dir.mkdirs())
            val temp = File.createTempFile("capture-", ".tmp", dir)
            try {
                FileOutputStream(temp).use {
                    saved.store(it, null)
                    it.fd.sync()
                }
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } finally {
                temp.delete()
            }
        }.isSuccess
    }

    private companion object { val lock = Any() }
}
