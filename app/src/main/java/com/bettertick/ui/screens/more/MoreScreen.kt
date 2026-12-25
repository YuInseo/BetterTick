package com.bettertick.ui.screens.more

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewWeek
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.bettertick.ui.theme.GroupedBackground
import com.bettertick.ui.theme.GroupedCard
import com.bettertick.ui.theme.OverdueRed
import com.bettertick.ui.theme.PlannerTitle
import com.bettertick.ui.theme.TextPrimary
import com.bettertick.ui.theme.TextSecondary
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.controlOn
import com.bettertick.ui.theme.labelFill
import com.bettertick.ui.theme.readableOn
import com.bettertick.ui.theme.skinHeader
import com.bettertick.update.AppUpdater
import com.bettertick.update.AutoUpdates
import com.bettertick.ui.screens.calendar.OptionSwitchRow
import com.bettertick.ui.screens.tasks.LeavePrefs
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    userName: String,
    userPhotoUrl: String?,
    onSignOut: () -> Unit,
    onNavigateToAppearance: () -> Unit,
    onNavigateToTabBar: () -> Unit,
    onNavigateToWidgets: () -> Unit,
    onNavigateToAccount: () -> Unit,
    onNavigateToSmartLists: () -> Unit = {},
    onNavigateToDateTime: () -> Unit = {},
    onNavigateToSounds: () -> Unit = {},
    onNavigateToGeneral: () -> Unit = {},
    onOpenCategory: (SettingsCategory) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmSignOut by remember { mutableStateOf(false) }
    var updateStatus by remember { mutableStateOf<String?>(null) }
    var updateFailure by remember { mutableStateOf<String?>(null) }
    updateFailure?.let { message -> UpdateFailureDialog(message) { updateFailure = null } }
    var automatic by remember { mutableStateOf(AutoUpdates.read(context)) }
    val currentVersion = remember { AppUpdater.currentVersionName(context) }
    val skin = ThemeState.styleSkin
    if (confirmSignOut) {
        AlertDialog(onDismissRequest = { confirmSignOut = false },
            title = { Text("로그아웃할까요?") },
            text = { Text("계정에 다시 로그인하면 동기화된 기록을 이어서 볼 수 있어요.") },
            containerColor = GroupedCard,
            confirmButton = {
                TextButton(onClick = {
                    confirmSignOut = false
                    onSignOut()
                }) { Text("로그아웃", color = OverdueRed.readableOn(GroupedCard)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) {
                    Text("취소", color = ThemeState.accentColor.readableOn(GroupedCard))
                }
            }
        )
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GroupedBackground)
    ) {
        TopAppBar(
            modifier = Modifier.skinHeader(),
            title = { PlannerTitle("설정") },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = if (skin.isCozy) Color.Transparent else GroupedBackground
            )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (LocalDensity.current.fontScale > 1.3f) 12.dp else 16.dp)
                .padding(top = if (skin.isCozy) 12.dp else 2.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            SettingsCard { ProfileRow(userName, userPhotoUrl, onNavigateToAccount) }
            SettingsCard {
                SettingsItem(Icons.Outlined.Tune, "일반", onNavigateToGeneral, showDivider = false,
                    subtitle = "시작 화면 · 할 일 · 메모")
            }

            SettingsSectionLabel("회사와 근무")
            SettingsCard {
                SettingsItem(Icons.Outlined.Apartment, SettingsCategory.WORKPLACES.title,
                    { onOpenCategory(SettingsCategory.WORKPLACES) }, showDivider = false,
                    subtitle = LeavePrefs.workplaceOn(java.time.LocalDate.now())?.name ?: "현재 근무지 없음")
                SettingsItem(Icons.Outlined.BeachAccess, SettingsCategory.LEAVE.title,
                    { onOpenCategory(SettingsCategory.LEAVE) }, subtitle = "지급 기준 · 이월")
                SettingsItem(Icons.Outlined.AccountBalanceWallet, SettingsCategory.PAY.title,
                    { onOpenCategory(SettingsCategory.PAY) })
                SettingsItem(Icons.Outlined.ViewAgenda, SettingsCategory.SHIFTS.title,
                    { onOpenCategory(SettingsCategory.SHIFTS) })
            }

            SettingsSectionLabel("화면과 목록")
            SettingsCard {
                SettingsItem(
                    Icons.Outlined.Palette, "외관", onNavigateToAppearance, showDivider = false,
                    appearance = if (skin.isCozy) skin.label else ThemeState.themeName
                )
                SettingsItem(Icons.Outlined.Colorize, SettingsCategory.COLORS.title, { onOpenCategory(SettingsCategory.COLORS) })
                SettingsItem(Icons.Outlined.ViewWeek, "탭 바", onNavigateToTabBar)
                SettingsItem(Icons.Outlined.AutoAwesome, "스마트 목록", onNavigateToSmartLists)
                SettingsItem(Icons.Outlined.Widgets, "위젯", onNavigateToWidgets)
            }
            SettingsSectionLabel("일정과 알림")
            SettingsCard {
                SettingsItem(Icons.Outlined.AccessTime, "날짜 & 시간", onNavigateToDateTime, showDivider = false)
                SettingsItem(Icons.Outlined.MusicNote, "사운드 & 알림", onNavigateToSounds)
            }
            SettingsSectionLabel("앱 관리")
            SettingsCard {
                AutomaticUpdateOptions(automatic) { options ->
                    options.save(context)
                    automatic = options
                }
            }
            SettingsCard {
                SettingsItem(
                    Icons.Outlined.SystemUpdate, "업데이트 확인", showDivider = false,
                    subtitle = updateStatus ?: "현재 v$currentVersion",
                    checking = updateStatus != null,
                    onClick = {
                        if (updateStatus != null) return@SettingsItem
                        updateStatus = "확인 중…"
                        scope.launch {
                            try {
                                val msg = when (val o = AppUpdater.run(context, AppUpdater.Trigger.USER) { r ->
                                    updateStatus = "v${r.versionName} 다운로드 중…"
                                }) {
                                    is AppUpdater.Outcome.UpToDate ->
                                        "이미 최신 버전입니다 (설치: ${o.current} / 최신: ${o.latest})"
                                    is AppUpdater.Outcome.Failed -> {
                                        updateFailure = o.message
                                        null
                                    }
                                    AppUpdater.Outcome.Paused -> null
                                    AppUpdater.Outcome.Publishing -> AppUpdater.PUBLISHING_MESSAGE
                                    AppUpdater.Outcome.Busy -> "이미 업데이트를 받는 중이에요. 잠시만 기다려 주세요."
                                    is AppUpdater.Outcome.Ready -> "v${o.versionName} 준비됨 — 앱을 나가면 설치돼요"
                                    // Silent: the app closes and updates; else the system screen opens.
                                    is AppUpdater.Outcome.Installing ->
                                        if (AppUpdater.canInstallSilently(context)) "v${o.versionName} 설치 중 — 앱이 잠깐 닫혔다가 업데이트돼요"
                                        else null
                                }
                                if (msg != null) Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            } finally {
                                updateStatus = null
                            }
                        }
                    }
                )
            }

            SettingsCard {
                Box(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) { confirmSignOut = true }
                        .heightIn(min = 52.dp).padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("로그아웃", style = MaterialTheme.typography.bodyLarge, color = OverdueRed.readableOn(GroupedCard))
                }
            }
        }
    }
}

