package com.bettertick.recorder

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Only names and times in app-private preferences; never sent to Drive. */
internal class BookmarkStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("recording_bookmarks", Context.MODE_PRIVATE)

    fun read(name: String): List<RecordingBookmark> = runCatching {
        val input = JSONArray(prefs.getString(name, "[]"))
        (0 until input.length().coerceAtMost(LIMIT)).mapNotNull { i ->
            val value = input.optJSONObject(i) ?: return@mapNotNull null
            val offset = value.optLong("offset", -1L)
            val time = value.optLong("time", -1L)
            val kind = BookmarkKind.entries.find { it.name == value.optString("kind") }
            if (offset < 0 || time < 0 || kind == null) null else RecordingBookmark(offset, time, kind)
        }
    }.getOrDefault(emptyList())

    fun append(name: String, mark: RecordingBookmark): Boolean = synchronized(lock) {
        val all = read(name)
        if (all.size >= LIMIT) return@synchronized false
        write(name, all + mark)
        true
    }

    fun set(name: String, bookmarks: List<RecordingBookmark>) = synchronized(lock) {
        if (bookmarks.isNotEmpty()) write(name, bookmarks.take(LIMIT))
    }

    fun has(name: String): Boolean = prefs.contains(name)

    fun clear(name: String) = synchronized(lock) { prefs.edit().remove(name).apply() }

    private fun write(name: String, bookmarks: List<RecordingBookmark>) {
        val json = JSONArray()
        bookmarks.forEach {
            json.put(JSONObject().put("offset", it.offsetMs).put("time", it.atMs).put("kind", it.kind.name))
        }
        prefs.edit().putString(name, json.toString()).apply()
    }

    private companion object {
        const val LIMIT = 500
        val lock = Any()
    }
}
