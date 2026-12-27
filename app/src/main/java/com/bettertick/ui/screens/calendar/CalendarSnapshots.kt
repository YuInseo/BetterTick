package com.bettertick.ui.screens.calendar

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.shareIn

/** Share the snapshot feeds without adding a second stop delay to their StateFlows. */
internal fun <T> Flow<T>.shareCalendarSnapshots(scope: CoroutineScope) =
    shareIn(scope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), replay = 1)
