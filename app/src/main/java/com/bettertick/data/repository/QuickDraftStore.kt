package com.bettertick.data.repository

import android.util.AtomicFile
import com.bettertick.data.model.QuickTaskDraft
import com.google.gson.Gson
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalTime
import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** One atomic file per draft, outside Android backup. A bad record cannot hide the rest. */
internal class QuickDraftStore(noBackupDir: File, ownerId: String) {
    internal val directory = File(noBackupDir, "quick-drafts/${ownerKey(ownerId)}")
    private val gson = Gson()

    // Settings can stay mounted behind the editor. Signal changes without retaining account data.
    val drafts = changes.map { list() }.flowOn(Dispatchers.IO)

    private fun file(id: String): AtomicFile {
        require(UUID.fromString(id).toString() == id)
        return AtomicFile(File(directory, "$id.json"))
    }

    private fun read(id: String): QuickTaskDraft? = runCatching {
        val draft = gson.fromJson(file(id).readFully().decodeToString(), QuickTaskDraft::class.java)
        check(draft.id == id && draft.revision.isNotBlank())
        LocalDate.parse(draft.recognitionDay)
        draft.initialDate?.let { LocalDate.parse(it) }
        draft.manualDate?.let { LocalDate.parse(it) }
        draft.manualTime?.let { LocalTime.parse(it) }
        draft.takeIf { it.hasInput() }
    }.getOrNull()

    fun list(): List<QuickTaskDraft> = synchronized(changes) {
        directory.list().orEmpty().asSequence()
            .map { it.removeSuffix(".bak") }.filter { it.endsWith(".json") }.distinct()
            .mapNotNull { read(it.removeSuffix(".json")) }.sortedByDescending { it.savedAt }.toList()
    }

    fun save(draft: QuickTaskDraft): QuickTaskDraft = synchronized(changes) {
        require(draft.hasInput())
        check(directory.isDirectory || directory.mkdirs())
        // Never overwrite a newer version, including an unreadable record.
        val id = if (draft.revision.isNotEmpty() && read(draft.id)?.revision == draft.revision)
            draft.id else UUID.randomUUID().toString()
        val saved = draft.copy(id = id, revision = UUID.randomUUID().toString(), savedAt = System.currentTimeMillis())
        val target = file(id)
        val out = target.startWrite()
        try {
            out.write(gson.toJson(saved).encodeToByteArray())
            target.finishWrite(out)
        } catch (e: Exception) {
            target.failWrite(out)
            throw e
        }
        check(read(id) == saved)
        changes.value++
        saved
    }

    fun remove(draft: QuickTaskDraft): Boolean = synchronized(changes) {
        if (read(draft.id)?.revision != draft.revision) return false
        val target = file(draft.id)
        target.delete()
        check(!target.baseFile.exists())
        changes.value++
        true
    }

    private companion object {
        val changes = MutableStateFlow(0L)
        fun ownerKey(ownerId: String): String {
            require(ownerId.isNotBlank())
            val digest = MessageDigest.getInstance("SHA-256").digest(ownerId.encodeToByteArray())
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
        }
    }
}
