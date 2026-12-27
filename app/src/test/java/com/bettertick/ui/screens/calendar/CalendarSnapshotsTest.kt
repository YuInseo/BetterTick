package com.bettertick.ui.screens.calendar

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CalendarSnapshotsTest {
    @Test fun gridAndFlatListShareUpdatesAndReleaseTheListener() = runBlocking {
        withTimeout(5000) {
            val scope = CoroutineScope(coroutineContext + SupervisorJob())
            val starts = Channel<Unit>(Channel.UNLIMITED)
            val stops = Channel<Unit>(Channel.UNLIMITED)
            val changes = Channel<List<String>>()
            try {
                val shared = flow {
                    starts.send(Unit)
                    try {
                        while (true) emit(changes.receive())
                    } finally {
                        stops.trySend(Unit)
                    }
                }.shareCalendarSnapshots(scope)
                val grid = async { shared.take(2).toList() }
                starts.receive()
                changes.send(listOf("운동"))
                // A later collector sees the same cached update and must not
                // attach a separate listener or interrupt the first collector.
                assertEquals(listOf("운동"), shared.first())
                assertFalse(starts.tryReceive().isSuccess)
                assertFalse(stops.tryReceive().isSuccess)
                changes.send(listOf("운동", "장보기"))
                assertEquals(listOf(listOf("운동"), listOf("운동", "장보기")), grid.await())
                stops.receive()

                while (shared.replayCache.isNotEmpty()) yield()

                // Returning after the view stopped opens a fresh listener
                // instead of replaying results from the closed cache stream.
                val reopened = async { shared.first() }
                starts.receive()
                changes.send(listOf("새 일정"))
                assertEquals(listOf("새 일정"), reopened.await())
                stops.receive()
            } finally {
                scope.cancel()
            }
        }
    }
}
