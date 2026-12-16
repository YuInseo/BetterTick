package com.bettertick.recorder

import java.io.OutputStream

/** Captured, unsaved audio never leaves this fixed-size in-memory ring. */
internal class ReplayBuffer(private val capacity: Int) {
    private val pcm = ShortArray(capacity)
    private var next = 0
    private var used = 0
    private var total = 0L

    @Synchronized fun append(source: ShortArray, count: Int) {
        require(count in 0..source.size)
        total += count
        val n = count.coerceAtMost(capacity)
        val offset = count - n
        val first = minOf(n, capacity - next)
        source.copyInto(pcm, next, offset, offset + first)
        source.copyInto(pcm, 0, offset + first, offset + n)
        next = (next + n) % capacity
        used = minOf(capacity, used + n)
    }

    init { require(capacity > 0) }

    @Synchronized fun snapshot(): ShortArray {
        val start = (next - used + capacity) % capacity
        val first = minOf(used, capacity - start)
        return ShortArray(used).also {
            pcm.copyInto(it, 0, start, start + first)
            pcm.copyInto(it, first, 0, used - first)
        }
    }

    @Synchronized fun size(): Int = used
    @Synchronized fun frameAt(): Long = total
    @Synchronized fun capture(): Pair<Long, ShortArray> = total to snapshot()

    @Synchronized fun clear() {
        pcm.fill(0)
        next = 0
        used = 0
        total = 0
    }
}

internal fun writeReplayWav(out: OutputStream, pcm: ShortArray, sampleRate: Int) {
    require(sampleRate in 8_000..48_000 && pcm.size <= sampleRate * 120)
    fun ascii(value: String) = out.write(value.toByteArray(Charsets.US_ASCII))
    fun le(value: Int, n: Int) { repeat(n) { out.write(value ushr (8 * it) and 0xff) } }
    val size = pcm.size * 2
    ascii("RIFF"); le(36 + size, 4); ascii("WAVEfmt "); le(16, 4)
    le(1, 2); le(1, 2); le(sampleRate, 4); le(sampleRate * 2, 4); le(2, 2); le(16, 2)
    ascii("data"); le(size, 4)
    val bytes = ByteArray(8192)
    var at = 0
    while (at < pcm.size) {
        val count = minOf(pcm.size - at, bytes.size / 2)
        repeat(count) { i ->
            val sample = pcm[at + i].toInt()
            bytes[i * 2] = sample.toByte()
            bytes[i * 2 + 1] = (sample shr 8).toByte()
        }
        out.write(bytes, 0, count * 2)
        at += count
    }
}

internal fun isReplayWav(name: String): Boolean = name.startsWith("replay_") && name.endsWith(".wav")

