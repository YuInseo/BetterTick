package com.bettertick.ui.screens.more

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettertick.ui.theme.DarkBackground
import com.bettertick.ui.theme.TextPrimary
import com.bettertick.ui.theme.TextSecondary
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.TickBlue
import com.bettertick.ui.theme.TickDarkPalette
import com.bettertick.ui.theme.TickLightPalette
import com.bettertick.ui.theme.UserColors
import com.bettertick.ui.theme.controlOn
import com.bettertick.ui.theme.labelFill
import com.bettertick.ui.theme.readableOn
import com.bettertick.ui.theme.saturdayInk
import com.bettertick.ui.theme.sundayInk
import com.bettertick.ui.theme.swatchInk

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ColorThemeDetailScreen(
    themes: List<ThemeColor>,
    initialIndex: Int,
    onBack: () -> Unit,
    onApply: (ThemeColor) -> Unit
) {
    if (themes.isEmpty()) return
    val pagerState = rememberPagerState(initialPage = initialIndex.coerceIn(themes.indices)) { themes.size }
    val currentTheme = themes[pagerState.currentPage]
    // Each visit begins with the saved accent. Swiping away discards an unapplied pick.
    var customAccent by remember(currentTheme) { mutableStateOf<Color?>(null) }
    val isSavedTheme = currentTheme.name == ThemeState.themeName
    val savedAccent = ThemeState.colorThemeAccent.takeIf { isSavedTheme && currentTheme.hasCustomAccent }
    val accent = customAccent ?: savedAccent ?: currentTheme.accentColor
    val applied = isSavedTheme && accent == ThemeState.colorThemeAccent

    Column(Modifier.fillMaxSize().background(DarkBackground)) {
        TopAppBar(
            actions = { com.bettertick.ui.header.HeaderActions("options", emptyList()) },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = currentTheme.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (currentTheme.isPremium) {
                        Spacer(Modifier.size(6.dp))
                        Text(text = "👑", fontSize = 16.sp)
                    }
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로", tint = TextPrimary)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground)
        )

        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 26.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) { page ->
            val theme = themes[page]
            ThemePreviewCard(theme, if (page == pagerState.currentPage) accent else theme.accentColor)
        }
        if (currentTheme.hasCustomAccent) {
            CustomAccentPalette(accent, savedAccent, onSelect = { customAccent = it })
        }
        val fill = if (applied) ThemeState.palette.labelFill(accent) else accent
        val ink = if (applied) accent.readableOn(fill) else accent.swatchInk
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .fillMaxWidth()
                .clip(CircleShape)
                .background(fill)
                .then(if (applied) Modifier else Modifier.border(1.dp, accent.controlOn(DarkBackground), CircleShape))
                .clickable(enabled = !applied, role = Role.Button) {
                    onApply(currentTheme.copy(accentColor = accent))
                }
                .heightIn(min = 52.dp)
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (applied) Icon(Icons.Default.Check, null, Modifier.size(20.dp), tint = ink)
            Text(
                text = if (applied) "사용 중" else "테마 적용",
                style = MaterialTheme.typography.titleMedium,
                color = ink
            )
        }
    }
}

private val presetAccents = linkedMapOf(
    TickBlue to "파랑",
    Color(0xFFFF8C00) to "주황",
    Color(0xFF7BB7E8) to "하늘색",
    Color(0xFF22A6B3) to "청록",
    Color(0xFFF0B27A) to "살구색",
    Color(0xFFE8A5B5) to "분홍",
    Color(0xFFBB8FCE) to "라일락"
)

@Composable
private fun CustomAccentPalette(selected: Color, saved: Color?, onSelect: (Color) -> Unit) {
    val colors = remember(UserColors.colors, saved) {
        (presetAccents.keys + UserColors.colors.map { Color(it) } + listOfNotNull(saved)).toList()
    }
    val index = colors.indexOf(selected)
    val state = rememberLazyListState()
    LaunchedEffect(index) {
        val layout = state.layoutInfo
        val item = layout.visibleItemsInfo.firstOrNull { it.index == index }
        if (index >= 0 && (item == null || item.offset < layout.viewportStartOffset ||
                item.offset + item.size > layout.viewportEndOffset)) {
            state.scrollToItem((index - 2).coerceAtLeast(0))
        }
    }
    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = Modifier.fillMaxWidth().selectableGroup()
    ) {
        items(colors) { color ->
            val picked = color == selected
            val outline = color.controlOn(DarkBackground)
            val name = presetAccents[color] ?: UserColors.hex(color.toArgb())
            Box(
                modifier = Modifier.size(48.dp).clip(CircleShape)
                    .selectable(selected = picked, role = Role.RadioButton, onClick = { onSelect(color) })
                    .semantics { contentDescription = "강조색 $name" }
                    .padding(3.dp)
                    .then(if (picked) Modifier.border(2.dp, outline, CircleShape) else Modifier)
                    .padding(5.dp)
                    .background(color, CircleShape)
                    .border(1.dp, outline, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (picked) Icon(Icons.Default.Check, null, Modifier.size(20.dp), tint = color.swatchInk)
            }
        }
        item {
            val rainbow = remember { Brush.sweepGradient(presetAccents.keys.toList() + TickBlue) }
            IconButton(onClick = {
                val next = (presetAccents.keys.indexOf(selected) + 1) % presetAccents.size
                onSelect(presetAccents.keys.elementAt(next))
            }) {
                Box(
                    Modifier.size(32.dp).background(rainbow, CircleShape).padding(3.dp)
                        .background(DarkBackground, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Refresh, "다음 기본 강조색", Modifier.size(18.dp), tint = TextPrimary)
                }
            }
        }
    }
}

