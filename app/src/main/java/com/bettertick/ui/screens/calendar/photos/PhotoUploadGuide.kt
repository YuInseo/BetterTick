package com.bettertick.ui.screens.calendar.photos

import android.content.SharedPreferences
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.controlOn
import com.bettertick.ui.theme.readableOn
import java.security.MessageDigest
import java.time.LocalDate
import java.util.Locale

/** Local acknowledgement for this Daydrift album and Google account. */
internal class PhotoUploadGuide(private val preferences: SharedPreferences, private val album: String) {
    private fun key(email: String): String {
        val account = email.trim().lowercase(Locale.ROOT)
        val digest = MessageDigest.getInstance("SHA-256").digest("$album:$account".toByteArray())
        return "photo-guide-v1:" + Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    fun accepted(email: String) = preferences.getBoolean(key(email), false)

    fun accept(email: String) {
        preferences.edit().putBoolean(key(email), true).apply()
    }
}

@Composable
internal fun PhotoUploadDialog(
    email: String,
    date: LocalDate,
    group: PhotoGroup?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onContinue: (() -> Unit)?
) {
    val p = ThemeState.palette
    val accent = ThemeState.accentColor.readableOn(p.surface)
    val sticker = ThemeState.styleSkin.stickerRes
    Dialog(onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), contentAlignment = Alignment.Center) {
            Surface(Modifier.widthIn(max = 420.dp).fillMaxWidth(),
                color = p.surface, contentColor = p.textPrimary, shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Column(Modifier.weight(1f, fill = false).padding(top = 12.dp, bottom = 8.dp)
                        .verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("사진 올리기", Modifier.weight(1f).semantics { heading() },
                                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            if (sticker != null && LocalDensity.current.fontScale <= 1.3f) {
                                Image(painterResource(sticker), null, Modifier.size(60.dp, 30.dp))
                            }
                        }
                        Text("한 번에 ${MAX_PHOTOS}장까지 고를 수 있어요.\n선택을 마치면 바로 업로드돼요.",
                            style = MaterialTheme.typography.bodyMedium.copy(lineBreak = LineBreak.Heading))
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(p.surfaceVariant).padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.CloudUpload, null, Modifier.size(19.dp),
                                    tint = accent.controlOn(p.surfaceVariant))
                                Spacer(Modifier.width(7.dp))
                                Text("Google Drive", color = p.textPrimary.readableOn(p.surfaceVariant),
                                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            }
                            Text(email, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium,
                                color = p.textPrimary.readableOn(p.surfaceVariant))
                            Text("Daydrift / $date / 사진들" + (group?.let { " / ${it.details.name}" } ?: ""),
                                Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall,
                                color = p.textSecondary.readableOn(p.surfaceVariant))
                        }
                        GuideLine(Icons.Outlined.PhotoLibrary, "휴대폰 원본은 그대로 남아요.\n축소본만 Drive 용량을 사용해요.")
                        GuideLine(Icons.Outlined.Info, "사진에서 읽은 촬영 시각과 대략적인 지역은 이 기기에만 저장해요. 정확한 좌표는 저장하지 않아요.")
                        GuideLine(Icons.Outlined.Devices, "사진과 설명은 같은 Daydrift와 Google 계정으로 다른 기기에서도 볼 수 있어요.")
                        GuideLine(Icons.Outlined.DeleteOutline, "지운 사진은 Drive 휴지통에 남고\n모든 기기의 달력에서 사라져요.")
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (onContinue != null) {
                            TextButton(onClick = onDismiss) {
                                Text("취소", color = p.textSecondary.readableOn(p.surface))
                            }
                        }
                        Button(onClick = onContinue ?: onDismiss, enabled = onContinue == null || !busy,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(15.dp), contentPadding = PaddingValues(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = p.surface)) {
                            Text(if (onContinue == null) "닫기" else "사진 선택", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideLine(icon: ImageVector, message: String) {
    val p = ThemeState.palette
    Row(Modifier.fillMaxWidth()) {
        Icon(icon, null, Modifier.padding(top = 1.dp).size(19.dp), tint = ThemeState.accentColor.controlOn(p.surface))
        Spacer(Modifier.width(10.dp))
        Text(message, color = p.textSecondary.readableOn(p.surface),
            style = MaterialTheme.typography.bodyMedium.copy(lineBreak = LineBreak.Heading))
    }
}
