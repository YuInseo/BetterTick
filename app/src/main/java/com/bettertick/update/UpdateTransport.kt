package com.bettertick.update

import java.io.EOFException
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal class UpdateHttpException(val code: Int) : IOException("HTTP $code")

/** GitHub's download URL redirects to a temporary asset URL. Start each retry at the stable URL. */
internal class UpdateTransport(
    private val connect: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection }
) {
    private inline fun <T> request(
        start: String,
        readTimeoutMs: Int,
        configure: HttpURLConnection.() -> Unit,
        read: (HttpURLConnection, Int) -> T
    ): T {
        var url = URL(start)
        repeat(6) {
            if (url.protocol != "https") throw IOException("HTTPS 연결이 필요해요.")
            val connection = connect(url)
            try {
                connection.apply {
                    connectTimeout = 15_000
                    readTimeout = readTimeoutMs
                    instanceFollowRedirects = false
                    useCaches = false
                    setRequestProperty("User-Agent", "Daydrift-AppUpdater")
                    setRequestProperty("Cache-Control", "no-cache")
                    configure()
                }
                val status = connection.responseCode
                if (status in 300..399) {
                    val location = connection.getHeaderField("Location") ?: throw UpdateHttpException(status)
                    url = URL(url, location)
                } else {
                    if (status !in 200..299) throw UpdateHttpException(status)
                    return read(connection, status)
                }
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("다운로드 주소가 너무 많이 변경됐어요.")
    }

    fun text(url: String, api: Boolean = false, maxBytes: Int = 1024 * 1024): String = request(url, if (api) 3_000 else 8_000, {
        connectTimeout = readTimeout
        if (api) setRequestProperty("Accept", "application/vnd.github+json")
    }) { connection, _ ->
        connection.inputStream.use { input ->
            val buffer = ByteArray(8192)
            val output = java.io.ByteArrayOutputStream()
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                if (n > maxBytes - output.size()) throw IOException("Update metadata exceeds limit")
                output.write(buffer, 0, n)
            }
            output.toString(Charsets.UTF_8.name())
        }
    }

    /** Only append bytes for the same representation. A full 200 response replaces the partial file. */
    fun download(
        url: String,
        part: File,
        expectedSize: Long,
        onProgress: (Long, Long) -> Unit = { _, _ -> },
        checkAllowed: () -> Unit = {}
    ) {
        val validator = validatorFor(part)
        val etag = validator.takeIf { it.isFile }?.readText()?.takeIf { it.isStrongETag() }
        val offset = if (etag != null && (expectedSize <= 0 || part.length() < expectedSize)) part.length() else 0L
        try {
            request(url, 60_000, {
                checkAllowed()
                setRequestProperty("Accept-Encoding", "identity")
                if (offset > 0) {
                    setRequestProperty("Range", "bytes=$offset-")
                    setRequestProperty("If-Range", etag)
                }
            }) { connection, status ->
                val append = status == HttpURLConnection.HTTP_PARTIAL
                val tag = connection.getHeaderField("ETag")
                val length = connection.contentLengthLong
                val total = if (append) offset + length else length
                val validRange = offset > 0L && tag == etag &&
                    connection.getHeaderField("Content-Range") == "bytes $offset-${total - 1}/$total"
                val validSize = length > 0 && total > 0 && (expectedSize <= 0 || total == expectedSize)
                val validResponse = if (append) validRange else status == HttpURLConnection.HTTP_OK
                if (!validSize || !validResponse) {
                    validator.delete()
                    throw IOException("업데이트 파일 크기나 이어받기 위치가 달라요.")
                }
                connection.inputStream.use { input ->
                    if (!append) {
                        // Never associate a new validator with old bytes, even on process death.
                        validator.delete()
                        if (part.exists() && !part.delete()) throw IOException("임시 파일을 비울 수 없어요.")
                        if (tag != null && tag.isStrongETag()) validator.writeText(tag)
                    }
                    FileOutputStream(part, append).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        // Limit UI emissions independently of the more frequent network policy checks.
                        val step = maxOf(256L * 1024, (total - 1) / 100 + 1)
                        var written = if (append) offset else 0L
                        var lastReported = written
                        checkAllowed()
                        onProgress(written, total)
                        var untilCheck = 256 * 1024
                        while (true) {
                            if (untilCheck <= 0) {
                                checkAllowed()
                                untilCheck = 256 * 1024
                            }
                            val count = input.read(buffer)
                            if (count < 0) break
                            if (count > total - written) {
                                validator.delete()
                                throw IOException("업데이트 파일이 안내된 크기보다 커요.")
                            }
                            output.write(buffer, 0, count)
                            untilCheck -= count
                            written += count
                            // Reserve 100% for EOF and the final on-disk length check.
                            if (written < total && written - lastReported >= step) {
                                onProgress(written, total)
                                lastReported = written
                            }
                        }
                    }
                }
                if (part.length() != total) throw EOFException("업데이트 파일 전송이 중단됐어요.")
                validator.delete()
                onProgress(total, total)
            }
        } catch (e: UpdateHttpException) {
            if (e.code == 416) validator.delete()
            throw e
        }
    }

    fun validatorFor(part: File) = File(part.parentFile, part.name + ".etag")

    private fun String.isStrongETag() = length in 2..256 && first() == '"' && last() == '"' &&
        all { it.code in 33..126 }
}
