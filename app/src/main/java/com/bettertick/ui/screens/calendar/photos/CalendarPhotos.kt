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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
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
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.ui.text.style.TextOverflow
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
    val groups: Map<String, PhotoGroup> = emptyMap(),
    val open: (LocalDate, String?) -> Unit
)

internal val LocalCalendarAlbum = compositionLocalOf<CalendarAlbum?> { null }

@Composable
internal fun ObserveDriveConnection(model: CalendarPhotoViewModel, storageAccount: String? = null) {
    val authorization = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        model.authorized(if (it.resultCode == Activity.RESULT_OK) it.data else null, storageAccount)
    }
    LaunchedEffect(model, storageAccount) {
        model.requests.collect {
            try {
                authorization.launch(IntentSenderRequest.Builder(it).build())
            } catch (_: Exception) { model.authorized(null, storageAccount) }
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, model, storageAccount) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) model.refresh(interactive = false, storageAccount = storageAccount)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberCalendarAlbum(model: CalendarPhotoViewModel = hiltViewModel()): CalendarAlbum {
    var openDay by rememberSaveable { mutableStateOf<String?>(null) }
    var activeGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    var preview by rememberSaveable { mutableStateOf<String?>(null) }
    ObserveDriveConnection(model)
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS), model::picked
    )
    val album = remember(model, model.photos, model.groups) {
        CalendarAlbum(model.photos.groupBy { it.date }, model::image, model.groups.associateBy { it.id }) { date, id ->
            if (openDay != date.toString()) activeGroupId = null
            openDay = date.toString()
            preview = id
        }
    }
    val date = openDay?.let(LocalDate::parse)
    if (date != null) {
        val photos = album.byDay[date].orEmpty()
        val edits = PhotoEdits(
            model.groups.filter { it.date == date }, model.progress, model.message, model::savePhoto,
            { original, details, done -> model.saveGroup(date, original, details, done) },
            model::dissolve, model::collect
        )
        val group = edits.groups.find { it.id == activeGroupId }
        val visible = if (group == null) photos else photos.filter(group::contains)
        val selected = visible.indexOfFirst { it.id == preview }
        if (selected >= 0) {
            PhotoViewer(visible, selected, album.image, onClose = { preview = null },
                onRemove = { preview = null; model.remove(it) }, edits = edits,
                onCurrent = { preview = it })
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
                        model.picking(date, group?.id)
                        try {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        } catch (_: android.content.ActivityNotFoundException) { model.pickerUnavailable() }
                    },
                    onClose = { openDay = null; preview = null },
                    edits = edits, group = group, onGroup = { activeGroupId = it; preview = null }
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
    val strip = rememberLazyListState()
    // Finishing a swipe through the thumbnails must not fling the whole agenda into tomorrow.
    // A short row that fits on screen can still pass a horizontal swipe to the day pager.
    val keepPhotoSwipe = remember(strip) {
        object : NestedScrollConnection {
            val scrollable get() = strip.canScrollBackward || strip.canScrollForward

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) =
                if (scrollable) Offset(available.x, 0f) else Offset.Zero

            override suspend fun onPostFling(consumed: Velocity, available: Velocity) =
                if (scrollable) Velocity(available.x, 0f) else Velocity.Zero
        }
    }
    LazyRow(
        modifier = Modifier.fillMaxWidth().nestedScroll(keepPhotoSwipe).padding(bottom = 10.dp),
        state = strip, horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        itemsIndexed(photos, key = { _, photo -> photo.id }) { index, photo ->
            val group = album.groups[photo.parentId]?.takeIf { it.contains(photo) }
            Box(Modifier.size(size).clip(RoundedCornerShape(14.dp))
                .background(palette.surfaceVariant).clickable { album.open(photo.date, photo.id) }) {
                SubcomposeAsyncImage(
                    model = album.image(photo),
                    contentDescription = "${photo.date.monthValue}월 ${photo.date.dayOfMonth}일 사진 ${index + 1} 크게 보기",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    error = { Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.BrokenImage, "사진을 불러오지 못했어요", Modifier.size(22.dp),
                            tint = palette.textSecondary.readableOn(palette.surfaceVariant))
                    } }
                )
                if (group != null) {
                    Icon(group.details.symbol(), group.details.name, tint = ThemeState.accentColor.readableOn(palette.surface),
                        modifier = Modifier.align(Alignment.BottomStart).padding(4.dp)
                            .background(palette.surface, RoundedCornerShape(8.dp)).padding(4.dp).size(14.dp))
                }
            }
        }
    }
}