@Composable
internal fun AutomaticUpdateOptions(options: AutoUpdates, onUpdate: (AutoUpdates) -> Unit) {
    OptionSwitchRow(
        title = "자동 업데이트",
        subtitle = if (options.enabled) "앱을 열 때와 6시간마다 새 버전이 있으면 받아요. 기기에 따라 설치 확인이 필요해요."
            else "아래의 업데이트 확인을 눌러 직접 받을 수 있어요.",
        checked = options.enabled,
        onCheckedChange = { onUpdate(options.copy(enabled = it)) }
    )
    if (options.enabled) {
        OptionSwitchRow(
            title = "Wi-Fi에서만 자동 다운로드",
            checked = options.wifiOnly,
            onCheckedChange = { onUpdate(options.copy(wifiOnly = it)) }
        )
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(GroupedCard)) {
        content()
    }
}

@Composable
internal fun UpdateFailureDialog(message: String, onDismiss: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GroupedCard,
        title = { Text("업데이트 실패", color = TextPrimary) },
        text = {
            Text("$message\n\nGitHub에서 최신 APK를 직접 받을 수 있어요.",
                modifier = Modifier.verticalScroll(rememberScrollState()),
                color = TextSecondary.readableOn(GroupedCard))
        },
        confirmButton = {
            TextButton(onClick = {
                runCatching { uriHandler.openUri(AppUpdater.APK_URL) }
                    .onSuccess { onDismiss() }
                    .onFailure { Toast.makeText(context, "브라우저를 열 수 없어요.", Toast.LENGTH_LONG).show() }
            }) {
                Text("APK 직접 받기", color = ThemeState.accentColor.readableOn(GroupedCard))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("닫기", color = TextSecondary.readableOn(GroupedCard)) }
        }
    )
}

