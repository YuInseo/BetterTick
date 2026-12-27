package com.bettertick.update

import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ApkDeltaTest {
    @get:Rule val dir = TemporaryFolder()

    private fun patch(size: Long, body: DataOutputStream.() -> Unit): File =
        dir.newFile().also { f ->
            DataOutputStream(f.outputStream()).use {
                it.writeInt(0x44445031)
                it.writeLong(size)
                it.body()
            }
        }

    @Test fun exactReconstructionAndHash() {
        val base = dir.newFile().apply { writeText("abcdefgh") }
        val out = dir.newFile()
        val delta = patch(7) {
            writeByte(1); writeLong(2); writeInt(4)
            writeByte(2); writeInt(3); writeBytes("XYZ")
            writeByte(0)
        }
        ApkDelta.apply(base, delta, out, 7)
        assertEquals("cdefXYZ", out.readText())
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", ApkDelta.sha256(base.apply { writeText("abc") }))
    }

    @Test fun malformedPatchesNeverLeaveReconstructedApk() {
        val base = dir.newFile().apply { writeText("abcd") }
        val invalid = listOf(
            patch(4) { writeByte(1); writeLong(1); writeInt(4); writeByte(0) },
            patch(4) { writeByte(2); writeInt(5); writeBytes("abcde"); writeByte(0) },
            patch(4) { writeByte(2); writeInt(4); writeBytes("abc") },
            patch(4) { writeByte(0) },
            patch(4) { writeByte(1); writeLong(0); writeInt(4); writeByte(0); writeByte(99) },
            patch(4) { writeByte(99) },
            patch(3) { writeByte(0) }
        )
        for (delta in invalid) {
            val out = dir.newFile()
            assertThrows(IOException::class.java) { ApkDelta.apply(base, delta, out, 4) }
            assertFalse(out.exists())
        }
    }

    @Test fun cancellationDiscardsPartialReconstruction() {
        val base = dir.newFile().apply { writeText("abcd") }
        val out = dir.newFile()
        val delta = patch(4) { writeByte(1); writeLong(0); writeInt(4); writeByte(0) }
        var calls = 0
        assertThrows(IllegalStateException::class.java) {
            ApkDelta.apply(base, delta, out, 4) { check(++calls < 2) }
        }
        assertFalse(out.exists())
    }
}