/** Sample April starting on Wednesday. Blank cells frame the first and last weeks. */
private val previewWeeks = (-2..32).chunked(7)
private val weekdays = listOf("일", "월", "화", "수", "목", "금", "토")

@Composable
private fun ThemePreviewCard(theme: ThemeColor, accent: Color) {
    val palette = if (theme.name == ThemeState.DARK_THEME_NAME) TickDarkPalette else TickLightPalette
    val card = theme.cardColor ?: palette.surfaceVariant
    val gradient = remember(theme) { theme.backgroundColors?.let { Brush.verticalGradient(it) } }
    // The scene backgrounds are light gradients. Check text against their darkest stop.
    val surface = remember(theme) { theme.backgroundColors?.minByOrNull { it.luminance() } ?: palette.background }
    val primary = (theme.previewTextColor ?: palette.textPrimary).readableOn(surface)
    val secondary = primary.copy(alpha = .56f).readableOn(surface)
    val dayInk = accent.swatchInk
    val outline = accent.controlOn(surface)
    val shape = RoundedCornerShape(22.dp)

    BoxWithConstraints(
        Modifier.fillMaxSize().padding(vertical = 6.dp).clip(shape)
            .then(
                if (gradient != null) Modifier.background(gradient)
                else Modifier.background(palette.background).border(1.dp, palette.divider, shape)
            )
            .padding(horizontal = 14.dp)
    ) {
        // Keep all seven dates inside the illustration, even when the host uses 200% type.
        val diameter = (maxWidth / 7 - 2.dp).coerceIn(1.dp, 34.dp)
        val numberSize = with(LocalDensity.current) { minOf(14.sp.toDp(), diameter * .53f).toSp() }
        val labelSize = with(LocalDensity.current) { minOf(12.sp.toDp(), diameter * .46f).toSp() }
        val previewHeight = maxHeight
        // Allow for the five weeks, header, footer and the scaled type in the sample list.
        val footerHeight = if (theme.cityLandmark == null) 44.dp else 80.dp
        val compact = previewHeight < 320.dp + footerHeight + with(LocalDensity.current) { 100.sp.toDp() }
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .heightIn(min = previewHeight).padding(vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "4월", style = MaterialTheme.typography.titleLarge, color = primary,
                        fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
                    )
                    Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(20.dp), tint = secondary)
                    Spacer(Modifier.size(12.dp))
                    Icon(Icons.Outlined.MoreVert, null, Modifier.size(20.dp), tint = secondary)
                }
                Spacer(Modifier.height(14.dp))
                val sunday = palette.sundayInk.readableOn(surface)
                val saturday = palette.saturdayInk.readableOn(surface)
                Row(Modifier.fillMaxWidth()) {
                    weekdays.forEachIndexed { day, name ->
                        Text(
                            name,
                            fontSize = labelSize,
                            lineHeight = labelSize * 1.3f,
                            color = when (day) { 0 -> sunday; 6 -> saturday; else -> secondary },
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                previewWeeks.forEach { week ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
                        week.forEachIndexed { day, date ->
                            val selected = date == 15
                            val badge = RoundedCornerShape(11.dp)
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                Box(
                                    modifier = Modifier.size(diameter).then(
                                        if (selected) Modifier.testTag("preview-date-${theme.name}")
                                            .background(accent, badge).border(1.dp, outline, badge)
                                        else Modifier
                                    ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (date in 1..30) {
                                        Text(
                                            text = date.toString(),
                                            color = when {
                                                selected -> dayInk
                                                day == 0 -> sunday
                                                day == 6 -> saturday
                                                else -> primary
                                            },
                                            fontSize = numberSize,
                                            lineHeight = numberSize * 1.2f,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!compact) {
                Column(
                    modifier = Modifier.padding(vertical = 12.dp).fillMaxWidth()
                        .background(card, RoundedCornerShape(16.dp)).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val ink = primary.readableOn(card)
                    Text("4월 15일 수요일", style = MaterialTheme.typography.titleSmall, color = ink)
                    PreviewTask("팀 회의 준비", ink, accent, card)
                    PreviewTask("화분에 물 주기", ink, accent, card)
                    PreviewTask("아침 산책", ink, accent, card, completed = true)
                }
            }

            // Reserve a separate area for the art so it can never cover dates or tasks.
            val landmark = theme.cityLandmark
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = if (landmark == null) Alignment.CenterVertically else Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (landmark != null) {
                    CityLandmarkIllustration(landmark, accent, Modifier.weight(1f).height(footerHeight))
                } else if (compact) {
                    Box(
                        Modifier.weight(1f).background(card, RoundedCornerShape(14.dp)).padding(12.dp)
                    ) {
                        PreviewTask("아침 산책", primary.readableOn(card), accent, card, completed = true)
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                val fabShape = RoundedCornerShape(14.dp)
                Box(
                    Modifier.size(44.dp).background(accent, fabShape).border(1.dp, outline, fabShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Add, null, Modifier.size(22.dp), tint = dayInk)
                }
            }
            theme.description?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = secondary, modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}

@Composable
private fun PreviewTask(text: String, ink: Color, accent: Color, card: Color, completed: Boolean = false) {
    val outline = accent.controlOn(card)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.size(16.dp).border(1.5.dp, outline, CircleShape)
                .background(if (completed) accent else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (completed) Icon(Icons.Default.Check, null, Modifier.size(12.dp), tint = accent.swatchInk)
        }
        Text(
            text,
            color = if (completed) ink.copy(alpha = .6f).readableOn(card) else ink,
            style = MaterialTheme.typography.bodyMedium,
            textDecoration = if (completed) TextDecoration.LineThrough else null
        )
    }
}
