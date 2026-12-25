package com.bettertick

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import com.bettertick.ui.navigation.BetterTickNavHost
import com.bettertick.LockScreenBar
import com.bettertick.ui.theme.BetterTickTheme
import com.bettertick.update.AppUpdater
import com.bettertick.update.AutoUpdates
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val openQuickAdd = mutableStateOf(false)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) restoreLockScreenBar()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        consumeIntent(intent)
        enableEdgeToEdge()
        setContent {
            BetterTickTheme {
                BetterTickNavHost(openQuickAdd = openQuickAdd)
            }
        }
        // (다른 앱 위에 표시 was only for 잠금화면 빠른 추가, which is gone.)
        requestNotificationPermissionIfNeeded()
    }

    override fun onStart() {
        super.onStart()
        // Re-check on every foreground transition (not just cold start) so a
        // release published while the app is open or backgrounded is picked up
        // as soon as the user returns to the screen — "실시간" 업데이트 감지.
        maybeCheckForUpdate()
    }

    /**
     * Debounced foreground update check. onStart fires on every app→foreground
     * transition, but the GitHub API is unauthenticated (60 req/hr per IP), so
     * we throttle to at most once per [UPDATE_CHECK_MIN_INTERVAL_MS] to avoid
     * burning the rate limit when the user flips in and out of the app.
     */
    private fun maybeCheckForUpdate() {
        if (!AutoUpdates.allowed(this, AppUpdater.Trigger.APP_OPEN)) return
        val now = System.currentTimeMillis()
        if (now - lastUpdateCheckAt < UPDATE_CHECK_MIN_INTERVAL_MS) return
        lastUpdateCheckAt = now
        checkForUpdate()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            restoreLockScreenBar()
            return
        }
        val permission = android.Manifest.permission.POST_NOTIFICATIONS
        if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
            restoreLockScreenBar()
            return
        }
        val prefs = getSharedPreferences("bettertick_prefs", MODE_PRIVATE)
        if (prefs.getBoolean("notification_permission_asked", false)) return
        prefs.edit().putBoolean("notification_permission_asked", true).apply()

        android.app.AlertDialog.Builder(this)
            .setTitle("알림 권한")
            .setMessage("잠금화면에서 암호 없이 할일을 추가하려면\n알림 권한이 필요합니다.")
            .setPositiveButton("허용") { _, _ ->
                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
            .setNegativeButton("나중에") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    /** 잠금화면 빠른 추가 was removed: clear its notification / floating button if still up. */
    private fun restoreLockScreenBar() {
        runCatching { LockScreenBar.hide(this) }
        runCatching { com.bettertick.overlay.FloatingOverlayService.stop(this) }
    }

    private fun requestOverlayPermissionIfNeeded() {
        if (Settings.canDrawOverlays(this)) return

        val prefs = getSharedPreferences("bettertick_prefs", MODE_PRIVATE)
        if (prefs.getBoolean("overlay_permission_asked", false)) return

        prefs.edit().putBoolean("overlay_permission_asked", true).apply()

        android.app.AlertDialog.Builder(this)
            .setTitle("다른 앱 위에 표시 권한")
            .setMessage(
                "잠금화면 및 다른 앱 위에서 빠른 추가/메모 팝업을 사용하려면\n" +
                "\"다른 앱 위에 표시\" 권한이 필요합니다."
            )
            .setPositiveButton("권한 허용") { _, _ ->
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }
            .setNegativeButton("나중에") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun checkForUpdate() {
        lifecycleScope.launch {
            // Quiet: download in the background; a silent update installs when
            // the app is left, otherwise the system confirm screen opens.
            val outcome = AppUpdater.run(this@MainActivity, AppUpdater.Trigger.APP_OPEN)
            Log.i("MainActivity", "update check: $outcome")
            if (outcome is AppUpdater.Outcome.Ready) {
                android.widget.Toast.makeText(
                    this@MainActivity,
                    "새 버전 v${outcome.versionName} 준비됨 — 앱을 나가면 자동으로 설치돼요",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeIntent(intent)
    }

    private fun consumeIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_QUICK_ADD, false) == true) {
            openQuickAdd.value = true
            intent.removeExtra(EXTRA_OPEN_QUICK_ADD)
        }
    }

    companion object {
        const val EXTRA_OPEN_QUICK_ADD = "open_quick_add"

        // Minimum gap between foreground update checks. Process-scoped so it
        // survives Activity recreation (config changes) but resets on a cold
        // start, where a fresh check is wanted anyway.
        private const val UPDATE_CHECK_MIN_INTERVAL_MS = 15 * 60 * 1000L
        @Volatile private var lastUpdateCheckAt = 0L
    }
}
