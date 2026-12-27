package com.bettertick.update

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Base64

/** Data-only, versioned UI resources; never load code, APKs, HTML or scripts from a hot pack. */
internal object HotUiUpdates {
    private const val URL = "https://github.com/YuInseo/BetterTick/releases/download/latest-ui"
    const val INTERVAL_MS = 60_000L
    private const val LIMIT = 256 * 1024
    private val mutex = Mutex()
    private val transport = UpdateTransport()
    private var lastCheck: Long? = null

    internal data class Pack(
        val revision: Long = 0,
        val corners: List<Int> = listOf(10, 14, 20, 26, 32),
        val headerRadius: Int = 20,
        val stickerWidth: Int = 64,
        val stickerHeight: Int = 32,
        val stickers: Map<String, Bitmap> = emptyMap()
    )
    var current by mutableStateOf(Pack())
        private set

    /** The Compose snapshot changes without replacing the Activity or navigation tree. */
    internal fun applyPack(pack: Pack) { current = pack }

    private fun prefs(context: Context) = context.getSharedPreferences("daydrift_hot_ui_v1", Context.MODE_PRIVATE)

    fun init(context: Context) {
        val p = prefs(context)
        val raw = p.getString("pack", null) ?: return
        runCatching { parse(raw, p.getLong("revision", 0)) }
            .onSuccess { applyPack(it) }
            .onFailure { Log.w("HotUi", "Cached UI pack rejected", it) }
    }

    internal fun parse(raw: String, revision: Long): Pack {
        require(raw.toByteArray(Charsets.UTF_8).size <= LIMIT && revision > 0)
        val json = JSONObject(raw)
        require(json.getInt("schema") == 1)
        val corners = json.getJSONArray("cozyCorners")
        require(corners.length() == 5)
        val sizes = List(5) { corners.getInt(it) }
        require(sizes.all { it in 0..40 } && sizes.zipWithNext().all { (a, b) -> a <= b })
        val radius = json.getInt("headerRadius").also { require(it in 0..40) }
        val width = json.getInt("stickerWidth").also { require(it in 32..64) }
        val height = json.getInt("stickerHeight").also { require(it in 16..40) }
        val stickers = mutableMapOf<String, Bitmap>()
        val images = json.optJSONObject("stickers") ?: JSONObject()
        for (key in images.keys()) {
            require(key in setOf("peach", "lavender", "sage", "ocean", "maple"))
            val bytes = Base64.getDecoder().decode(images.getString(key))
            require(bytes.size in 8..96 * 1024)
            require(bytes.copyOfRange(0, 8).contentEquals(byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)))
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            require(options.outWidth in 1..512 && options.outHeight in 1..512)
            stickers[key] = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
        }
        return Pack(revision, sizes, radius, width, height, stickers)
    }

    suspend fun refresh(context: Context, trigger: AppUpdater.Trigger): Unit = withContext(Dispatchers.IO) {
        if (!AutoUpdates.allowed(context, trigger) || !mutex.tryLock()) return@withContext
        try {
            val now = SystemClock.elapsedRealtime()
            if (trigger != AppUpdater.Trigger.USER && lastCheck?.let { now - it < INTERVAL_MS } == true)
                return@withContext
            lastCheck = now
            val manifest = JSONObject(transport.text("$URL/hot-ui-version.json", maxBytes = 4096))
            if (manifest.getInt("schema") != 1) return@withContext
            val revision = manifest.getLong("revision")
            val p = prefs(context)
            if (revision <= p.getLong("revision", 0)) return@withContext
            val hash = manifest.getString("sha256")
            require(ApkDelta.validHash(hash))
            val raw = transport.text("$URL/hot-ui.json", maxBytes = LIMIT)
            val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it.toInt() and 0xff) }
            require(digest == hash)
            val pack = parse(raw, revision)
            if (!AutoUpdates.allowed(context, trigger)) return@withContext
            // Only publish the in-memory state after durable and atomic cache commit.
            if (p.edit().putString("pack", raw).putLong("revision", revision).commit()) {
                withContext(NonCancellable + Dispatchers.Main.immediate) { applyPack(pack) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("HotUi", "Keeping previous UI pack", e)
        } finally {
            mutex.unlock()
        }
    }
}
