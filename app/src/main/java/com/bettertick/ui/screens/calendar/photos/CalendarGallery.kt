package com.bettertick.ui.screens.calendar.photos

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.readableOn
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val galleryMonth = DateTimeFormatter.ofPattern("yyyy년 M월", Locale.KOREAN)
private val galleryDate = DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN)
private val galleryWeekday = DateTimeFormatter.ofPattern("EEEE", Locale.KOREAN)

/** The grid and the pager share date order, preserving Drive's newest-first order within each day. */
@Composable
internal fun CalendarGallery(
    album: CalendarAlbum, connected: Boolean, progress: String?, message: String?,
    onRefresh: () -> Unit, onClose: () -> Unit, editsFor: (LocalDate) -> PhotoEdits,
    onRemove: (CalendarPhoto) -> Unit
) {
    val days = remember(album.byDay) { album.byDay.keys.sortedDescending() }
    val photos = remember(album.byDay) { days.flatMap { album.byDay.getValue(it) } }
    val months = remember(days) { days.groupBy { YearMonth.from(it) } }
    var preview by rememberSaveable { mutableStateOf<String?>(null) }
    val palette = ThemeState.palette
    val accent = ThemeState.accentColor.readableOn(palette.background)
    val secondary = palette.textSecondary.readableOn(palette.background)
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(palette.background).safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "전체 사진 닫기", tint = palette.textPrimary)
                }
                Text("전체 사진", Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                if (connected) {
                    if (photos.isNotEmpty()) {
                        Surface(color = palette.surface, shape = RoundedCornerShape(50)) {
                            Text("${photos.size}장", Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                color = palette.textSecondary.readableOn(palette.surface),
                                style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    IconButton(onClick = onRefresh, enabled = progress == null) {
                        Icon(Icons.Outlined.Refresh, "Drive 사진 새로고침", tint = if (progress == null) accent else secondary.copy(alpha = .55f))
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
                        Text("달력에서 + 위의 사진 버튼을 눌러 추가하세요.", Modifier.padding(top = 8.dp),
                            textAlign = TextAlign.Center, color = secondary, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else {
                if (message != null) Text(message, Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium, color = secondary)
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(76.dp),
                    modifier = Modifier.weight(1f),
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
                            val items = album.byDay.getValue(day)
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
                                PhotoThumbnail(photo, index, album, Modifier.aspectRatio(aspect)) { preview = photo.id }
                            }
                        }
                    }
                }
            }
        }
    }
    // Leave the grid mounted so closing the viewer returns to the same scroll position.
    val index = preview?.let { id -> photos.indexOfFirst { it.id == id } } ?: -1
    if (index >= 0) {
        PhotoViewer(photos, index, album.image, onClose = { preview = null },
            onRemove = { preview = null; onRemove(it) }, editsFor = editsFor,
            onCurrent = { preview = it }, onRefresh = onRefresh)
    }
}
