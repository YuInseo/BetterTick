package com.bettertick.widget

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetListCacheTest {
    @Test fun firstEmptySnapshotReplacesColdReadAndStopsFurtherReads() = runBlocking {
        val cache = WidgetListCache<String>()
        assertNull(cache.snapshots.value)
        assertEquals(emptyList<String>(), cache.value)
        val initial = cache.initial { listOf("old") }
        assertEquals(listOf("old"), initial)
        assertNull(cache.snapshots.value)

        cache.publish(emptyList())
        assertEquals(emptyList<String>(), cache.snapshots.value ?: initial)
        assertEquals(emptyList<String>(), cache.initial { error("warm cache read") })
    }

    @Test fun deletingLastItemClearsAWarmSnapshotAndAllowsNewItems() = runBlocking {
        val cache = WidgetListCache<String>()
        cache.publish(listOf("old"))
        val initial = cache.initial { error("warm cache read") }
        assertEquals(listOf("old"), initial)
        cache.publish(emptyList())
        assertEquals(emptyList<String>(), cache.snapshots.value ?: initial)
        assertEquals(emptyList<String>(), cache.value)
        assertEquals(emptyList<String>(), cache.initial { error("warm cache read") })
        cache.publish(listOf("new"))
        assertEquals(listOf("new"), cache.snapshots.value)
        assertEquals(listOf("new"), cache.value)
    }

    @Test fun emptySnapshotDuringColdReadWinsOverStaleResult() = runBlocking {
        val cache = WidgetListCache<String>()
        val result = cache.initial {
            cache.publish(emptyList())
            listOf("stale")
        }
        assertEquals(emptyList<String>(), result)
        assertEquals(emptyList<String>(), cache.snapshots.value)
    }
}
