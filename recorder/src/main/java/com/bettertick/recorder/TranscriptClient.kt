package com.bettertick.recorder

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import java.util.Locale

private const val MAX_AUDIO_BYTES = 256L * 1024 * 1024
private const val MAX_RESPONSE = 1_500_000

internal class TranscriptConfig private constructor(val server: String, val pairing: String, val automatic: Boolean) {
    companion object {
        fun create(server: String, pairing: String, automatic: Boolean): TranscriptConfig? {
            val url = runCatching { URI(server.trim()) }.getOrNull() ?: return null
            if (!url.scheme.equals("https", true) || url.host.isNullOrBlank() ||
                url.userInfo != null || url.rawQuery != null || url.rawFragment != null ||
                !(url.path.isNullOrEmpty() || url.path == "/")
            ) return null
            val token = pairing.trim()
            if (!token.matches(Regex("[A-Za-z0-9_-]{32,128}"))) return null
            return TranscriptConfig(url.toString().trimEnd('/'), token, automatic)
        }
    }
}

internal class TranscriptSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("transcript_relay", Context.MODE_PRIVATE)

    fun read() = TranscriptConfig.create(
        prefs.getString("server", "").orEmpty(),
        prefs.getString("pairing", "").orEmpty(),
        prefs.getBoolean("automatic", false),
    )
    fun save(config: TranscriptConfig) = prefs.edit().putString("server", config.server)
        .putString("pairing", config.pairing).putBoolean("automatic", config.automatic).apply()

    fun clear() = prefs.edit().clear().apply()
}

internal class TranscriptClient(context: Context) {
    private val folder = File(context.applicationContext.filesDir, "transcripts")
    private fun cache(file: File) = AtomicFile(File(folder, "${file.name}.json"))

    suspend fun load(file: File): List<TranscriptLine>? = withContext(Dispatchers.IO) {
        runCatching {
            val json = JSONObject(cache(file).openRead().use { readBounded(it) })
            if (json.optLong("bytes") != file.length() || json.optLong("modified") != file.lastModified()) null
            else parse(json.getJSONObject("transcript"))
        }.getOrNull()
    }

    suspend fun generate(file: File, config: TranscriptConfig, retry: Boolean, progress: (String) -> Unit): List<TranscriptLine> {
        val response = withContext(Dispatchers.IO) {
            val length = file.length()
            val modified = file.lastModified()
            if (length !in 1..MAX_AUDIO_BYTES) throw IOException("이 녹음 파일은 자막 서빙 한도(256MB)를 넘었거나 없어졌어요.")
            val key = keyFor(file)
            var result = request(config, key, null)
            if (result == null || (retry && result.optString("state") == "failed")) {
                withContext(Dispatchers.Main) { progress("녹음 전송 중…") }
                result = request(config, key, file) ?: throw IOException("자막 서버에서 작업을 시작하지 못했어요.")
            }
            for (attempt in 0..300) {
                when (result?.optString("state")) {
                    "ready" -> {
                        val current = checkNotNull(result)
                        val lines = parse(current)
                        currentCoroutineContext().ensureActive()
                        if (file.length() != length || file.lastModified() != modified) throw IOException("녹음 파일이 바뀌었어요.")
                        if (!folder.isDirectory && !folder.mkdirs()) throw IOException("자막을 저장할 수 없어요.")
                        val saved = cache(file)
                        val output = saved.startWrite()
                        try {
                            val json = JSONObject().put("bytes", length).put("modified", modified).put("transcript", current)
                            output.write(json.toString().toByteArray(Charsets.UTF_8))
                            saved.finishWrite(output)
                        } catch (e: Exception) {
                            saved.failWrite(output)
                            throw e
                        }
                        return@withContext lines
                    }
                    "failed" -> throw IOException("자막 변환에 실패했어요. 서버 상태나 녹음 길이를 확인해 주세요.")
                    "running" -> {
                        withContext(Dispatchers.Main) { progress("음성을 자막으로 바꾸는 중…") }
                        delay(3_000)
                        result = request(config, key, null)
                    }
                    else -> throw IOException("서버에서 자막 작업을 찾지 못했어요.")
                }
            }
            throw IOException("변환에 시간이 걸려요. 같은 녹음을 다시 열면 이어서 확인해요.")
        }
        return response
    }

    private suspend fun keyFor(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(Locale.ROOT, it.toInt() and 0xff) }
    }

    private suspend fun request(config: TranscriptConfig, key: String, upload: File?): JSONObject? {
        val conn = URI("${config.server}/v1/transcripts/$key").toURL().openConnection() as HttpURLConnection
        try {
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 15_000
            conn.readTimeout = 45_000
            conn.setRequestProperty("Authorization", "Bearer ${config.pairing}")
            conn.setRequestProperty("Accept", "application/json")
            conn.useCaches = false
            if (upload != null) {
                conn.requestMethod = "POST"
                conn.setFixedLengthStreamingMode(upload.length())
                conn.setRequestProperty("Content-Type", "audio/mp4")
                conn.doOutput = true
                upload.inputStream().use { input ->
                    conn.outputStream.use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                        }
                    }
                }
            }
            val status = conn.responseCode
            if (status == 404 && upload == null) return null
            if (status == 401 || status == 403) throw IOException("자막 서버 연결 코드를 확인해 주세요.")
            if (status == 413) throw IOException("녹음 파일이 자막 서버의 용량 한도를 넘었어요.")
            if (status == 429) {
                val reason = conn.errorStream?.use { input ->
                    runCatching { JSONObject(readBounded(input)).optString("state") }.getOrNull()
                }
                throw IOException(if (reason == "daily_limit") "자막 서버의 하루 작업 한도에 도달했어요."
                    else "서버에서 다른 녹음을 처리 중이에요. 잠시 후 다시 눌러 주세요.")
            }
            if (status !in 200..299) throw IOException("자막 서버에 연결하지 못했어요 ($status).")
            return JSONObject(conn.inputStream.use { readBounded(it) })
        } finally {
            conn.disconnect()
        }
    }

    private fun parse(json: JSONObject): List<TranscriptLine> {
        val rows = json.getJSONArray("lines")
        return normalizeTranscriptLines((0 until rows.length().coerceAtMost(3_000)).mapNotNull { index ->
            val item = rows.optJSONObject(index) ?: return@mapNotNull null
            val start = item.optLong("start_ms", -1L)
            val end = item.optLong("end_ms", -1L)
            if (start < 0 || end <= start) null else TranscriptLine(start, end, item.optString("text"))
        })
    }

    private fun readBounded(input: InputStream): String {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val count = input.read(buf)
            if (count < 0) break
            if (out.size() + count > MAX_RESPONSE) throw IOException("자막 응답이 너무 길어요.")
            out.write(buf, 0, count)
        }
        return out.toString(Charsets.UTF_8.name())
    }
}
