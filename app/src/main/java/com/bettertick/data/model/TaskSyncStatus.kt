package com.bettertick.data.model

enum class TaskSyncPhase { CHECKING, LOCAL_COPY, WAITING_TO_SEND, SERVER_CONFIRMED, UNAVAILABLE }

data class TaskSyncStatus(val phase: TaskSyncPhase, val confirmedAt: Long? = null)

internal data class TaskSyncSnapshot(
    val collectionPath: String,
    val fromCache: Boolean,
    val pendingWrites: Boolean,
    val listenerFailed: Boolean = false,
    val confirmedAt: Long? = null
)

internal fun taskSyncStatusFor(
    collectionPath: String, snapshot: TaskSyncSnapshot?, pendingDraftPaths: Set<String>
): TaskSyncStatus {
    val current = snapshot?.takeIf { it.collectionPath == collectionPath }
    // Full path and delimiter avoid showing another account's private draft state.
    val localDrafts = pendingDraftPaths.any { it.startsWith("$collectionPath/") }
    val phase = when {
        localDrafts || current?.pendingWrites == true -> TaskSyncPhase.WAITING_TO_SEND
        current == null -> TaskSyncPhase.CHECKING
        current.listenerFailed -> TaskSyncPhase.UNAVAILABLE
        current.fromCache -> TaskSyncPhase.LOCAL_COPY
        else -> TaskSyncPhase.SERVER_CONFIRMED
    }
    return TaskSyncStatus(phase, current?.confirmedAt)
}
