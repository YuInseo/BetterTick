package com.bettertick.ui.screens.more

import com.bettertick.data.model.TaskSyncPhase
import com.bettertick.data.model.TaskSyncStatus
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.labelFill
import com.bettertick.ui.theme.GroupedBackground
import com.bettertick.ui.theme.GroupedCard
import com.bettertick.ui.theme.OverdueRed
import com.bettertick.ui.theme.TextSecondary
import com.bettertick.ui.theme.readableOn
import com.bettertick.ui.theme.controlOn

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(
    displayName: String,
    email: String,
    photoUrl: String?,
    isGoogleUser: Boolean,
    onBack: () -> Unit,
    /** Saves a new nickname; true when it worked. */
    onRename: suspend (String) -> Boolean,
    onSignOutAll: suspend () -> Unit,
    /** Deletes the account; null on success, else the reason it failed. */
    onDeleteAccount: suspend () -> String?,
    taskSync: TaskSyncStatus? = null,
    driveStorage: @Composable (String?) -> Unit = { DriveStorageCard(it) }
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var name by remember { mutableStateOf(displayName) }
    var editName by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var showDevices by remember { mutableStateOf(false) }

    if (showDevices) {
        BackHandler { showDevices = false }
        DeviceManagementScreen(onBack = { showDevices = false }, onSignOutAll = onSignOutAll)
        return
    }

    if (editName) {
        var draft by remember { mutableStateOf(name) }
        AlertDialog(
            onDismissRequest = { editName = false },
            title = { Text("닉네임") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(30) },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    enabled = draft.isNotBlank(),
                    onClick = {
                        val next = draft.trim()
                        editName = false
                        scope.launch {
                            if (onRename(next)) name = next
                            else Toast.makeText(context, "닉네임을 바꾸지 못했습니다", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) { Text("저장") }
            },
            dismissButton = { TextButton(onClick = { editName = false }) { Text("취소") } }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { if (!deleting) confirmDelete = false },
            title = { Text("계정을 삭제할까요?") },
            text = { Text("로그인 계정이 삭제되어 다시 로그인할 수 없습니다. 되돌릴 수 없습니다.") },
            confirmButton = {
                TextButton(
                    enabled = !deleting,
                    onClick = {
                        deleting = true
                        scope.launch {
                            val error = onDeleteAccount()
                            deleting = false
                            confirmDelete = false
                            if (error != null) {
                                Toast.makeText(
                                    context,
                                    "삭제하지 못했습니다. 로그아웃 후 다시 로그인해서 시도해 주세요.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                ) { Text("삭제", color = OverdueRed) }
            },
            dismissButton = {
                TextButton(enabled = !deleting, onClick = { confirmDelete = false }) { Text("취소") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GroupedBackground)
    ) {
        TopAppBar(
            actions = { com.bettertick.ui.header.HeaderActions("options", emptyList()) },
            title = {
                Text(
                    text = "계정",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "뒤로 가기",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = GroupedBackground)
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Profile fields card (아바타, 닉네임, 이메일, 2단계 인증, 장치 관리)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GroupedCard)
            ) {
                // 아바타 row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "아바타",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    val tint = ThemeState.accentColor
                    val fill = ThemeState.palette.labelFill(tint)
                    val fallback: @Composable () -> Unit = {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Person, null, tint = tint.controlOn(fill), modifier = Modifier.size(21.dp))
                        }
                    }
                    Box(Modifier.size(36.dp).clip(CircleShape).background(fill)) {
                        if (photoUrl.isNullOrBlank()) fallback()
                        else SubcomposeAsyncImage(
                            model = photoUrl, contentDescription = "프로필 사진",
                            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                            loading = { fallback() }, error = { fallback() }
                        )
                    }
                }

                AccountRow(
                    title = "닉네임",
                    value = name,
                    showChevron = true,
                    onClick = { editName = true }
                )

                AccountRow(
                    title = "이메일",
                    value = email,
                    showChevron = false,
                    onClick = null
                )

                AccountRow(
                    title = "장치 관리",
                    value = null,
                    showChevron = true,
                    onClick = { showDevices = true }
                )
            }

            // Google account card (only shown if user signed in with Google)
            if (isGoogleUser) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(GroupedCard)
                ) {
                    AccountRow(
                        title = "Google",
                        value = "연결됨",
                        showChevron = false,
                        onClick = null
                    )
                }
            }

            taskSync?.let { TaskSyncCard(it) }
            driveStorage(if (isGoogleUser) email else null)
            Spacer(modifier = Modifier.weight(1f))
        }

        // 계정 삭제 button (red outlined, full-width) at the bottom
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .border(
                        BorderStroke(1.dp, OverdueRed),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable { confirmDelete = true }
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "계정 삭제",
                    style = MaterialTheme.typography.bodyLarge,
                    color = OverdueRed,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountRow(
    title: String,
    value: String?,
    showChevron: Boolean,
    onClick: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, Modifier.padding(end = 12.dp), style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground)
            if (!value.isNullOrEmpty()) {
                Text(value, style = MaterialTheme.typography.bodyMedium, color = TextSecondary.readableOn(GroupedCard))
            }
        }
        if (showChevron) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = TextSecondary.controlOn(GroupedCard),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}


@Composable
internal fun TaskSyncCard(status: TaskSyncStatus) {
    val (title, detail) = when (status.phase) {
        TaskSyncPhase.CHECKING -> "확인 중" to "할 일 저장 상태를 확인하는 중이에요."
        TaskSyncPhase.LOCAL_COPY -> "기기에 저장된 내용" to "아직 서버에서 최신 내용을 확인하지 못했어요."
        TaskSyncPhase.WAITING_TO_SEND -> "전송 대기" to "아직 서버에서 확인되지 않은 기기 변경이 있어요."
        TaskSyncPhase.SERVER_CONFIRMED -> "서버 확인됨" to "이 계정의 할 일을 서버에서 확인했어요. 다른 기기의 앱 표시와는 별개예요."
        TaskSyncPhase.UNAVAILABLE -> "서버 확인 실패" to "연결을 확인해 주세요. 기기에 남은 할 일은 계속 사용할 수 있어요."
    }
    val last = remember(status.confirmedAt) {
        status.confirmedAt?.let {
            java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault())
                .format(java.time.format.DateTimeFormatter.ofPattern("M.d HH:mm"))
        }
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(GroupedCard)
        .padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("할 일 동기화", style = MaterialTheme.typography.titleMedium)
        Text(title, style = MaterialTheme.typography.bodyMedium,
            color = if (status.phase == TaskSyncPhase.UNAVAILABLE) OverdueRed.readableOn(GroupedCard)
                else MaterialTheme.colorScheme.onBackground)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        if (last != null) Text("마지막 서버 확인 $last", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}
