package com.bettertick.ui.screens.diary

import android.app.Activity
import android.content.ContextWrapper
import android.os.Build
import android.view.ViewTreeObserver
import android.view.WindowManager.LayoutParams
import androidx.compose.ui.platform.LocalView
import com.bettertick.ui.theme.DividerColor
import com.bettertick.ui.theme.TextTertiary
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.SkinHeaderInk
import com.bettertick.ui.theme.saturdayInk
import com.bettertick.ui.theme.sundayInk
import com.bettertick.ui.theme.Pretendard
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.material.icons.outlined.Add
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import com.bettertick.data.model.DiaryEntry
import com.bettertick.ui.theme.DarkSurface
import com.bettertick.ui.theme.skinHeader
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bettertick.ui.theme.DarkBackground
import com.bettertick.ui.theme.DarkCard
import com.bettertick.ui.theme.TextSecondary
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Keep the editor anchored to the visible window, even on hosts that pan or resize during IME animation. */
@Composable
private fun Modifier.diaryKeyboardViewport(): Modifier {
    val view = LocalView.current
    val density = LocalDensity.current
    val ime = WindowInsets.ime
    var pan by remember(view) { mutableIntStateOf(0) }
    var resized by remember(view) { mutableIntStateOf(0) }
    DisposableEffect(view, ime, density) {
        val window = generateSequence(view.context) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>().firstOrNull()?.window
        val original = window?.attributes?.softInputMode ?: 0
        // Android 9–10 need resize for the compatibility IME insets.
        @Suppress("DEPRECATION")
        val adjustment = if (Build.VERSION.SDK_INT >= 30) LayoutParams.SOFT_INPUT_ADJUST_NOTHING
            else LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        val mode = (original and LayoutParams.SOFT_INPUT_MASK_ADJUST.inv()) or adjustment
        window?.setSoftInputMode(mode)
        // Compose coordinates alone cannot see a translation of the entire Android view.
        // Measure the host, never the editor that we are repositioning.
        val location = IntArray(2)
        view.getLocationOnScreen(location)
        var restingTop = location[1]
        var restingHeight = view.height
        val observer = view.viewTreeObserver
        val listener = ViewTreeObserver.OnPreDrawListener {
            val keyboard = ime.getBottom(density)
            view.getLocationOnScreen(location)
            if (keyboard == 0) {
                restingTop = location[1]
                restingHeight = view.height
            }
            pan = (restingTop - location[1]).coerceIn(0, keyboard)
            resized = (restingHeight - view.height).coerceIn(0, keyboard)
            true
        }
        observer.addOnPreDrawListener(listener)
        onDispose {
            if (observer.isAlive) observer.removeOnPreDrawListener(listener)
            if (window != null && window.attributes.softInputMode == mode) {
                window.attributes = window.attributes.apply { softInputMode = original }
                window.setSoftInputMode(original)
            }
        }
    }
    return offset { IntOffset(0, pan) }
        .consumeWindowInsets(PaddingValues(bottom = with(density) { resized.toDp() }))
        .imePadding()
}

