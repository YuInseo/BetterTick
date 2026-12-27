package com.bettertick.widget.calendar

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.datastore.preferences.core.MutablePreferences
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import com.bettertick.widget.util.WidgetDateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate

internal const val TODAY_WEEK = "today"

internal fun parseWeekDate(value: String): LocalDate? =
    runCatching { LocalDate.parse(value) }.getOrNull()?.takeIf { it.year in 1..9999 }

internal fun weekMonthLabel(date: LocalDate): String {
    val first = WidgetDateUtils.weekStart(date).monthValue
    val last = WidgetDateUtils.weekEnd(date).monthValue
    return if (first == last) "${first}월" else "${first}월–${last}월"
}

/** Return to a moving current week. An explicit previous/next week stays pinned. */
internal fun selectWeek(prefs: MutablePreferences, value: String) {
    val key = WeeklyCalendarWidget.ANCHOR_DATE_KEY
    if (value == TODAY_WEEK) prefs.remove(key)
    else parseWeekDate(value)?.let { prefs[key] = it.toString() }
}

/** Use the GlanceId from the tapped instance, even when two copies display the same date. */
class SelectWidgetWeekAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val value = parameters[WeekKey] ?: return
        updateAppWidgetState(context, glanceId) { selectWeek(it, value) }
        WeeklyCalendarWidget().update(context, glanceId)
    }

    companion object {
        val WeekKey = ActionParameters.Key<String>("week")
    }
}

/** Legacy pending intents lack a widget ID. Rebind ambiguous hosts without moving any of them. */
class WeeklyCalendarActionDispatcher : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        finish()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
        finish()
    }

    private fun handleIntent(intent: Intent?) {
        val uri = intent?.data
        if (uri == null || uri.scheme != "bettertick" || uri.host != "weeklycalendar") return
        val segments = uri.pathSegments
        if (segments.firstOrNull() != "anchor") return
        val date = segments.getOrNull(1)?.let(::parseWeekDate) ?: return

        val appContext = applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            try {
                val ids = GlanceAppWidgetManager(appContext)
                    .getGlanceIds(WeeklyCalendarWidget::class.java)
                val widget = WeeklyCalendarWidget()
                ids.singleOrNull()?.let { id ->
                    updateAppWidgetState(appContext, id) { selectWeek(it, date.toString()) }
                }
                for (id in ids) widget.update(appContext, id)
            } catch (t: Throwable) {
                Log.e(TAG, "state write failed", t)
            }
        }
    }

    companion object {
        private const val TAG = "WeeklyCalendarDispatch"
    }
}
