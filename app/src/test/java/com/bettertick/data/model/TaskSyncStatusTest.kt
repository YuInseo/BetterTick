package com.bettertick.data.model

import org.junit.Assert.*
import org.junit.Test

class TaskSyncStatusTest {
    private val path = "users/a/tasks"
    private val confirmed = TaskSyncSnapshot(path, fromCache = false, pendingWrites = false, confirmedAt = 123L)

    @Test fun cachedRowsAndPendingChangesNeverClaimServerConfirmation() {
        assertEquals(TaskSyncPhase.CHECKING, taskSyncStatusFor(path, null, emptySet()).phase)
        assertEquals(TaskSyncPhase.LOCAL_COPY,
            taskSyncStatusFor(path, confirmed.copy(fromCache = true), emptySet()).phase)
        assertEquals(TaskSyncPhase.WAITING_TO_SEND,
            taskSyncStatusFor(path, confirmed.copy(pendingWrites = true), emptySet()).phase)
        assertEquals(TaskSyncPhase.WAITING_TO_SEND, taskSyncStatusFor(path, confirmed, setOf("$path/note")).phase)
        assertEquals(TaskSyncStatus(TaskSyncPhase.SERVER_CONFIRMED, 123L), taskSyncStatusFor(path, confirmed, emptySet()))
        assertEquals(TaskSyncPhase.UNAVAILABLE,
            taskSyncStatusFor(path, confirmed.copy(listenerFailed = true), emptySet()).phase)
    }

    @Test fun otherAccountsAndOtherCollectionsCannotSetTaskStatusOrTime() {
        val other = confirmed.copy(collectionPath = "users/b/tasks")
        val result = taskSyncStatusFor(path, other, setOf("users/b/tasks/one", "users/a/tasksOther/draft"))
        assertEquals(TaskSyncStatus(TaskSyncPhase.CHECKING), result)
        assertEquals(TaskSyncPhase.SERVER_CONFIRMED, taskSyncStatusFor(path, confirmed, setOf("users/b/tasks/x")).phase)
    }
}
