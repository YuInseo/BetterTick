package com.bettertick.ui.screens.calendar.photos

import com.bettertick.ui.header.HeaderAction
import com.bettertick.ui.header.HeaderActions
import com.bettertick.ui.header.HeaderTool
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.labelFill
import com.bettertick.ui.theme.readableOn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val galleryMonth = DateTimeFormatter.ofPattern("yyyy년 M월", Locale.KOREAN)
private val galleryDate = DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN)
private val galleryWeekday = DateTimeFormatter.ofPattern("EEEE", Locale.KOREAN)

private enum class GalleryLayout { MONTH, DATE, ALBUM }

/** Both layouts use the same descending photo list, with month and optional day headers. */
private fun galleryScrollIndex(photos: List<CalendarPhoto>, id: String, dates: Boolean): Int {
    var index = 0
    var previous: LocalDate? = null
    for (photo in photos) {
        val day = photo.date
        if (previous == null || previous.month != day.month || previous.year != day.year) index++
        if (dates && previous != day) index++
        if (photo.id == id) return index
        index++
        previous = day
    }
    return 0
}

/** The grid and the pager share date order, preserving Drive's newest-first order within each day. */
@Composable
internal fun CalendarGallery(
    album: CalendarAlbum, connected: Boolean, progress: String?, message: String?,
    onRefresh: () -> Unit, onClose: () -> Unit, editsFor: (LocalDate) -> PhotoEdits,
    onRemove: (CalendarPhoto) -> Unit, addDate: LocalDate? = null
) {
    val photos = remember(album.byDay) { album.byDay.toSortedMap(reverseOrder()).values.flatten() }
    val indices = remember(album.byDay) {
        buildMap { album.byDay.values.forEach { images -> images.forEachIndexed { i, p -> put(p.id, i) } } }
    }
    val collections = remember(photos, album.groups) { galleryCollections(photos, album.groups) }
    var albumTab by rememberSaveable { mutableStateOf(false) }
    var selectedKey by rememberSaveable { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var details by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var preview by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = collections.firstOrNull { it.key == selectedKey }
    val visible = remember(photos, selected, album.groups, query) {
        matchingGalleryPhotos(selected?.photos ?: photos, album.groups, query)
    }
    LaunchedEffect(visible, preview) {
        if (preview != null && visible.none { it.id == preview }) preview = null
    }
    val back = {
        when {
            search -> { search = false; query = "" }
            selectedKey != null -> { selectedKey = null; albumTab = true }
            albumTab -> albumTab = false
            else -> onClose()
        }
    }
    val palette = ThemeState.palette
    val accent = ThemeState.accentColor.readableOn(palette.background)
    val secondary = palette.textSecondary.readableOn(palette.background)
    BackHandler(enabled = preview == null && !menu, onBack = back)
    val layout = when {
        albumTab && !search -> GalleryLayout.ALBUM
        details -> GalleryLayout.DATE
        else -> GalleryLayout.MONTH
    }
    val monthState = rememberLazyGridState()
    val dateState = rememberLazyGridState()
    val albumState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    fun switchTo(next: GalleryLayout) {
        // Keep the same picture in view when moving between the two grid densities.
        if (next != layout && next != GalleryLayout.ALBUM && layout != GalleryLayout.ALBUM) {
            val from = if (details) dateState else monthState
            val target = if (details) monthState else dateState
            val first = from.layoutInfo.visibleItemsInfo.firstNotNullOfOrNull {
                (it.key as? String)?.takeIf { key -> key.startsWith("photo-") }?.removePrefix("photo-")
            }
            val index = if (first == null || from.firstVisibleItemIndex == 0) 0
                else galleryScrollIndex(visible, first, next == GalleryLayout.DATE)
            scope.launch { target.scrollToItem(index) }
        }
        if (next == layout || next == GalleryLayout.ALBUM) selectedKey = null
        albumTab = next == GalleryLayout.ALBUM
        if (!albumTab) details = next == GalleryLayout.DATE
    }

    val keyboard = LocalSoftwareKeyboardController.current
    val openPhoto: (CalendarPhoto) -> Unit = { keyboard?.hide(); preview = it.id }
    Column(Modifier.fillMaxSize().background(palette.background).safeDrawingPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (addDate != null && !search && selectedKey == null && !albumTab) {
                IconButton(onClick = { album.open(addDate, null) }) {
                    Icon(Icons.Outlined.AddPhotoAlternate, "${addDate.format(galleryDate)} 사진 추가 및 관리", tint = accent)
                }
            } else {
                IconButton(onClick = back) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack,
                        if (search || selectedKey != null || albumTab) "뒤로 가기" else "전체 사진 닫기", tint = palette.textPrimary)
                }
            }
            if (search) {
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { focus.requestFocus() }
                OutlinedTextField(query, { query = it }, Modifier.weight(1f).focusRequester(focus),
                    singleLine = true, placeholder = { Text("날짜, 설명, 앨범 검색") },
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                            Icon(Icons.Outlined.Close, "검색어 지우기")
                        }
                    })
            } else {
                Text(selected?.title ?: if (albumTab) "앨범" else "전체 사진",
                    Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box {
                    HeaderActions("photos", buildList {
                        if (connected) add(HeaderAction(HeaderTool.REFRESH, enabled = progress == null, glyph = {
                            Icon(Icons.Outlined.Refresh, "Drive 사진 새로고침",
                                tint = if (progress == null) accent else secondary.copy(alpha = .55f))
                        }, onClick = onRefresh))
                        if (photos.isNotEmpty()) {
                            add(HeaderAction(HeaderTool.PHOTO_SEARCH) { search = true })
                            if (!albumTab) add(HeaderAction(HeaderTool.PHOTO_LAYOUT) { menu = true })
                        }
                    }, tint = palette.textPrimary)
                    if (photos.isNotEmpty() && !albumTab) {
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text(if (details) "월별로 보기" else "날짜별로 보기") },
                                onClick = {
                                    switchTo(if (details) GalleryLayout.MONTH else GalleryLayout.DATE)
                                    menu = false
                                })
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = palette.divider)
        if (progress != null) LinearProgressIndicator(Modifier.fillMaxWidth(), color = accent)
        if (photos.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                ThemeState.styleSkin.stickerRes?.let {
                    Image(painterResource(it), null, Modifier.size(140.dp, 76.dp))
                }
                val empty = if (connected) "달력에 올린 사진이 아직 없어요" else "Google Drive에서 달력 사진을 불러와요"
                if (progress == null && message != null) {
                    Text(message, Modifier.padding(vertical = 8.dp), textAlign = TextAlign.Center,
                        color = secondary, style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(progress ?: empty, textAlign = TextAlign.Center,
                        color = palette.textPrimary, style = MaterialTheme.typography.titleMedium)
                }
                if (progress == null && (!connected || message != null)) {
                    TextButton(onClick = onRefresh) {
                        Text(if (connected) "다시 시도" else "Google Drive 연결", color = accent)
                    }
                } else if (progress == null) {
                    if (addDate != null) TextButton(onClick = { album.open(addDate, null) }) {
                        Text("${addDate.format(galleryDate)} 사진 추가", color = accent)
                    }
                }
            }
        } else {
            if (message != null) Text(message, Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyMedium, color = secondary)
            val pages = Modifier.weight(1f).fillMaxWidth().testTag("gallery-pages")
            Crossfade(targetState = layout, animationSpec = tween(180), label = "photo layout",
                modifier = if (search) pages else pages.photoPageSwipe { direction ->
                    val next = GalleryLayout.entries.getOrNull(layout.ordinal + direction)
                    if (next != null) switchTo(next)
                    else if (direction < 0) back()
                }) { page ->
                when {
                    page == GalleryLayout.ALBUM -> GalleryAlbumGrid(collections, album, albumState, Modifier.fillMaxSize()) {
                        selectedKey = it.key
                        albumTab = false
                    }
                    visible.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("검색 결과가 없어요", color = secondary)
                    }
                    page == GalleryLayout.DATE -> GalleryDateGrid(visible, indices, album, dateState, Modifier.fillMaxSize(), openPhoto)
                    else -> GalleryMosaic(visible, indices, album, monthState, Modifier.fillMaxSize(), openPhoto)
                }
            }
            if (!search) GalleryTabs(layout, addDate != null, ::switchTo)
        }
    }
    // Leave the grid mounted so closing the viewer returns to the same scroll position.
    val index = preview?.let { id -> visible.indexOfFirst { it.id == id } } ?: -1
    if (index >= 0) {
        PhotoViewer(visible, index, album.image, onClose = { preview = null },
            onRemove = { preview = null; onRemove(it) }, editsFor = editsFor,
            onCurrent = { preview = it }, onRefresh = onRefresh)
    }
}