@Composable
internal fun DayPhotoSheet(
    date: LocalDate, photos: List<CalendarPhoto>, album: CalendarAlbum,
    email: String?, connected: Boolean, progress: String?, message: String?,
    onConnect: () -> Unit, onDisconnect: () -> Unit, onPick: () -> Unit, onClose: () -> Unit,
    edits: PhotoEdits? = null, group: PhotoGroup? = null, onGroup: (String?) -> Unit = {}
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
        if (connected && edits != null) DayGroups(edits, group, photos, album, onGroup)
        val visible = if (group == null) photos else photos.filter(group::contains)
        if (visible.isNotEmpty()) key(group?.id) { PhotoStrip(visible, album) }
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
                connected && group != null && !compact -> "그룹에 사진 추가"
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
    onClose: () -> Unit, onRemove: (CalendarPhoto) -> Unit,
    edits: PhotoEdits? = null, onCurrent: (String) -> Unit = {}
) {
    val p = ThemeState.palette
    val pager = rememberPagerState(initialPage = index) { photos.size }
    var removing by remember { mutableStateOf<CalendarPhoto?>(null) }
    var editing by remember { mutableStateOf<CalendarPhoto?>(null) }
    val current = pager.currentPage.coerceIn(photos.indices)
    val photo = photos[current]
    val zoom = remember(photo.id) { PhotoZoom() }
    val scope = rememberCoroutineScope()
    val group = edits?.groups?.find { it.contains(photo) }
    LaunchedEffect(pager.settledPage, photos) {
        onCurrent(photos[pager.settledPage.coerceIn(photos.indices)].id)
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(p.background).safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, "닫기", tint = p.textPrimary) }
                Spacer(Modifier.width(48.dp))
                Text("${current + 1} / ${photos.size}", color = p.textPrimary,
                    maxLines = 1, style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                IconButton(onClick = { zoom.toggle(scope) }) {
                    if (zoom.scale > 1f) Icon(Icons.Outlined.ZoomOut, "원래 크기", tint = p.textPrimary)
                    else Icon(Icons.Outlined.ZoomIn, "사진 확대", tint = p.textPrimary)
                }
                IconButton(onClick = { removing = photo }, enabled = edits?.progress == null) {
                    Icon(Icons.Outlined.Delete, "사진 삭제", tint = p.textPrimary)
                }
            }
            HorizontalPager(state = pager, userScrollEnabled = zoom.scale == 1f, key = { photos[it].id },
                modifier = Modifier.fillMaxWidth().weight(1f)) { i ->
                val item = photos[i]
                val state = if (i == current) zoom else remember(item.id) { PhotoZoom() }
                ZoomablePhoto(image(item), item.caption.ifBlank { "사진 ${i + 1}" }, state)
            }
            if (edits != null) {
                val accent = ThemeState.accentColor.readableOn(p.background)
                Row(Modifier.fillMaxWidth().clickable(enabled = edits.progress == null,
                    onClickLabel = "사진 설명과 그룹 편집") { editing = photo }
                    .padding(horizontal = 20.dp, vertical = 12.dp).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (group != null) {
                                Icon(group.details.symbol(), null, Modifier.size(17.dp), tint = accent)
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(group?.details?.name ?: "그룹 선택", maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleSmall, color = accent)
                        }
                        Text(photo.caption.ifBlank { "사진 설명 추가" },
                            color = if (photo.caption.isBlank()) p.textSecondary.readableOn(p.background) else p.textPrimary,
                            style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Outlined.Edit, "사진 정보 편집", tint = accent)
                }
            }
        }
    }
    if (edits != null) editing?.let { PhotoEditor(it, edits) { editing = null } }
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
