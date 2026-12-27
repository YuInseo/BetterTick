package com.bettertick.ui.screens.calendar.photos

import android.app.Activity
import android.os.Build
import android.view.WindowManager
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
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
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
    val openGallery: () -> Unit = {},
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

internal fun CalendarPhotoViewModel.editsFor(date: LocalDate) = PhotoEdits(
    groups.filter { it.date == date }, progress, message, this::savePhoto,
    { original, details, done -> saveGroup(date, original, details, done) },
    this::dissolve, this::collect
)

@Composable
internal fun rememberCalendarAlbum(model: CalendarPhotoViewModel, onOpenGallery: () -> Unit): CalendarAlbum {
    ObserveDriveConnection(model)
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS), model::picked
    )
    return rememberPhotoAlbum(
        photos = model.photos, groups = model.groups, image = model::image,
        email = model.email, connected = model.connected, progress = model.progress, message = model.message,
        uploadGuide = model.uploadGuide, onRefresh = { model.refresh(interactive = true) },
        onDisconnect = model::disconnect, onRemove = model::remove,
        onPick = { date, groupId ->
            model.picking(date, groupId)
            try {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            } catch (_: android.content.ActivityNotFoundException) { model.pickerUnavailable() }
        },
        editsFor = model::editsFor, onOpenGallery = onOpenGallery
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberPhotoAlbum(
    photos: List<CalendarPhoto>, groups: List<PhotoGroup>, image: (CalendarPhoto) -> Any?,
    email: String?, connected: Boolean, progress: String?, message: String?,
    uploadGuide: PhotoUploadGuide, onRefresh: () -> Unit, onDisconnect: () -> Unit,
    onRemove: (CalendarPhoto) -> Unit, onPick: (LocalDate, String?) -> Unit,
    editsFor: (LocalDate) -> PhotoEdits, onOpenGallery: () -> Unit = {}
): CalendarAlbum {
    var openDay by rememberSaveable { mutableStateOf<String?>(null) }
    var activeGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    var preview by rememberSaveable { mutableStateOf<String?>(null) }
    val showGallery by rememberUpdatedState(onOpenGallery)
    val album = remember(image, photos, groups) {
        CalendarAlbum(photos.groupBy { it.date }, image, groups.associateBy { it.id },
            openGallery = {
                openDay = null
                activeGroupId = null
                preview = null
                showGallery()
            }) { date, id ->
            if (openDay != date.toString()) activeGroupId = null
            // Only the photo button opens the day sheet. An agenda thumbnail opens the viewer directly.
            if (id == null) openDay = date.toString()
            preview = id
        }
    }
    val date = openDay?.let(LocalDate::parse) ?: preview?.let { id -> photos.find { it.id == id }?.date }
    if (date != null) {
        val dayPhotos = album.byDay[date].orEmpty()
        val edits = editsFor(date)
        val group = edits.groups.find { it.id == activeGroupId }
        val visible = if (group == null) dayPhotos else dayPhotos.filter(group::contains)
        val selected = visible.indexOfFirst { it.id == preview }
        if (selected >= 0) {
            PhotoViewer(visible, selected, album.image, onClose = { preview = null },
                onRemove = {
                    // Show Drive progress and any errors even when viewing directly from the calendar.
                    openDay = date.toString()
                    preview = null
                    onRemove(it)
                }, editsFor = { edits }, onCurrent = { preview = it },
                onRefresh = { openDay = date.toString(); onRefresh() })
        } else {
            // Keep the activity's pending result alive while the system picker is on top.
            com.bettertick.update.ProtectEditFromUpdate()
            ModalBottomSheet(
                onDismissRequest = { openDay = null; preview = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = ThemeState.palette.surface
            ) {
                DayPhotoSheet(
                    date, dayPhotos, album, email, connected, progress, message,
                    onConnect = onRefresh,
                    onDisconnect = onDisconnect,
                    onPick = { onPick(date, group?.id) },
                    onClose = { openDay = null; preview = null },
                    uploadGuide = uploadGuide, edits = edits, group = group, onGroup = { activeGroupId = it; preview = null }
                )
            }
        }
    }
    return album
}

@Composable
internal fun PhotoStrip(photos: List<CalendarPhoto>, album: CalendarAlbum, allowDaySwipe: Boolean = false) {
    val size = if (LocalDensity.current.fontScale > 1.5f) 62.dp else 86.dp
    val strip = rememberLazyListState()
    // Finishing a swipe through the thumbnails must not fling the whole agenda into tomorrow.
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
        // Even without overflow LazyRow can consume touch slop before the day pager's
        // draggable sees it. Only let the agenda strip own a swipe when it can scroll.
        userScrollEnabled = !allowDaySwipe || strip.canScrollBackward || strip.canScrollForward,
        state = strip, horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        itemsIndexed(photos, key = { _, photo -> photo.id }) { index, photo ->
            PhotoThumbnail(photo, index, album, Modifier.size(size)) {
                album.open(photo.date, photo.id)
            }
        }
    }
}

@Composable
internal fun PhotoThumbnail(
    photo: CalendarPhoto, index: Int, album: CalendarAlbum, modifier: Modifier, open: () -> Unit
) {
    val palette = ThemeState.palette
    val group = album.groups[photo.parentId]?.takeIf { it.contains(photo) }
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(palette.surfaceVariant).clickable(onClick = open)) {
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

private enum class UploadPrompt { FIRST_UPLOAD, HELP }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DayPhotoSheet(
    date: LocalDate, photos: List<CalendarPhoto>, album: CalendarAlbum,
    email: String?, connected: Boolean, progress: String?, message: String?,
    onConnect: () -> Unit, onDisconnect: () -> Unit, onPick: () -> Unit, onClose: () -> Unit,
    uploadGuide: PhotoUploadGuide, edits: PhotoEdits? = null, group: PhotoGroup? = null, onGroup: (String?) -> Unit = {}
) {
    val p = ThemeState.palette
    val ink = p.textSecondary.readableOn(p.surface)
    val accent = ThemeState.accentColor.readableOn(p.surface)
    val busy = progress != null
    val compact = LocalDensity.current.fontScale > 1.5f
    val account = email?.takeIf { connected && it.isNotBlank() }
    var prompt by rememberSaveable(account, date, group?.id) { mutableStateOf<UploadPrompt?>(null) }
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
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = album.openGallery, contentPadding = PaddingValues(horizontal = 2.dp)) {
                Icon(Icons.Outlined.PhotoLibrary, null, Modifier.size(19.dp), tint = accent)
                Spacer(Modifier.width(7.dp))
                Text("전체 사진", color = accent)
            }
            if (account != null) TextButton(onClick = { prompt = UploadPrompt.HELP },
                contentPadding = PaddingValues(horizontal = 2.dp)) {
                Icon(Icons.Outlined.Info, null, Modifier.size(19.dp), tint = ink)
                Spacer(Modifier.width(7.dp))
                Text("업로드 안내", color = ink)
            }
        }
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
            onClick = {
                when {
                    account == null -> onConnect()
                    uploadGuide.accepted(account) -> onPick()
                    else -> prompt = UploadPrompt.FIRST_UPLOAD
                }
            }, enabled = !busy,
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
        Text(if (connected) "선택을 마치면 사진 사본이 Drive에 바로 올라가요."
            else "선택한 사진의 축소본을 내 드라이브의 Daydrift 폴더에 저장해요. 휴대폰 원본은 그대로 남아요.",
            Modifier.padding(top = 12.dp), color = ink, style = MaterialTheme.typography.bodySmall)
        if (email != null) TextButton(onClick = { askDisconnect = true }, enabled = !busy,
            modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("이 기기에서 연결 해제", color = ink)
        }
    }
    if (prompt != null && account != null) {
        fun confirmUpload() {
            if (busy || prompt != UploadPrompt.FIRST_UPLOAD) return
            prompt = null
            uploadGuide.accept(account)
            onPick()
        }
        PhotoUploadDialog(account, date, group, busy, onDismiss = { prompt = null },
            onContinue = if (prompt == UploadPrompt.FIRST_UPLOAD) ::confirmUpload else null)
    }
    if (askDisconnect) AlertDialog(
        onDismissRequest = { askDisconnect = false }, containerColor = p.surface,
        title = { Text("Drive 연결을 해제할까요?") },
        text = { Text("이 기기의 달력에서만 사진이 숨겨져요. Drive 파일과 다른 기기의 연결은 유지돼요.") },
        confirmButton = { TextButton(onClick = { askDisconnect = false; onDisconnect() }) { Text("연결 해제", color = accent) } },
        dismissButton = { TextButton(onClick = { askDisconnect = false }) { Text("취소", color = p.textPrimary) } }
    )
}