@Composable
private fun GalleryDateGrid(
    visible: List<CalendarPhoto>, indices: Map<String, Int>, album: CalendarAlbum,
    state: LazyGridState, modifier: Modifier, openPhoto: (CalendarPhoto) -> Unit
) {
    val palette = ThemeState.palette
    val secondary = palette.textSecondary.readableOn(palette.background)
    val days = remember(visible) { visible.groupBy { it.date } }
    val months = remember(days) { days.keys.groupBy { YearMonth.from(it) } }
    LazyVerticalGrid(
        state = state,
        columns = GridCells.Adaptive(76.dp),
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        months.forEach { (month, monthDays) ->
            item(key = "month-$month", span = { GridItemSpan(maxLineSpan) }) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(month.format(galleryMonth), Modifier.semantics { heading() },
                        color = secondary, style = MaterialTheme.typography.labelMedium)
                    HorizontalDivider(Modifier.weight(1f), color = palette.divider)
                }
            }
            monthDays.forEach { day ->
                val items = days.getValue(day)
                item(key = "date-$day", span = { GridItemSpan(maxLineSpan) }) {
                    Row(Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom) {
                        Text(buildAnnotatedString {
                            append(day.format(galleryDate))
                            append(" ")
                            withStyle(SpanStyle(color = secondary, fontWeight = FontWeight.Normal)) {
                                append(day.format(galleryWeekday))
                            }
                        }, Modifier.weight(1f).semantics { heading() },
                            color = palette.textPrimary,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold)
                        Text("${items.size}장", color = secondary,
                            style = MaterialTheme.typography.labelMedium)
                    }
                }
                itemsIndexed(items, key = { _, photo -> "photo-${photo.id}" },
                    span = { _, _ ->
                        GridItemSpan(if (items.size == 1) minOf(2, maxLineSpan) else 1)
                    }
                ) { index, photo ->
                    val aspect = if (items.size == 1) 1.55f else 1f
                    PhotoThumbnail(photo, indices[photo.id] ?: index, album, Modifier.aspectRatio(aspect)) { openPhoto(photo) }
                }
            }
        }
    }
}