@Composable
private fun ProfileRow(userName: String, photoUrl: String?, onClick: () -> Unit) {
    val accent = ThemeState.accentColor
    val fill = ThemeState.palette.labelFill(accent)
    val initial = userName.trimStart().firstOrNull()?.takeIf { it.isLetterOrDigit() }
    val compact = LocalDensity.current.fontScale > 1.3f
    val fallback: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize().background(fill), contentAlignment = Alignment.Center) {
            if (initial != null) {
                Text(initial.uppercaseChar().toString(), style = MaterialTheme.typography.headlineSmall,
                    color = accent.readableOn(fill), maxLines = 1)
            } else {
                Icon(Icons.Outlined.Person, null, Modifier.size(26.dp), tint = accent.controlOn(fill))
            }
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "계정 설정 열기", onClick = onClick)
            .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(if (compact) 44.dp else 50.dp).clip(CircleShape).clearAndSetSemantics {}) {
            if (photoUrl.isNullOrBlank()) fallback()
            else SubcomposeAsyncImage(
                model = photoUrl, contentDescription = null, contentScale = ContentScale.Crop,
                loading = { fallback() }, error = { fallback() }, modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(Modifier.width(if (compact) 10.dp else 14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                userName.ifBlank { "내 계정" },
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Text("계정 · 기기 · 동기화", style = MaterialTheme.typography.bodySmall,
                color = TextSecondary.readableOn(GroupedCard))
        }
        SettingsChevron()
    }
}

@Composable
private fun SettingsItem(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    showDivider: Boolean = true,
    appearance: String? = null,
    subtitle: String? = null,
    checking: Boolean = false
) {
    val palette = ThemeState.palette
    val accent = ThemeState.accentColor
    val fill = palette.labelFill(accent)
    val stacked = LocalDensity.current.fontScale > 1.3f
    if (showDivider) HorizontalDivider(color = palette.divider, modifier = Modifier.padding(start = 60.dp, end = 14.dp))
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(enabled = !checking, role = Role.Button, onClick = onClick)
            .heightIn(min = 54.dp).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon, contentDescription = null, tint = accent.controlOn(fill),
            modifier = Modifier.size(34.dp).background(fill, RoundedCornerShape(11.dp)).padding(6.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = TextPrimary)
            if (subtitle != null) {
                Text(subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Heading),
                    color = TextSecondary.readableOn(GroupedCard),
                    maxLines = if (checking) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis)
            }
            if (stacked && appearance != null) ActiveAppearance(appearance)
        }
        if (!stacked && appearance != null) ActiveAppearance(appearance)
        Spacer(Modifier.width(6.dp))
        if (checking) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = accent.controlOn(GroupedCard)
            )
        } else SettingsChevron()
    }
}

@Composable
private fun ActiveAppearance(name: String) {
    val accent = ThemeState.accentColor
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            Modifier.size(12.dp).background(accent, CircleShape)
                .border(1.dp, accent.controlOn(GroupedCard), CircleShape)
        )
        Text(name, style = MaterialTheme.typography.labelLarge, color = accent.readableOn(GroupedCard))
    }
}

@Composable
private fun SettingsChevron() {
    Icon(Icons.Default.ChevronRight, null, tint = TextSecondary.controlOn(GroupedCard), modifier = Modifier.size(20.dp))
}

@Composable
internal fun SettingsSectionLabel(title: String) {
    Text(
        title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
        color = TextSecondary.readableOn(GroupedBackground),
        modifier = Modifier.semantics { heading() }.padding(start = 4.dp, top = 8.dp)
    )
}
