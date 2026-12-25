package com.bettertick.ui.screens.more

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bettertick.ui.screens.calendar.photos.CalendarPhotoViewModel
import com.bettertick.ui.screens.calendar.photos.DriveStorage
import com.bettertick.ui.screens.calendar.photos.ObserveDriveConnection
import com.bettertick.ui.theme.*
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun DriveStorageCard(googleEmail: String?, model: CalendarPhotoViewModel = hiltViewModel()) {
    val account = model.email ?: googleEmail ?: return
    ObserveDriveConnection(model, storageAccount = account)
    DriveStorageContent(model.storage, model.progress != null, model.message,
        account.takeUnless { it.equals(googleEmail, ignoreCase = true) }) {
        model.refresh(interactive = true, storageAccount = account)
    }
}

private fun storageSize(bytes: Long): String {
    val units = listOf("B", "KB", "MB", "GB", "TB", "PB")
    var size = bytes.toDouble()
    var unit = 0
    while (size >= 1024 && unit < units.lastIndex) {
        size /= 1024
        unit++
    }
    return String.format(Locale.KOREA, "%.2f", size).trimEnd('0').trimEnd('.') + " " + units[unit]
}

@Composable
internal fun DriveStorageContent(
    storage: DriveStorage?, loading: Boolean, message: String?, account: String?, refresh: () -> Unit
) {
    val accent = ThemeState.accentColor.readableOn(GroupedCard)
    val quiet = TextSecondary.readableOn(GroupedCard)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(GroupedCard)
        .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Google Drive", Modifier.weight(1f), color = TextPrimary,
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (storage != null || loading) {
                IconButton(onClick = refresh, enabled = !loading) {
                    Icon(Icons.Outlined.Refresh, "저장용량 새로고침", tint = accent)
                }
            } else TextButton(onClick = refresh) { Text("용량 확인", color = accent) }
        }
        if (!account.isNullOrBlank()) Text(account, color = quiet, style = MaterialTheme.typography.bodySmall)
        if (storage == null) {
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape), color = accent)
            else Text(message ?: "연결한 계정의 저장용량을 확인할 수 있어요.", color = quiet,
                style = MaterialTheme.typography.bodySmall)
        } else {
            val fraction = storage.fraction
            val total = storage.limit?.let { " / " + storageSize(it) }.orEmpty()
            val drive = storage.driveUsed
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(storageSize(storage.used) + total, Modifier.weight(1f), color = TextPrimary,
                    style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                if (fraction != null) Text("${(fraction * 100).roundToInt()}%", color = accent,
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
            if (fraction != null) {
                Spacer(Modifier.height(9.dp))
                Box(Modifier.fillMaxWidth().height(9.dp).clip(CircleShape)
                    .background(ThemeState.palette.labelFill(accent)).progressSemantics(fraction)) {
                    Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(CircleShape)
                        .background(if (drive == null) accent else accent.copy(alpha = .45f))) {
                        if (drive != null && storage.used > 0L) {
                            val share = (drive.toDouble() / storage.used).coerceIn(0.0, 1.0).toFloat()
                            Box(Modifier.fillMaxWidth(share).fillMaxHeight().background(accent))
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            val detail = if (drive == null) "Google 전체 사용량" else "Google 전체 사용량 중 Drive 파일 ${storageSize(drive)}"
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (drive != null && fraction != null) {
                    Box(Modifier.size(8.dp).background(accent, CircleShape))
                    Spacer(Modifier.width(6.dp))
                }
                Text(if (storage.limit == null) "$detail · 한도 정보 없음" else detail,
                    color = quiet, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
