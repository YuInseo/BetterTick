package com.bettertick.ui.screens.calendar.photos

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.security.MessageDigest
import java.util.Base64
import java.util.Locale

/**
 * Calendar and account screens have separate ViewModels. Keep the last complete
 * measurement in their shared preferences, scoped to both signed-in accounts.
 * All state transitions run on the main thread, including invalidation on writes.
 */
internal class DriveStorageCache(
    private val prefs: SharedPreferences,
    album: String,
    account: String,
    private val now: () -> Long = System::currentTimeMillis
) {
    private val key: String
    init {
        val normalized = account.trim().lowercase(Locale.ROOT)
        require(normalized.isNotEmpty())
        val digest = MessageDigest.getInstance("SHA-256").digest("$album:$normalized".toByteArray())
        key = "usage-v1:" + Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    private val generation get() = prefs.getLong("$key/version", 0L)
    private var reading = generation
    var storage by mutableStateOf(read())
        private set

    // Read before authorization, including on resume of a retained account screen.
    fun beginRefresh(force: Boolean): Boolean {
        reading = generation
        storage = read()
        val age = now() - prefs.getLong("$key/time", 0L)
        return force || storage == null || age !in 0L until 10 * 60_000L
    }

    private fun read(): DriveStorage? {
        fun amount(field: String) = prefs.getLong("$key/$field", -1L).takeIf { it >= 0L }
        if (amount("time") == null) return null
        val used = amount("used") ?: return null
        val bytes = amount("bytes") ?: return null
        val count = amount("count")?.takeIf { it <= Int.MAX_VALUE } ?: return null
        val trash = amount("trash")?.takeIf { it <= bytes } ?: return null
        return DriveStorage(used, amount("limit"), amount("drive"), DaydriftUsage(bytes, count.toInt(), trash))
    }

    // Only a cold load shows a partial result. Keep totals and album usage from
    // the same snapshot until all pages of a refresh have been counted.
    fun showTotal(quota: DriveStorage) {
        if (reading == generation && storage == null) storage = quota
    }

    fun complete(quota: DriveStorage, usage: DaydriftUsage) {
        if (reading != generation) {
            storage = read()
            return
        }
        prefs.edit()
            .putLong("$key/time", now())
            .putLong("$key/used", quota.used)
            .putLong("$key/limit", quota.limit ?: -1L)
            .putLong("$key/drive", quota.driveUsed ?: -1L)
            .putLong("$key/bytes", usage.bytes)
            .putLong("$key/count", usage.activePhotos.toLong())
            .putLong("$key/trash", usage.trashBytes)
            .putLong("$key/version", generation + 1)
            .apply()
        storage = quota.copy(daydrift = usage)
    }

    // Ignore a late response if the calendar changed while the request was in flight.
    fun invalidate() {
        val edit = prefs.edit().putLong("$key/version", generation + 1)
        for (field in listOf("time", "used", "limit", "drive", "bytes", "count", "trash")) {
            edit.remove("$key/$field")
        }
        edit.apply()
        storage = null
    }

    fun reconcile(photoCount: Int) {
        val known = read()?.daydrift ?: return
        if (known.activePhotos != photoCount) invalidate()
    }
}