@Composable
fun DiaryScreen(
    viewModel: DiaryViewModel = hiltViewModel(),
    onQuickAdd: () -> Unit
) {
    val selectedDate by viewModel.selectedDate.collectAsState()
    val currentEntry by viewModel.currentEntry.collectAsState()
    val entriesMap by viewModel.entriesMap.collectAsState()
    val draftContent by viewModel.draftContent.collectAsState()

    val saveError by viewModel.saveError.collectAsState()
    DiaryPage(selectedDate, currentEntry, entriesMap, draftContent, if (draftContent == null) 0 else viewModel.draftMood(), saveError,
        viewModel::saveDraft, viewModel::saveEntry, viewModel::selectDate, viewModel::deleteDraft,
        viewModel::deleteCurrentEntry, onQuickAdd)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DiaryPage(
    selectedDate: LocalDate,
    currentEntry: DiaryEntry?,
    entriesMap: Map<String, DiaryEntry>,
    draftContent: String?,
    draftMood: Int,
    saveError: String?,
    saveDraft: (String, Int, LocalDate) -> Unit,
    saveEntry: (String, Int, LocalDate) -> Unit,
    selectDate: (LocalDate) -> Unit,
    deleteDraft: () -> Unit,
    deleteCurrentEntry: () -> Unit,
    onQuickAdd: () -> Unit
) {
    val skin = ThemeState.styleSkin
    val cozy = skin.isCozy
    val compact = LocalConfiguration.current.screenWidthDp < 360 || LocalDensity.current.fontScale > 1.15f
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0 ||
        WindowInsets.imeAnimationTarget.getBottom(LocalDensity.current) > 0
    val accent = MaterialTheme.colorScheme.primary
    val fmt = remember { DateTimeFormatter.ofPattern("yyyy년 M월 d일 (E)", Locale.KOREAN) }
    val shortDate = remember { DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREAN) }
    var displayMonth by remember { mutableStateOf(selectedDate.withDayOfMonth(1)) }
    var textContent by remember(selectedDate) { mutableStateOf(currentEntry?.content.orEmpty()) }
    var selectedMood by remember(selectedDate) { mutableIntStateOf(currentEntry?.mood ?: 0) }
    var hasUnsaved by remember(selectedDate) { mutableStateOf(false) }
    var confirmDelete by remember(selectedDate) { mutableStateOf(false) }

    LaunchedEffect(selectedDate, currentEntry) {
        // Cache/server emissions must not replace edits still being typed.
        if (!hasUnsaved) {
            textContent = currentEntry?.content.orEmpty()
            selectedMood = currentEntry?.mood ?: 0
        }
    }

    // Capture the day in the effect; leaving the tab also flushes immediately.
    LaunchedEffect(selectedDate, textContent, selectedMood, hasUnsaved) {
        if (hasUnsaved) {
            delay(700)
            saveDraft(textContent, selectedMood, selectedDate)
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val flushDraft by rememberUpdatedState(newValue = {
        if (hasUnsaved) saveDraft(textContent, selectedMood, selectedDate)
    })
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) flushDraft()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { flushDraft(); lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    if (confirmDelete) {
        AlertDialog(onDismissRequest = { confirmDelete = false },
            title = { Text("이 날의 일기를 삭제할까요?") },
            text = { Text("삭제한 일기는 되돌릴 수 없어요.") },
            confirmButton = { TextButton(onClick = {
                hasUnsaved = false
                deleteCurrentEntry(); confirmDelete = false
            }) { Text("삭제", color = com.bettertick.ui.theme.OverdueRed) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("취소") } })
    }

    val showDraftBanner = !hasUnsaved && draftContent != null &&
        (draftContent != textContent || draftMood != selectedMood)

    val listState = rememberLazyListState()
    LaunchedEffect(selectedDate, displayMonth, typing) {
        if (typing) return@LaunchedEffect
        if (selectedDate.year == displayMonth.year && selectedDate.month == displayMonth.month) {
            listState.animateScrollToItem((selectedDate.dayOfMonth - (if (cozy) 4 else 1)).coerceAtLeast(0))
        }
    }

    fun saveIfNeeded() {
        if (hasUnsaved && textContent.isNotBlank()) {
            saveEntry(textContent, selectedMood, selectedDate)
            hasUnsaved = false
        } else if (hasUnsaved) {
            saveDraft(textContent, selectedMood, selectedDate)
            hasUnsaved = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .diaryKeyboardViewport()
            .then(if (cozy) Modifier.background(
                Brush.verticalGradient(listOf(accent.copy(alpha = .035f), Color.Transparent, Color.Transparent))
            ) else Modifier)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("diary-header")
                .skinHeader()
                .padding(horizontal = 16.dp, vertical = if (cozy) 8.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (cozy) {
                Column(Modifier.weight(1f)) {
                    Text(if (typing) selectedDate.format(fmt) else "일기",
                        style = if (typing) MaterialTheme.typography.titleSmall else MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold, color = SkinHeaderInk)
                    if (!typing) Text(if (compact) "나의 작은 기록" else "하루하루, 작은 마음의 기록", style = MaterialTheme.typography.bodySmall,
                        maxLines = 1, color = TextSecondary)
                }
                if (!typing && !hasUnsaved && saveError == null) {
                    DiaryBunny(skin, if (compact) Modifier.size(68.dp, 38.dp) else Modifier.size(94.dp, 52.dp))
                }
                if (!typing) IconButton(onClick = onQuickAdd) {
                    Box(Modifier.size(34.dp).background(DarkSurface, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Add, contentDescription = "할 일 추가", tint = accent)
                    }
                }
            } else Text(
                text = if (typing) selectedDate.format(fmt) else "일기",
                style = if (typing) MaterialTheme.typography.titleSmall else MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            if (currentEntry != null && !typing) {
                IconButton(onClick = { confirmDelete = true }) {
                    if (cozy) {
                        Box(Modifier.size(34.dp).background(DarkSurface.copy(alpha = .78f), CircleShape),
                            contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Delete, "삭제", tint = TextSecondary, modifier = Modifier.size(20.dp))
                        }
                    } else Icon(Icons.Outlined.Delete, "삭제", tint = TextSecondary)
                }
            }
            if (hasUnsaved || saveError != null) {
                TextButton(enabled = textContent.isNotBlank(), onClick = {
                    saveEntry(textContent, selectedMood, selectedDate)
                    hasUnsaved = false
                }) {
                    Text("저장", color = if (cozy) SkinHeaderInk else accent)
                }
            }
        }

        if (cozy && !typing) Spacer(Modifier.height(10.dp))
        if (saveError != null) Text(saveError.orEmpty(), color = com.bettertick.ui.theme.OverdueRed,
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))

        // Keep the writing area and save controls visible above the keyboard.
        if (!typing) {
            // Month navigation
            val isNotToday = selectedDate != LocalDate.now()
            val showToday = isNotToday || displayMonth != LocalDate.now().withDayOfMonth(1)
            Column(if (cozy) Modifier.padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(22.dp)).background(DarkSurface)
                .padding(top = 2.dp, bottom = 5.dp) else Modifier) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { displayMonth = displayMonth.minusMonths(1) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Outlined.ChevronLeft, "이전 달", tint = TextSecondary, modifier = Modifier.size(20.dp))
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = showToday) {
                                saveIfNeeded()
                                selectDate(LocalDate.now())
                                displayMonth = LocalDate.now().withDayOfMonth(1)
                            }
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = displayMonth.format(DateTimeFormatter.ofPattern("yyyy년 M월")),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        if (showToday) {
                            Text(
                                text = "오늘로 돌아가기",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(
                        onClick = { displayMonth = displayMonth.plusMonths(1) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Outlined.ChevronRight, "다음 달", tint = TextSecondary, modifier = Modifier.size(20.dp))
                    }
                }

                // Day strip
                val days = remember(displayMonth) {
                    (1..displayMonth.lengthOfMonth()).map { displayMonth.withDayOfMonth(it) }
                }
                val sunday = if (cozy) ThemeState.palette.sundayInk else Color(0xFFE57373)
                val saturday = if (cozy) ThemeState.palette.saturdayInk else Color(0xFF64B5F6)
                LazyRow(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = if (cozy) 6.dp else 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (cozy) 0.dp else 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = if (cozy) 2.dp else 4.dp)
                ) {
                    items(days) { day ->
                        val isSelected = day == selectedDate
                        val key = day.toString()
                        val editing = currentEntry?.takeIf { isSelected && it.dateStr == key }
                        val entry = editing ?: entriesMap[key]
                        val moodId = if (isSelected && (hasUnsaved || editing != null)) selectedMood
                            else entry?.mood ?: 0
                        val mood = if (moodId > 0) diaryMoods.getOrNull(moodId) else null
                        val isToday = day == LocalDate.now()
                        val dow = when (day.dayOfWeek.value) {
                            1 -> "월"; 2 -> "화"; 3 -> "수"; 4 -> "목"
                            5 -> "금"; 6 -> "토"; else -> "일"
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .then(if (cozy) Modifier.fillParentMaxWidth(1f / 7f).padding(horizontal = 2.dp) else Modifier)
                                .clip(RoundedCornerShape(if (cozy) 16.dp else 10.dp))
                                .background(
                                    when {
                                        cozy && isSelected -> DarkCard
                                        cozy -> Color.Transparent
                                        isSelected -> accent
                                        else -> Color.Transparent
                                    }
                                )
                                .then(if (cozy && isSelected) Modifier.border(1.dp, accent.copy(.5f), RoundedCornerShape(16.dp)) else Modifier)
                                .testTag("diary-day-$key")
                                .semantics {
                                    selected = isSelected
                                    if (mood != null) stateDescription = "기분 ${mood.label}"
                                    else if (entry != null) stateDescription = "일기 있음"
                                }
                                .clickable {
                                    saveIfNeeded()
                                    selectDate(day)
                                    displayMonth = day.withDayOfMonth(1)
                                }
                                .padding(horizontal = if (cozy) 1.dp else 6.dp, vertical = 5.dp)
                                .then(if (cozy) Modifier else Modifier.width(32.dp))
                        ) {
                            Text(
                                text = dow,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                color = when {
                                    cozy && isSelected -> accent
                                    isSelected -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                    day.dayOfWeek.value == 7 -> sunday
                                    day.dayOfWeek.value == 6 -> saturday
                                    else -> TextSecondary
                                }
                            )
                            Spacer(Modifier.height(1.dp))
                            Text(
                                text = day.dayOfMonth.toString(),
                                fontSize = 14.sp,
                                lineHeight = 19.sp,
                                fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    cozy && isSelected -> accent
                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                    isToday -> MaterialTheme.colorScheme.primary
                                    day.dayOfWeek.value == 7 -> sunday
                                    day.dayOfWeek.value == 6 -> saturday
                                    else -> MaterialTheme.colorScheme.onBackground
                                }
                            )
                            // Reserve the same space on every day so scrolling never shifts the editor.
                            Box(Modifier.size(23.dp), contentAlignment = Alignment.Center) {
                                when {
                                    mood != null && cozy -> MoodSticker(moodId, mood.fill, isSelected, Modifier.fillMaxSize())
                                    mood != null -> Text(mood.emoji, fontSize = 15.sp, lineHeight = 20.sp,
                                        maxLines = 1, modifier = Modifier.clearAndSetSemantics {})
                                    entry != null -> Box(Modifier.size(4.dp).background(
                                        if (isSelected && !cozy) MaterialTheme.colorScheme.onPrimary else accent,
                                        CircleShape
                                    ))
                                }
                            }
                        }
                    }
                }

            }
            if (!cozy) HorizontalDivider(color = DividerColor)

            // Date label
            if (cozy) {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(skin.mark, color = accent, fontSize = 17.sp)
                    Spacer(Modifier.width(6.dp))
                    // The year is already above the strip, unless the user is browsing another month.
                    val sameYear = selectedDate.year == displayMonth.year
                    Text(selectedDate.format(if (compact && sameYear) shortDate else fmt), style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isNotToday) "이날의 기분" else "오늘의 기분", fontSize = 12.sp, color = TextSecondary)
                }
            } else {
                Text(selectedDate.format(fmt), style = MaterialTheme.typography.bodySmall, color = TextSecondary,
                    modifier = Modifier.padding(start = 20.dp, top = 10.dp, bottom = 4.dp))
                Text("오늘의 기분", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary,
                    modifier = Modifier.padding(start = 20.dp, top = 10.dp, bottom = 6.dp))
            }
            // Mood selector
            if (cozy) {
                CozyMoodPicker(selectedMood) { value ->
                    selectedMood = value
                    hasUnsaved = true
                }
            } else Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                diaryMoods.forEachIndexed { value, mood ->
                    val isSel = selectedMood == value
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .semantics { contentDescription = mood.description }
                            .clip(CircleShape)
                            .background(
                                if (isSel) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                else Color.Transparent
                            )
                            .border(
                                width = if (isSel) 1.5.dp else 0.dp,
                                color = if (isSel) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable {
                                selectedMood = value
                                hasUnsaved = true
                            }
                    ) {
                        Text(mood.emoji, fontSize = 20.sp)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
        }

        // Draft restore banner
        if (showDraftBanner) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "임시저장된 내용이 있습니다",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        textContent = draftContent!!
                        selectedMood = draftMood
                        deleteDraft()
                        hasUnsaved = true
                    }
                ) { Text("복구", style = MaterialTheme.typography.labelSmall) }
                TextButton(onClick = { deleteDraft() }) {
                    Text("삭제", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }

        if (!cozy) Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (hasUnsaved) "작성 중 · 자동 임시저장" else "나의 기록", fontSize = 11.sp, color = TextSecondary)
            Text("${textContent.length}자", fontSize = 11.sp, color = TextTertiary)
        }
        // Writing area
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = if (cozy) 5.dp else 0.dp, bottom = 16.dp)
                .then(if (cozy) Modifier.shadow(3.dp, RoundedCornerShape(24.dp),
                    ambientColor = accent.copy(.3f), spotColor = accent.copy(.3f)) else Modifier)
                .clip(RoundedCornerShape(if (cozy) 24.dp else 18.dp))
                .background(if (cozy) DarkSurface else DarkCard)
                .then(if (cozy) Modifier.diaryPaper(accent, typing)
                    .border(1.dp, DividerColor.copy(.75f), RoundedCornerShape(24.dp)) else Modifier)
                .padding(horizontal = 16.dp)
                .padding(top = if (cozy && !typing) 0.dp else 16.dp, bottom = 16.dp)
        ) {
            if (cozy && !typing) {
                Row(Modifier.fillMaxWidth()) {
                    Text(when {
                        hasUnsaved -> "작성 중 · 자동 임시저장"
                        selectedDate == LocalDate.now() -> "오늘의 한 페이지"
                        else -> "이날의 한 페이지"
                    }, modifier = Modifier.weight(1f).padding(top = 14.dp, bottom = 10.dp),
                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = accent)
                    Text("${textContent.length}자", fontSize = 11.sp, color = TextTertiary,
                        modifier = Modifier.padding(top = 15.dp, end = 12.dp))
                    DiaryBookmark(Modifier.width(20.dp).height(32.dp))
                }
                DiaryPerforation(Modifier.fillMaxWidth().height(1.dp))
                Spacer(Modifier.height(10.dp))
            }
            // The sticker is a watermark in the unused margin. It never reserves typing space.
            var fieldHeight by remember { mutableIntStateOf(0) }
            var textHeight by remember(selectedDate, textContent) { mutableIntStateOf(Int.MAX_VALUE) }
            val density = LocalDensity.current
            val spare = fieldHeight - textHeight.coerceAtMost(fieldHeight)
            val reserve = with(density) { 84.dp.roundToPx() + if (textContent.isBlank()) 70.sp.roundToPx() else 0 }
            Box(Modifier.fillMaxWidth().weight(1f).onSizeChanged { fieldHeight = it.height }) {
                if (!typing && spare >= reserve) skin.stickerRes?.let { sticker ->
                    Image(painterResource(sticker), contentDescription = null, modifier = Modifier
                        .align(Alignment.BottomEnd).size(134.dp, 64.dp).testTag("diary-margin-sticker"))
                }
                BasicTextField(
                    value = textContent,
                    onValueChange = {
                        textContent = it
                        hasUnsaved = true
                    },
                    // BasicTextField owns the bounded scroll viewport and follows the cursor.
                    modifier = Modifier.fillMaxSize().testTag("diary-writing"),
                    onTextLayout = { textHeight = it.getLineBottom(it.lineCount - 1).toInt() },
                    textStyle = TextStyle(
                        fontFamily = if (cozy) Pretendard else null,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onBackground,
                        lineHeight = 26.sp
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    decorationBox = { inner ->
                        if (textContent.isEmpty()) {
                            Text(
                                text = if (cozy) "오늘의 작은 순간을 남겨보세요.\n기억하고 싶은 마음, 어떤 이야기든 좋아요." else "오늘은 어떤 하루였나요?\n생각이나 느낌을 자유롭게 적어보세요...",
                                style = TextStyle(
                                    fontFamily = if (cozy) Pretendard else null,
                                    fontSize = 16.sp,
                                    color = TextTertiary,
                                    lineHeight = 26.sp
                                )
                            )
                        }
                        inner()
                    }
                )
            }
        }
    }
}
