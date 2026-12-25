package com.bettertick.ui.screens.more

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SubdirectoryArrowRight
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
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
    val cache = model.storageFor(account) ?: return
    ObserveDriveConnection(model, storageAccount = account)
    DriveStorageContent(cache.storage, model.progress != null, model.message,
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
            val total = storage.limit?.takeIf { it > 0 }?.let { " / " + storageSize(it) }.orEmpty()
            val drive = storage.driveUsed
            val large = LocalDensity.current.fontScale > 1.3f
            val percentage: @Composable () -> Unit = {
                if (fraction != null) Text(
                    if (fraction > 0f && fraction < .01f) "<1%" else "${(fraction * 100).roundToInt()}%",
                    color = accent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (fraction == null) "Google 전체 사용량 · 한도 정보 없음" else "Google 전체 사용량",
                    Modifier.weight(1f), color = quiet, style = MaterialTheme.typography.bodySmall)
                if (large) percentage()
            }
            Spacer(Modifier.height(2.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(storageSize(storage.used) + total, Modifier.weight(1f).padding(end = 6.dp), color = TextPrimary,
                    style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                if (!large) percentage()
            }
            if (fraction != null) {
                Spacer(Modifier.height(9.dp))
                val track = ThemeState.palette.labelFill(accent)
                Box(Modifier.fillMaxWidth().height(9.dp).clip(CircleShape)
                    .background(track).progressSemantics(fraction)) {
                    Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(CircleShape)
                        .background(if (drive == null) accent.controlOn(track) else accent.copy(alpha = .6f).controlOn(track))) {
                        if (drive != null && storage.used > 0L) {
                            val share = (drive.toDouble() / storage.used).coerceIn(0.0, 1.0).toFloat()
                            Box(Modifier.fillMaxWidth(share).fillMaxHeight().background(accent.controlOn(track)))
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (drive != null) {
                UsageRow("Drive 파일", storageSize(drive), nested = false)
                Spacer(Modifier.height(6.dp))
            }
            val album = storage.daydrift
            when {
                album != null -> {
                    UsageRow("Daydrift 사진 ${album.activePhotos}장", storageSize(album.bytes), nested = drive != null)
                    if (album.trashBytes > 0L) {
                        Text("휴지통 ${storageSize(album.trashBytes)} 포함",
                            Modifier.padding(start = if (drive != null) 22.dp else 0.dp, top = 3.dp),
                            color = quiet, style = MaterialTheme.typography.bodySmall)
                    }
                }
                loading -> UsageRow("Daydrift 사진", "계산 중…", nested = drive != null)
                else -> {
                    UsageRow("Daydrift 사진", "확인 불가", nested = drive != null)
                    TextButton(onClick = refresh, modifier = Modifier.align(Alignment.End)) {
                        Text("다시 시도", color = accent)
                    }
                }
            }
            if (album != null && !loading && message != null) {
                Text("최근 확인한 용량이에요. 새로고침해 주세요.", Modifier.padding(top = 8.dp),
                    color = quiet, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UsageRow(label: String, value: String, nested: Boolean) {
    val quiet = TextSecondary.readableOn(GroupedCard)
    val accent = ThemeState.accentColor.readableOn(GroupedCard)
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically) {
        if (nested) {
            val line = MaterialTheme.typography.bodyMedium.lineHeight
            val top = with(LocalDensity.current) { ((line.toDp() - 16.dp) / 2).coerceAtLeast(0.dp) }
            Icon(Icons.Outlined.SubdirectoryArrowRight, null,
                Modifier.align(Alignment.Top).padding(top = top).size(16.dp), tint = quiet)
            Spacer(Modifier.width(6.dp))
        }
        FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, Modifier.padding(end = 8.dp), color = quiet, style = MaterialTheme.typography.bodyMedium)
            Text(value, color = if (nested) accent else TextPrimary.readableOn(GroupedCard),
                fontWeight = if (nested) FontWeight.SemiBold else FontWeight.Medium,
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}
