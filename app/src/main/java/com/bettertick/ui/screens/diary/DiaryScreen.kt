package com.bettertick.ui.screens.diary

import com.bettertick.ui.theme.DividerColor
import com.bettertick.ui.theme.TextTertiary
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.Pretendard
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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

@Composable
fun DiaryScreen(
    viewModel: DiaryViewModel = hiltViewModel()
) {
    val skin = ThemeState.styleSkin
    val cozy = skin.isCozy
    val selectedDate by viewModel.selectedDate.collectAsState()
    val currentEntry by viewModel.currentEntry.collectAsState()
    val entriesMap by viewModel.entriesMap.collectAsState()
    val draftContent by viewModel.draftContent.collectAsState()

    var displayMonth by remember { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }
    var textContent by remember(selectedDate) { mutableStateOf(currentEntry?.content.orEmpty()) }
    var selectedMood by remember(selectedDate) { mutableIntStateOf(currentEntry?.mood ?: 0) }
    var hasUnsaved by remember(selectedDate) { mutableStateOf(false) }
    var confirmDelete by remember(selectedDate) { mutableStateOf(false) }
    val saveError by viewModel.saveError.collectAsState()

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
            viewModel.saveDraft(textContent, selectedMood, selectedDate)
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val flushDraft by rememberUpdatedState(newValue = {
        if (hasUnsaved) viewModel.saveDraft(textContent, selectedMood, selectedDate)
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
                viewModel.deleteCurrentEntry(); confirmDelete = false
            }) { Text("삭제", color = com.bettertick.ui.theme.OverdueRed) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("취소") } })
    }

    val showDraftBanner = !hasUnsaved && draftContent != null &&
        (draftContent != textContent || viewModel.draftMood() != selectedMood)

    val listState = rememberLazyListState()
    LaunchedEffect(selectedDate, displayMonth) {
        if (selectedDate.year == displayMonth.year && selectedDate.month == displayMonth.month) {
            listState.animateScrollToItem((selectedDate.dayOfMonth - 1).coerceAtLeast(0))
        }
    }

    fun saveIfNeeded() {
        if (hasUnsaved && textContent.isNotBlank()) {
            viewModel.saveEntry(textContent, selectedMood, selectedDate)
            hasUnsaved = false
        } else if (hasUnsaved) {
            viewModel.saveDraft(textContent, selectedMood, selectedDate)
            hasUnsaved = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (cozy) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("일기", style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                        Spacer(Modifier.width(8.dp))
                        Text(skin.mark, fontSize = 23.sp, color = MaterialTheme.colorScheme.primary)
                    }
                    Text("하루하루, 작은 마음의 기록", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            } else Text(
                text = "일기",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            if (currentEntry != null) {
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Outlined.Delete, contentDescription = "삭제", tint = TextSecondary)
                }
            }
            if (hasUnsaved || saveError != null) {
                TextButton(enabled = textContent.isNotBlank(), onClick = {
                    viewModel.saveEntry(textContent, selectedMood, selectedDate)
                    hasUnsaved = false
                }) {
                    Text("저장", color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        if (saveError != null) Text(saveError.orEmpty(), color = com.bettertick.ui.theme.OverdueRed,
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))

        // Month navigation
        val isNotToday = selectedDate != LocalDate.now()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (cozy) 16.dp else 8.dp)
                .then(if (cozy) Modifier.clip(RoundedCornerShape(20.dp)).background(DarkCard).padding(4.dp) else Modifier),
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
                    .clickable(enabled = isNotToday) {
                        saveIfNeeded()
                        viewModel.selectDate(LocalDate.now())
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
                if (isNotToday) {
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
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            items(days) { day ->
                val isSelected = day == selectedDate
                val hasEntry = entriesMap.containsKey(day.toString())
                val isToday = day == LocalDate.now()
                val dow = when (day.dayOfWeek.value) {
                    1 -> "월"; 2 -> "화"; 3 -> "수"; 4 -> "목"
                    5 -> "금"; 6 -> "토"; else -> "일"
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(if (cozy) 18.dp else 10.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary else if (cozy) DarkCard else Color.Transparent
                        )
                        .clickable {
                            saveIfNeeded()
                            viewModel.selectDate(day)
                            displayMonth = day.withDayOfMonth(1)
                        }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .width(32.dp)
                ) {
                    Text(
                        text = dow,
                        fontSize = 10.sp,
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            day.dayOfWeek.value == 7 -> Color(0xFFE57373)
                            day.dayOfWeek.value == 6 -> Color(0xFF64B5F6)
                            else -> TextSecondary
                        }
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = day.dayOfMonth.toString(),
                        fontSize = 14.sp,
                        fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.onPrimary
                            isToday -> MaterialTheme.colorScheme.primary
                            day.dayOfWeek.value == 7 -> Color(0xFFE57373)
                            day.dayOfWeek.value == 6 -> Color(0xFF64B5F6)
                            else -> MaterialTheme.colorScheme.onBackground
                        }
                    )
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isSelected && hasEntry -> MaterialTheme.colorScheme.onPrimary
                                    hasEntry -> MaterialTheme.colorScheme.primary
                                    else -> Color.Transparent
                                }
                            )
                    )
                }
            }
        }

        if (!cozy) HorizontalDivider(color = DividerColor)

        // Date label
        val fmt = DateTimeFormatter.ofPattern("yyyy년 M월 d일 (E)", Locale.KOREAN)
        Text(
            text = if (cozy) "${skin.mark}  ${selectedDate.format(fmt)}" else selectedDate.format(fmt),
            style = if (cozy) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            color = if (cozy) MaterialTheme.colorScheme.onBackground else TextSecondary,
            modifier = Modifier.padding(start = 20.dp, top = 10.dp, bottom = 4.dp)
        )

        Text("오늘의 기분", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary,
            modifier = Modifier.padding(start = 20.dp, top = 10.dp, bottom = 6.dp))
        // Mood selector
        val moods = listOf("😶" to 0, "😔" to 1, "😐" to 2, "🙂" to 3, "😄" to 4)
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
            moods.forEach { (emoji, value) ->
                val isSel = selectedMood == value
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .semantics { contentDescription = listOf("선택 안 함", "아쉬움", "보통", "좋음", "아주 좋음")[value] }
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
                    Text(emoji, fontSize = 20.sp)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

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
                        selectedMood = viewModel.draftMood()
                        viewModel.deleteDraft()
                        hasUnsaved = true
                    }
                ) { Text("복구", style = MaterialTheme.typography.labelSmall) }
                TextButton(onClick = { viewModel.deleteDraft() }) {
                    Text("삭제", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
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
                .padding(bottom = 16.dp)
                .clip(RoundedCornerShape(if (cozy) 24.dp else 18.dp))
                .background(DarkCard)
                .then(if (cozy) Modifier.border(1.dp, DividerColor, RoundedCornerShape(24.dp)) else Modifier)
                .padding(16.dp)
        ) {
            if (cozy) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("오늘의 한 페이지", fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary)
                    Text(skin.mark + "  " + skin.mark, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = DividerColor)
                Spacer(Modifier.height(10.dp))
            }
            BasicTextField(
                value = textContent,
                onValueChange = {
                    textContent = it
                    hasUnsaved = true
                },
                modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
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
