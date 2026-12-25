package com.bettertick.ui.screens.calendar.photos

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import coil.compose.SubcomposeAsyncImage
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.readableOn
import java.time.LocalDate

internal class CalendarAlbum(
    val byDay: Map<LocalDate, List<CalendarPhoto>>,
    val image: (CalendarPhoto) -> Any?,
    val open: (LocalDate, String?) -> Unit
)

internal val LocalCalendarAlbum = compositionLocalOf<CalendarAlbum?> { null }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberCalendarAlbum(model: CalendarPhotoViewModel = hiltViewModel()): CalendarAlbum {
    var openDay by rememberSaveable { mutableStateOf<String?>(null) }
    var preview by rememberSaveable { mutableStateOf<String?>(null) }
    val authorization = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        model.authorized(if (it.resultCode == Activity.RESULT_OK) it.data else null)
    }
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS), model::picked
    )
    LaunchedEffect(model) {
        model.requests.collect {
            try {
                authorization.launch(IntentSenderRequest.Builder(it).build())
            } catch (_: Exception) { model.authorized(null) }
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, model) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) model.refresh(interactive = false)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val album = remember(model, model.photos) {
        CalendarAlbum(model.photos.groupBy { it.date }, model::image) { date, id ->
            openDay = date.toString()
            preview = id
        }
    }
    val date = openDay?.let(LocalDate::parse)
    if (date != null) {
        val photos = album.byDay[date].orEmpty()
        val selected = photos.indexOfFirst { it.id == preview }
        if (selected >= 0) {
            PhotoViewer(photos, selected, album.image, onClose = { preview = null },
                onRemove = { preview = null; model.remove(it) })
        } else {
            ModalBottomSheet(
                onDismissRequest = { openDay = null; preview = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = ThemeState.palette.surface
            ) {
                DayPhotoSheet(
                    date, photos, album, model.email, model.connected, model.progress, model.message,
                    onConnect = { model.refresh(interactive = true) },
                    onDisconnect = model::disconnect,
                    onPick = {
                        model.picking(date)
                        try {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        } catch (_: android.content.ActivityNotFoundException) { model.pickerUnavailable() }
                    },
                    onClose = { openDay = null; preview = null }
                )
            }
        }
    }
    return album
}

@Composable
internal fun PhotoStrip(photos: List<CalendarPhoto>, album: CalendarAlbum) {
    val palette = ThemeState.palette
    val size = if (LocalDensity.current.fontScale > 1.5f) 62.dp else 86.dp
    LazyRow(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        itemsIndexed(photos, key = { _, photo -> photo.id }) { index, photo ->
            SubcomposeAsyncImage(
                model = album.image(photo),
                contentDescription = "${photo.date.monthValue}월 ${photo.date.dayOfMonth}일 사진 ${index + 1} 크게 보기",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size).clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceVariant).clickable { album.open(photo.date, photo.id) },
                error = { Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.BrokenImage, "사진을 불러오지 못했어요", Modifier.size(22.dp), tint = palette.textSecondary.readableOn(palette.surfaceVariant))
                } }
            )
        }
    }
}

