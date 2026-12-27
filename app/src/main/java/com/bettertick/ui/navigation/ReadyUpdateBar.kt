package com.bettertick.ui.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.readableOn
import com.bettertick.ui.theme.swatchInk
import com.bettertick.update.AppUpdater
import com.bettertick.update.InstallWindow
import com.bettertick.update.UpdateStatus
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

// Match the lifetime of AppUpdater's in-memory Ready state across tab and Activity changes.
private val hiddenVersion = mutableStateOf<Long?>(null)

@Composable
internal fun ReadyUpdateBar() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    ReadyUpdateBar(AppUpdater.updates, InstallWindow.editors, hiddenVersion) {
        scope.launch { AppUpdater.run(context, AppUpdater.Trigger.USER) }
    }
}

@Composable
internal fun ReadyUpdateBar(
    updates: StateFlow<UpdateStatus>,
    editors: StateFlow<Int>,
    dismissed: MutableState<Long?>,
    onInstall: () -> Unit
) {
    // Progress belongs in Settings. A transfer should not recompose the main tab bar.
    val automatic = remember(updates) {
        updates.map { (it as? UpdateStatus.Ready)?.takeIf { ready -> ready.automatic } }.distinctUntilChanged()
    }
    val ready by automatic.collectAsStateWithLifecycle(initialValue = null)
    val editing by editors.collectAsStateWithLifecycle()
    val current = ready ?: return
    val release = current.release
    if (editing != 0 || dismissed.value == release.versionCode) return

    val palette = ThemeState.palette
    val accent = (palette.focusAccent ?: ThemeState.accentColor).readableOn(palette.card)
    val secondary = palette.textSecondary.readableOn(palette.card)
    @Composable fun InstallButton(modifier: Modifier = Modifier) {
        Button(
            onClick = {
                // Editor and transfer state can change between layout and the tap.
                if (editors.value == 0 && updates.value == current) onInstall()
            },
            modifier = modifier.heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = accent.swatchInk),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
        ) { Text("지금 설치", fontWeight = FontWeight.SemiBold) }
    }
    Box(
        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            Modifier.widthIn(max = 520.dp).fillMaxWidth(), color = palette.card,
            shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, accent.copy(alpha = .18f))
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)) {
                val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
                val stack = maxWidth < 294.dp * scale
                val showIcon = maxWidth >= 338.dp * scale
                Column {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (showIcon) {
                            Icon(Icons.Outlined.SystemUpdate, null, Modifier.size(22.dp), tint = accent)
                            Spacer(Modifier.width(10.dp))
                        }
                        Column(Modifier.weight(1f).padding(end = 6.dp)
                            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                            Text("업데이트 v${release.versionName}", color = palette.textPrimary,
                                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("설치할 때 앱이 잠시 닫혀요", color = secondary, style = MaterialTheme.typography.bodySmall)
                        }
                        if (!stack) InstallButton()
                        IconButton(onClick = { dismissed.value = release.versionCode }) {
                            Icon(Icons.Outlined.Close, "이 버전의 설치 안내 닫기", Modifier.size(20.dp), tint = secondary)
                        }
                    }
                    if (stack) InstallButton(Modifier.fillMaxWidth().padding(top = 4.dp, end = 10.dp))
                }
            }
        }
    }
}