@Composable
private fun GalleryMosaic(
    photos: List<CalendarPhoto>, indices: Map<String, Int>, album: CalendarAlbum,
    state: LazyGridState, modifier: Modifier, open: (CalendarPhoto) -> Unit
) {
    val palette = ThemeState.palette
    val months = remember(photos) { photos.groupBy { YearMonth.from(it.date) } }
    LazyVerticalGrid(columns = GridCells.Adaptive(52.dp), state = state, modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        months.forEach { (month, entries) ->
            item(key = "month-$month", span = { GridItemSpan(maxLineSpan) }) {
                Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(month.format(galleryMonth), Modifier.weight(1f).semantics { heading() },
                        color = palette.textPrimary, style = MaterialTheme.typography.titleMedium)
                    Text("${entries.size}장", color = palette.textSecondary.readableOn(palette.background),
                        style = MaterialTheme.typography.labelMedium)
                }
            }
            items(entries, key = { "photo-${it.id}" }) { photo ->
                val ordinal = (indices[photo.id] ?: 0) + 1
                GalleryCover(photo, album, "${photo.date.monthValue}월 ${photo.date.dayOfMonth}일 사진 $ordinal 크게 보기",
                    Modifier.aspectRatio(1f).clickable { open(photo) })
            }
        }
    }
}

