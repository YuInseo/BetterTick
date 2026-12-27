package com.bettertick.update

import java.io.DataInputStream
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.security.MessageDigest

/** DDP1 copies chunks of the installed APK and inserts literal bytes of the signed target. */
internal object ApkDelta {
    const val MAX_APK = 512L * 1024 * 1024
    private const val BLOCK = 64 * 1024

    fun sha256(file: File, checkAllowed: () -> Unit = {}): String {
        val hash = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(BLOCK)
            while (true) {
                checkAllowed()
                val n = input.read(buffer)
                if (n < 0) break
                hash.update(buffer, 0, n)
            }
        }
        return hash.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    fun validHash(value: String) = value.matches(Regex("[0-9a-f]{64}"))

    fun apply(base: File, patch: File, output: File, expectedSize: Long, checkAllowed: () -> Unit = {}) {
        if (expectedSize !in 1..MAX_APK) throw IOException("Invalid APK size")
        try {
            RandomAccessFile(base, "r").use { old ->
                DataInputStream(patch.inputStream().buffered()).use { input ->
                    if (input.readInt() != 0x44445031 || input.readLong() != expectedSize)
                        throw IOException("Invalid patch header")
                    output.outputStream().buffered().use { out ->
                        val buffer = ByteArray(BLOCK)
                        var written = 0L
                        while (true) {
                            checkAllowed()
                            val op = input.readUnsignedByte()
                            if (op == 0) {
                                if (written != expectedSize || input.read() != -1)
                                    throw IOException("Invalid patch end")
                                break
                            }
                            val offset = when (op) {
                                1 -> input.readLong()
                                2 -> 0L
                                else -> throw IOException("Invalid patch operation")
                            }
                            val length = input.readInt()
                            if (length !in 1..BLOCK || length > expectedSize - written)
                                throw IOException("Invalid patch length")
                            if (op == 1) {
                                if (offset < 0 || offset > old.length() - length)
                                    throw IOException("Copy outside base APK")
                                old.seek(offset)
                                old.readFully(buffer, 0, length)
                            } else input.readFully(buffer, 0, length)
                            out.write(buffer, 0, length)
                            written += length
                        }
                    }
                }
            }
        } catch (e: Exception) {
            output.delete()
            throw e
        }
    }
}
