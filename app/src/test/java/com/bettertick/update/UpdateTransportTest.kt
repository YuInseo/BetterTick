package com.bettertick.update

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

class UpdateTransportTest {
    @get:Rule val dir = TemporaryFolder()
    private val url = "https://example.org/Daydrift.apk"

    private class Response(
        private val status: Int,
        private val data: String,
        private val length: Long = data.length.toLong(),
        private val headers: Map<String, String> = emptyMap(),
        private val timeout: Boolean = false
    ) : HttpURLConnection(URL("https://example.org")) {
        var closed = false
        override fun connect() {}
        override fun usingProxy() = false
        override fun disconnect() { closed = true }
        override fun getResponseCode() = status
        override fun getContentLengthLong() = length
        override fun getHeaderField(name: String) = headers[name]
        override fun getInputStream(): InputStream = object : ByteArrayInputStream(data.toByteArray()) {
            override fun read(bytes: ByteArray, off: Int, len: Int): Int {
                if (timeout && available() == 0) throw SocketTimeoutException("read timed out")
                return super.read(bytes, off, len)
            }
        }
    }

    private val tag = mapOf("ETag" to "\"asset-1\"")
    private fun interrupted() = Response(200, "abc", 6, tag, timeout = true)

    @Test fun automaticPolicyNeverBlocksManualUpdates() {
        for (trigger in listOf(AppUpdater.Trigger.BACKGROUND, AppUpdater.Trigger.APP_OPEN)) {
            assertTrue(AutoUpdates().allows(trigger) { false })
            assertFalse(AutoUpdates(enabled = false).allows(trigger) { true })
            assertFalse(AutoUpdates(wifiOnly = true).allows(trigger) { false })
            assertTrue(AutoUpdates(wifiOnly = true).allows(trigger) { true })
        }
        assertTrue(AutoUpdates(false, true).allows(AppUpdater.Trigger.USER) { error("manual check") })
    }

    @Test fun pausingOnNetworkChangeKeepsAVerifiedResumePoint() {
        val part = dir.newFile()
        val chunk = "a".repeat(256 * 1024)
        val incoming = Response(200, chunk + "end", headers = tag)
        assertThrows(IllegalStateException::class.java) {
            UpdateTransport { incoming }.download(url, part, chunk.length + 3L) {
                check(part.length() < chunk.length)
            }
        }
        assertTrue(incoming.closed)
        assertEquals(chunk.length.toLong(), part.length())
        val rest = Response(206, "end", headers = tag + ("Content-Range" to "bytes 262144-262146/262147"))
        UpdateTransport { rest }.download(url, part, chunk.length + 3L)
        assertEquals("bytes=262144-", rest.getRequestProperty("Range"))
        assertEquals(chunk + "end", part.readText())
    }

    @Test fun retryAfterTimeoutResumesTheSameAssetAcrossRedirects() {
        val part = dir.newFile()
        val first = interrupted()
        assertThrows(SocketTimeoutException::class.java) { UpdateTransport { first }.download(url, part, 6) }
        assertTrue(first.closed)
        assertEquals("abc", part.readText())
        val redirect = Response(302, "", headers = mapOf("Location" to "https://cdn.example.org/data"))
        val rest = Response(206, "def", headers = tag + ("Content-Range" to "bytes 3-5/6"))
        UpdateTransport { if (it.host == "example.org") redirect else rest }.download(url, part, 6)
        for (conn in listOf(redirect, rest)) {
            assertEquals("bytes=3-", conn.getRequestProperty("Range"))
            assertEquals("\"asset-1\"", conn.getRequestProperty("If-Range"))
            assertEquals("identity", conn.getRequestProperty("Accept-Encoding"))
            assertTrue(conn.closed)
        }
        assertEquals("abcdef", part.readText())
    }

    @Test fun fullResponseRestartsInsteadOfAppending() {
        val part = dir.newFile()
        assertThrows(IOException::class.java) { UpdateTransport { interrupted() }.download(url, part, 6) }
        val fresh = Response(200, "123456", headers = mapOf("ETag" to "\"asset-2\""))
        UpdateTransport { fresh }.download(url, part, 6)
        assertEquals("123456", part.readText())
    }

    @Test fun mismatchedRangesOrChangedTagsCannotMixApks() {
        for (headers in listOf(tag + ("Content-Range" to "bytes 2-4/6"),
            mapOf("Content-Range" to "bytes 3-5/6", "ETag" to "\"changed\""))) {
            val part = dir.newFile()
            assertThrows(IOException::class.java) { UpdateTransport { interrupted() }.download(url, part, 6) }
            val wrong = Response(206, "def", headers = headers)
            assertThrows(IOException::class.java) { UpdateTransport { wrong }.download(url, part, 6) }
            assertEquals("abc", part.readText())
            val full = Response(200, "abcdef")
            UpdateTransport { full }.download(url, part, 6)
            assertNull(full.getRequestProperty("Range"))
        }
    }

    @Test fun truncatedBodyWithoutStrongValidatorRestartsEvenWithoutApiSize() {
        val part = dir.newFile()
        val truncated = Response(200, "ab", 6, headers = mapOf("ETag" to "W/\"asset-1\""))
        assertThrows(IOException::class.java) { UpdateTransport { truncated }.download(url, part, 0) }
        val complete = Response(200, "abcdef")
        UpdateTransport { complete }.download(url, part, 0)
        assertNull(complete.getRequestProperty("Range"))
        assertEquals("abcdef", part.readText())
    }

    @Test fun secureMetadataRedirectAndErrorCleanup() {
        val insecure = Response(302, "", headers = mapOf("Location" to "http://example.org/data"))
        assertThrows(IOException::class.java) { UpdateTransport { insecure }.text(url) }
        assertTrue(insecure.closed)
        val missing = Response(404, "")
        assertEquals(404, assertThrows(UpdateHttpException::class.java) { UpdateTransport { missing }.text(url) }.code)
        assertTrue(missing.closed)
    }
}