@Composable
private fun GalleryCover(photo: CalendarPhoto, album: CalendarAlbum, label: String?, modifier: Modifier) {
    val palette = ThemeState.palette
    val model = remember(photo, album.image) { album.image(photo) }
    var broken by remember(photo, model) { mutableStateOf(model == null) }
    Box(modifier.background(palette.surface), contentAlignment = Alignment.Center) {
        AsyncImage(model, label, Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
            onSuccess = { broken = false }, onError = { broken = true })
        if (broken) Icon(Icons.Outlined.BrokenImage, "사진을 불러오지 못했어요", Modifier.size(22.dp),
            tint = palette.textSecondary.readableOn(palette.surface))
    }
}

@Composable
private fun GalleryAlbumGrid(
    albums: List<GalleryCollection>, album: CalendarAlbum, state: LazyGridState, modifier: Modifier, open: (GalleryCollection) -> Unit
) {
    val palette = ThemeState.palette
    val groups = remember(albums) { albums.groupBy { it.key.startsWith("group-") } }
    LazyVerticalGrid(columns = GridCells.Adaptive(136.dp), state = state, modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        groups.forEach { (named, entries) ->
            item(key = "section-$named", span = { GridItemSpan(maxLineSpan) }) {
                Text(if (named) "사진 그룹" else "월별 앨범", Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleSmall, color = palette.textSecondary.readableOn(palette.background))
            }
            items(entries, key = { it.key }) { entry ->
                Column(Modifier.clip(RoundedCornerShape(14.dp)).background(palette.surface)
                    .clickable(role = Role.Button) { open(entry) }) {
                    GalleryCover(entry.photos.first(), album, null, Modifier.fillMaxWidth().aspectRatio(1.2f))
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
                        Text(entry.title, color = palette.textPrimary, style = MaterialTheme.typography.titleSmall,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("${entry.photos.size}장", color = palette.textSecondary.readableOn(palette.surface),
                            style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryTabs(layout: GalleryLayout, inCalendar: Boolean, onSelect: (GalleryLayout) -> Unit) {
    val p = ThemeState.palette
    val accent = ThemeState.accentColor
    HorizontalDivider(color = p.divider)
    Row(Modifier.fillMaxWidth().background(p.surface).padding(horizontal = 18.dp, vertical = 6.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GalleryLayout.entries.forEach { page ->
            val selected = page == layout
            val label = when (page) {
                GalleryLayout.MONTH -> if (inCalendar) "월별" else "사진"
                GalleryLayout.DATE -> "날짜별"
                GalleryLayout.ALBUM -> "앨범"
            }
            val fill = if (selected) p.labelFill(accent) else p.surface
            val ink = (if (selected) accent else p.textSecondary).readableOn(fill)
            Row(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp))
                .background(fill).selectable(selected = selected, role = Role.Tab, onClick = { onSelect(page) })
                .padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically) {
                val glyph = when (page) {
                    GalleryLayout.MONTH -> Icons.Outlined.Photo
                    GalleryLayout.DATE -> Icons.Outlined.CalendarMonth
                    GalleryLayout.ALBUM -> Icons.Outlined.PhotoLibrary
                }
                if (LocalDensity.current.fontScale <= 1.1f) {
                    Icon(glyph, null, Modifier.size(20.dp), tint = ink)
                    Spacer(Modifier.width(6.dp))
                }
                Text(label, color = ink, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
