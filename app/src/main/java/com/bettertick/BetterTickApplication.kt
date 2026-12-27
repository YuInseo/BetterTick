package com.bettertick

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.res.Configuration
import com.bettertick.ui.theme.ThemeState
import com.bettertick.widget.QuickAddWidget
import com.bettertick.widget.diary.DiaryWidget
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import androidx.compose.runtime.snapshotFlow
import androidx.glance.appwidget.updateAll
import com.bettertick.data.repository.AuthRepository
import com.bettertick.data.repository.FocusRepository
import com.bettertick.data.repository.HabitRepository
import com.bettertick.data.repository.ListRepository
import com.bettertick.data.repository.TaskRepository
import com.bettertick.ui.screens.calendar.CalendarPrefs
import com.bettertick.update.AppUpdateWorker
import com.bettertick.update.AppUpdater
import com.bettertick.update.InstallWindow
import com.bettertick.widget.WidgetServiceLocator
import com.bettertick.widget.WidgetUpdateWorker
import com.bettertick.widget.calendar.ReminderWidget
import com.bettertick.widget.calendar.WeeklyCalendarWidget
import com.bettertick.widget.focus.FocusDistributionWidget
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject

@HiltAndroidApp
class BetterTickApplication : Application() {

    @Inject lateinit var taskRepository: TaskRepository
    @Inject lateinit var habitRepository: HabitRepository
    @Inject lateinit var focusRepository: FocusRepository
    @Inject lateinit var listRepository: ListRepository
    @Inject lateinit var authRepository: AuthRepository

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        ThemeState.systemInDark = (newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun onCreate() {
        // Hilt injects repositories in super.onCreate(), which can initialize Firestore.
        // Register attestation first. Enforcement is enabled separately in the console
        // after real-device metrics are healthy; never ship a debug bypass provider.
        FirebaseApp.initializeApp(this)
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            PlayIntegrityAppCheckProviderFactory.getInstance()
        )
        super.onCreate()
        // Restore the user's TickTick-style appearance (light/dark + accent)
        // before any Compose content reads the palette.
        ThemeState.init(this)
        com.bettertick.update.HotUiUpdates.init(this)
        ThemeState.systemInDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        com.bettertick.ui.theme.AppPrefs.init(this)
        com.bettertick.ui.theme.UserColors.init(this)
        CalendarPrefs.init(this)
        com.bettertick.ui.screens.tasks.TaskListPrefs.init(this)
        com.bettertick.ui.header.HeaderPrefs.init(this)
        com.bettertick.ui.screens.tasks.SmartListPrefs.init(this)
        com.bettertick.ui.screens.focus.FocusPrefs.init(this)
        com.bettertick.ui.screens.habits.HabitPrefs.init(this)
        com.bettertick.ui.screens.tasks.LeavePrefs.init(this)
        com.bettertick.ui.screens.tasks.SalaryPrefs.init(this)
        com.bettertick.ui.screens.tasks.components.NoteVariables.bind(this, authRepository.currentUser?.uid)
        com.bettertick.ui.screens.tasks.MoneyPrefs.init(this)
        com.bettertick.ui.screens.custom.CustomTabsPrefs.init(this)
        // 정해진 시각 매크로 alarms (also re-armed here after a reboot).
        runCatching { com.bettertick.ui.screens.custom.MacroEngine.syncAlarms(this) }
        com.bettertick.reminder.ReminderScheduler.scheduleDailySummary(this)
        // Initialize widget service locator for AppWidget access
        WidgetServiceLocator.init(taskRepository, habitRepository, focusRepository, listRepository)
        // Refresh inactive Glance sessions and the XML quick-add widget on a skin switch.
        // The initial emission also updates widgets already on the home screen after an upgrade.
        val skin = { Triple(ThemeState.styleSkin, ThemeState.isDark, ThemeState.accentColor) }
        snapshotFlow { skin() to CalendarPrefs.showWeeklyRotation }
            .onEach { runCatching { WeeklyCalendarWidget().updateAll(this@BetterTickApplication) } }
            .launchIn(appScope)
        snapshotFlow { skin() }
            .onEach {
                val context = this@BetterTickApplication
                runCatching { DiaryWidget().updateAll(context) }
                runCatching { FocusDistributionWidget().updateAll(context) }
                runCatching {
                    val manager = AppWidgetManager.getInstance(context)
                    val ids = manager.getAppWidgetIds(ComponentName(context, QuickAddWidget::class.java))
                    ids.forEach { QuickAddWidget.update(context, manager, it) }
                }
            }
            .launchIn(appScope)
        // Reordering writes calendar preferences without changing repository tasks.
        snapshotFlow { Triple(CalendarPrefs.dayOrders, skin(), CalendarPrefs.showReminderRotation) }
            .onEach { runCatching { ReminderWidget().updateAll(this@BetterTickApplication) } }
            .launchIn(appScope)
        // Schedule periodic widget updates
        WidgetUpdateWorker.enqueue(this)
        // Both the worker and foreground checks can finish while an editor is open.
        AppUpdateWorker.createNotificationChannels(this)
        appScope.launch {
            InstallWindow.monitor(AppUpdater.updates) { ready ->
                AppUpdater.installPending(this@BetterTickApplication, ready)
            }
        }
        AppUpdateWorker.enqueue(this)
        registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            private var started = 0
            override fun onActivityStarted(activity: android.app.Activity) {
                started++
                // 매크로 이벤트: 앱을 열 때 (coming to the foreground, not every screen change).
                if (started == 1 && activity is MainActivity) {
                    runCatching { com.bettertick.ui.screens.custom.MacroEngine.onOpen(this@BetterTickApplication,
                        com.bettertick.ui.screens.custom.TriggerType.APP_OPEN) }
                }
                InstallWindow.foreground = true
            }
            override fun onActivityStopped(activity: android.app.Activity) {
                started = (started - 1).coerceAtLeast(0)
                if (started == 0 && !activity.isChangingConfigurations) {
                    InstallWindow.foreground = false
                }
            }
            override fun onActivityCreated(activity: android.app.Activity, savedInstanceState: android.os.Bundle?) {}
            override fun onActivityResumed(activity: android.app.Activity) {}
            override fun onActivityPaused(activity: android.app.Activity) {}
            override fun onActivitySaveInstanceState(activity: android.app.Activity, outState: android.os.Bundle) {}
            override fun onActivityDestroyed(activity: android.app.Activity) {}
        })

        // Server-backed sync for tasks. The widget (and the rest of the app)
        // reads from ListenSource.CACHE, so nothing pulls from the server by
        // itself — without this listener, a fresh install / cleared cache
        // would never see today's tasks in the widget until the user opens
        // the app and triggers a write. This listener populates the local
        // Firestore cache so the cache-only listeners below emit real data.
        authRepository.observeAuthState()
            .onEach { com.bettertick.ui.screens.tasks.components.NoteVariables.bind(this@BetterTickApplication, it?.uid) }
            .flatMapLatest { user ->
                if (user == null) emptyFlow() else taskRepository.startBackgroundSync()
            }
            .launchIn(appScope)

        // Continuously mirror task/list data into the widget's hot cache so
        // `provideGlance` can read the latest snapshot synchronously — no
        // cold-listener race. Each emission also repaints the widget.
        //
        // Gate on auth: `tasksCollection()` throws when currentUser is null,
        // which would kill the flow forever on a cold start before sign-in.
        // flatMapLatest re-subscribes on every auth state change, so we get
        // tasks immediately for returning users and on sign-in for new ones.
        authRepository.observeAuthState()
            .flatMapLatest { user ->
                if (user == null) emptyFlow() else taskRepository.observeAllTasks()
            }
            .onEach { tasks ->
                WidgetServiceLocator.publishTasks(tasks)
                // Keep task reminder alarms in step with every task change.
                runCatching { com.bettertick.reminder.ReminderScheduler.syncAll(this@BetterTickApplication, tasks) }
                // 매크로 이벤트: 할 일을 다 끝냈을 때 · 변수 조건.
                runCatching { com.bettertick.ui.screens.custom.MacroEngine.onDataChanged(this@BetterTickApplication) }
                runCatching { ReminderWidget().updateAll(this@BetterTickApplication) }
                runCatching { WeeklyCalendarWidget().updateAll(this@BetterTickApplication) }
            }
            .launchIn(appScope)
        // Habit reminder alarms follow every habit change.
        authRepository.observeAuthState()
            .flatMapLatest { user ->
                if (user == null) emptyFlow() else habitRepository.observeHabits()
            }
            .onEach { habits ->
                runCatching { com.bettertick.reminder.HabitReminderScheduler.syncAll(this@BetterTickApplication, habits) }
            }
            .catch { android.util.Log.w("BetterTickApp", "habit reminder sync stopped", it) }
            .launchIn(appScope)
        // 매크로 이벤트: 오늘 습관을 다 체크했을 때 (habit check-ins of today).
        authRepository.observeAuthState()
            .flatMapLatest { user ->
                val today = java.time.LocalDate.now().toString()
                if (user == null) emptyFlow() else habitRepository.observeHabitLogs(today, today)
            }
            .onEach { runCatching { com.bettertick.ui.screens.custom.MacroEngine.onDataChanged(this@BetterTickApplication) } }
            .catch { android.util.Log.w("BetterTickApp", "macro habit watch stopped", it) }
            .launchIn(appScope)
        authRepository.observeAuthState()
            .flatMapLatest { user ->
                if (user == null) emptyFlow() else listRepository.observeLists()
            }
            .onEach { lists ->
                WidgetServiceLocator.publishLists(lists)
                // Repaint so the task row's list-name label updates when a
                // list is renamed. Tasks alone triggering updateAll left the
                // list-name stale until the next task mutation.
                runCatching { ReminderWidget().updateAll(this@BetterTickApplication) }
                // List color changes drive WeeklyCalendar's chip colors, so
                // it needs the same repaint.
                runCatching { WeeklyCalendarWidget().updateAll(this@BetterTickApplication) }
            }
            .launchIn(appScope)

        // Focus session stream → focus widget.
        authRepository.observeAuthState()
            .flatMapLatest { user ->
                if (user == null) emptyFlow() else focusRepository.observeThisWeekSessions()
            }
            .onEach { sessions ->
                WidgetServiceLocator.publishFocusWeek(sessions)
                runCatching { FocusDistributionWidget().updateAll(this@BetterTickApplication) }
            }
            .launchIn(appScope)
    }
}