@Composable
internal fun DayPhotoSheet(
    date: LocalDate, photos: List<CalendarPhoto>, album: CalendarAlbum,
    email: String?, connected: Boolean, progress: String?, message: String?,
    onConnect: () -> Unit, onDisconnect: () -> Unit, onPick: () -> Unit, onClose: () -> Unit
) {
    val p = ThemeState.palette
    val ink = p.textSecondary.readableOn(p.surface)
    val accent = ThemeState.accentColor.readableOn(p.surface)
    val busy = progress != null
    val compact = LocalDensity.current.fontScale > 1.5f
    var askDisconnect by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val day = "${date.monthValue}월 ${date.dayOfMonth}일"
            Text(if (compact && connected) day else "$day 사진", Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
            if (connected) IconButton(onClick = onConnect, enabled = !busy) {
                Icon(Icons.Outlined.Refresh, "Drive 사진 새로고침", tint = accent)
            }
            IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, "닫기", tint = ink) }
        }
        Text(email ?: "Google Drive에 연결하면 다른 기기에서도 같은 날짜에 사진을 볼 수 있어요.",
            style = MaterialTheme.typography.bodyMedium, color = ink)
        Spacer(Modifier.height(16.dp))
        if (photos.isNotEmpty()) PhotoStrip(photos, album)
        else ThemeState.styleSkin.stickerRes?.let {
            Image(painterResource(it), null, Modifier.align(Alignment.CenterHorizontally)
                .padding(bottom = 16.dp).size(120.dp, 60.dp))
        }
        if (message != null) Text(message, Modifier.padding(bottom = 12.dp),
            color = MaterialTheme.colorScheme.error.readableOn(p.surface), style = MaterialTheme.typography.bodyMedium)
        Button(
            onClick = if (connected) onPick else onConnect, enabled = !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = p.surface,
                disabledContainerColor = p.surfaceVariant, disabledContentColor = p.textPrimary)
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = p.textPrimary, strokeWidth = 2.dp)
            else Icon(Icons.Outlined.AddPhotoAlternate, null, Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(progress ?: when {
                connected -> "사진 추가"
                compact -> "Drive 연결"
                else -> "Google Drive 연결"
            }, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        }
        Text("선택한 사진의 축소본을 내 드라이브의 Daydrift 폴더에 저장해요. 휴대폰 원본은 그대로 남아요.",
            Modifier.padding(top = 12.dp), color = ink, style = MaterialTheme.typography.bodySmall)
        if (email != null) TextButton(onClick = { askDisconnect = true }, enabled = !busy,
            modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("이 기기에서 연결 해제", color = ink)
        }
    }
    if (askDisconnect) AlertDialog(
        onDismissRequest = { askDisconnect = false }, containerColor = p.surface,
        title = { Text("Drive 연결을 해제할까요?") },
        text = { Text("이 기기의 달력에서만 사진이 숨겨져요. Drive 파일과 다른 기기의 연결은 유지돼요.") },
        confirmButton = { TextButton(onClick = { askDisconnect = false; onDisconnect() }) { Text("연결 해제", color = accent) } },
        dismissButton = { TextButton(onClick = { askDisconnect = false }) { Text("취소", color = p.textPrimary) } }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PhotoViewer(
    photos: List<CalendarPhoto>, index: Int, image: (CalendarPhoto) -> Any?,
    onClose: () -> Unit, onRemove: (CalendarPhoto) -> Unit
) {
    val p = ThemeState.palette
    val pager = rememberPagerState(initialPage = index) { photos.size }
    var removing by remember { mutableStateOf<CalendarPhoto?>(null) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(p.background).safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, "닫기", tint = p.textPrimary) }
                val current = pager.currentPage.coerceIn(photos.indices)
                Text("${current + 1} / ${photos.size}", color = p.textPrimary,
                    modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                IconButton(onClick = { removing = photos[current] }) {
                    Icon(Icons.Outlined.Delete, "사진 삭제", tint = p.textPrimary)
                }
            }
            HorizontalPager(state = pager, key = { photos[it].id }, modifier = Modifier.fillMaxWidth().weight(1f)) { i ->
                SubcomposeAsyncImage(model = image(photos[i]), contentDescription = "사진 ${i + 1}",
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit,
                    loading = { Box(contentAlignment = Alignment.Center) { CircularProgressIndicator(color = p.textPrimary) } },
                    error = { Box(contentAlignment = Alignment.Center) {
                        Text("사진을 열지 못했어요. Drive를 새로고침해 주세요.", color = p.textPrimary, modifier = Modifier.padding(24.dp))
                    } })
            }
        }
    }
    removing?.let { photo ->
        AlertDialog(onDismissRequest = { removing = null }, containerColor = p.surface,
            title = { Text("이 사진을 삭제할까요?") },
            text = { Text("Drive 휴지통으로 옮기면 연결된 모든 기기의 달력에서 사라져요. 휴대폰 원본은 유지돼요.") },
            confirmButton = { TextButton(onClick = { removing = null; onRemove(photo) }) {
                Text("휴지통으로 이동", color = MaterialTheme.colorScheme.error.readableOn(p.surface))
            } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("취소", color = p.textPrimary) } })
    }
}