@Composable
internal fun PhotoViewer(
    photos: List<CalendarPhoto>, index: Int, image: (CalendarPhoto) -> Any?,
    onClose: () -> Unit, onRemove: (CalendarPhoto) -> Unit,
    editsFor: ((LocalDate) -> PhotoEdits)? = null, onCurrent: (String) -> Unit = {},
    onRefresh: (() -> Unit)? = null
) {
    if (photos.isEmpty()) return
    val ids = remember(photos) { photos.map { it.id } }
    var removing by remember(photos) { mutableStateOf<CalendarPhoto?>(null) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    // Compose 1.6 caps non-platform-width dialogs at screenHeightDp (excluding system bars).
    // Use the actual window bounds from PhotoWindow instead.
    Dialog(onDismissRequest = onClose, properties = DialogProperties(decorFitsSystemWindows = false)) {
        PhotoWindow()
        // Keep the pager count and item keys on the same snapshot. A refresh can prepend
        // or remove files while the dialog is open. The parent resolves the new index by ID.
        key(ids) {
            PhotoPages(photos, index.coerceIn(photos.indices), image, onClose, editsFor, onCurrent,
                onRefresh, askRemove = { removing = it }, edit = { editingId = it.id })
        }
    }
    val editing = editingId?.let { id -> photos.firstOrNull { it.id == id } }
    if (editsFor != null && editing != null) {
        PhotoEditor(editing, editsFor(editing.date)) { editingId = null }
    }
    removing?.let { photo ->
        PhotoRemovalDialog(photo, image(photo), busy = editsFor?.invoke(photo.date)?.progress != null,
            onDismiss = { removing = null }, onConfirm = { removing = null; onRemove(photo) })
    }
}

@Composable
private fun PhotoRemovalDialog(
    photo: CalendarPhoto, image: Any?, busy: Boolean, onDismiss: () -> Unit, onConfirm: () -> Unit
) {
    val p = ThemeState.palette
    val date = photo.date
    val dateBreak = if (LocalDensity.current.fontScale > 1.35f) "\n" else " "
    val accent = ThemeState.accentColor.readableOn(p.surface)
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = p.surface, tonalElevation = 0.dp,
        modifier = Modifier.padding(16.dp).widthIn(max = 380.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = {
            Text("사진을 지울까요?", color = p.textPrimary,
                style = MaterialTheme.typography.titleLarge.copy(lineBreak = LineBreak.Heading))
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SubcomposeAsyncImage(image, "삭제할 사진", contentScale = ContentScale.Crop,
                        modifier = Modifier.size(58.dp).clip(RoundedCornerShape(13.dp)).background(p.surfaceVariant),
                        error = { Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.BrokenImage, null, tint = p.textSecondary.readableOn(p.surfaceVariant))
                        } })
                    Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${date.year}년$dateBreak${date.monthValue}월 ${date.dayOfMonth}일", color = accent,
                            style = MaterialTheme.typography.titleSmall.copy(lineBreak = LineBreak.Heading))
                        if (photo.caption.isNotBlank()) Text(photo.caption, color = p.textPrimary,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text("모든 기기의 달력에서 사라지고 Drive 휴지통으로 이동해요. 휴대폰 원본은 그대로 남아요.",
                    style = MaterialTheme.typography.bodyMedium.copy(lineBreak = LineBreak.Heading),
                    color = p.textSecondary.readableOn(p.surface))
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error.readableOn(p.surface))) {
                Text("휴지통으로 이동")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소", color = p.textPrimary) } }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhotoPages(
    photos: List<CalendarPhoto>, index: Int, image: (CalendarPhoto) -> Any?,
    onClose: () -> Unit, editsFor: ((LocalDate) -> PhotoEdits)?, onCurrent: (String) -> Unit,
    onRefresh: (() -> Unit)?, askRemove: (CalendarPhoto) -> Unit, edit: (CalendarPhoto) -> Unit
) {
    val pager = rememberPagerState(initialPage = index) { photos.size }
    val current = pager.currentPage.coerceIn(photos.indices)
    val photo = photos[current]
    val edits = editsFor?.invoke(photo.date)
    val zoom = remember(photo.id) { PhotoZoom() }
    val scope = rememberCoroutineScope()
    val group = edits?.groups?.find { it.contains(photo) }
    LaunchedEffect(pager.settledPage) {
        onCurrent(photos[pager.settledPage.coerceIn(photos.indices)].id)
    }
    val shadow = with(LocalDensity.current) { Shadow(Color.Black, Offset(0f, 0.5.dp.toPx()), 1.35.dp.toPx()) }
    val label = MaterialTheme.typography.titleSmall.copy(shadow = shadow)
    // Fit and zoom against the whole window. Only the controls need safe insets.
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(state = pager, userScrollEnabled = zoom.scale == 1f, key = { photos[it].id },
            modifier = Modifier.fillMaxSize()) { i ->
            val item = photos[i]
            val state = if (i == current) zoom else remember(item.id) { PhotoZoom() }
            ZoomablePhoto(image(item), item.caption.ifBlank { "사진 ${i + 1}" }, state,
                onRefresh = onRefresh?.let { refresh -> { onClose(); refresh() } })
        }
        // Android draws the clock in white, without the shadows used by the controls.
        val statusHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        if (statusHeight > 0.dp) {
            Spacer(Modifier.fillMaxWidth().height(statusHeight + 16.dp).background(
                Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.6f),
                    0.44f to Color.Black.copy(alpha = 0.46f), 1f to Color.Transparent)
            ))
        }
        Row(Modifier.align(Alignment.TopCenter).fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { PhotoIcon(Icons.Outlined.Close, "닫기") }
            Spacer(Modifier.width(48.dp))
            Text("${current + 1} / ${photos.size}", color = Color.White,
                maxLines = 1, style = label,
                modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            if (zoom.ready) IconButton(onClick = { zoom.toggle(scope) }) {
                if (zoom.scale > 1f) PhotoIcon(Icons.Outlined.ZoomOut, "원래 크기")
                else PhotoIcon(Icons.Outlined.ZoomIn, "사진 확대")
            } else Spacer(Modifier.width(48.dp))
            IconButton(onClick = { askRemove(photo) }, enabled = edits?.progress == null) {
                PhotoIcon(Icons.Outlined.Delete, "사진 삭제")
            }
        }
        val capture = photo.capture?.label
        if (edits != null || capture != null) {
            val accent = lerp(ThemeState.accentColor, Color.White, 0.7f)
            // Keep the extra line outside the edit target: swipes and pinch gestures
            // over read-only metadata still go to the full-window photo.
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .then(if (capture == null) Modifier else Modifier.background(Brush.verticalGradient(
                    0f to Color.Transparent, .14f to Color.Black.copy(alpha = .66f),
                    1f to Color.Black.copy(alpha = .76f)
                )))
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            ) {
                if (edits != null) {
                    Row(Modifier.fillMaxWidth()
                        .clickable(enabled = edits.progress == null,
                            onClickLabel = "사진 설명과 그룹 편집") { edit(photo) }
                        .padding(horizontal = 20.dp).padding(top = if (capture == null) 12.dp else 20.dp,
                            bottom = if (capture == null) 12.dp else 5.dp).heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (group != null) {
                                    PhotoIcon(group.details.symbol(), null, Modifier.size(17.dp), tint = accent)
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(group?.details?.name ?: "그룹 선택", maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    style = label, color = accent)
                            }
                            Text(photo.caption.ifBlank { "사진 설명 추가" }, color = Color.White,
                                style = MaterialTheme.typography.bodyLarge.copy(shadow = shadow),
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        PhotoIcon(Icons.Outlined.Edit, "사진 정보 편집", tint = accent)
                    }
                } else if (photo.caption.isNotBlank()) {
                    Text(photo.caption, Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 5.dp),
                        color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (capture != null) PhotoCaptureLabel(capture, Color.White, Modifier.padding(
                    start = 20.dp, end = 20.dp, bottom = 12.dp,
                    top = if (edits == null && photo.caption.isBlank()) 16.dp else 0.dp
                ), maxLines = 2)
            }
        }
    }
}

// This window belongs to the viewer dialog. The calendar keeps its own system bar style.
@Composable
private fun PhotoWindow() {
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window ?: return
    LaunchedEffect(window) {
        window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) setFitInsetsTypes(0)
        }
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
    }
}

@Composable
private fun PhotoIcon(
    icon: ImageVector, description: String?, modifier: Modifier = Modifier, tint: Color = Color.White
) {
    val painter = rememberVectorPainter(icon)
    val shade = remember { ColorFilter.tint(Color.Black.copy(alpha = 0.55f)) }
    // Follow the glyph so bright images stay legible without a filled toolbar or button.
    Icon(painter, description, modifier.drawBehind {
        val edge = 0.7.dp.toPx()
        with(painter) {
            translate(left = -edge) { draw(size, colorFilter = shade) }
            translate(left = edge) { draw(size, colorFilter = shade) }
            translate(top = -edge) { draw(size, colorFilter = shade) }
            translate(top = edge) { draw(size, colorFilter = shade) }
        }
    }, tint)
}
