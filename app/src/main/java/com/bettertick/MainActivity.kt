package com.bettertick

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.bettertick.ui.navigation.BetterTickNavHost
import com.bettertick.LockScreenBar
import com.bettertick.ui.theme.BetterTickTheme
import com.bettertick.update.AppUpdater
import com.bettertick.update.AutoUpdates
import com.bettertick.update.ForegroundUpdateSchedule
import com.bettertick.update.HotUiUpdates
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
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
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (isActive) {
                    if (AutoUpdates.allowed(this@MainActivity, AppUpdater.Trigger.APP_OPEN) &&
                        updateSchedule.claim(android.os.SystemClock.elapsedRealtime())) {
                        // Stop polling on backgrounding, but let an existing download finish.
                        AppUpdater.checkWhileOpen(applicationContext)
                    }
                    HotUiUpdates.refresh(applicationContext, AppUpdater.Trigger.APP_OPEN)
                    delay(HotUiUpdates.INTERVAL_MS)
                }
            }
        }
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

        private val updateSchedule = ForegroundUpdateSchedule()
    }
}
