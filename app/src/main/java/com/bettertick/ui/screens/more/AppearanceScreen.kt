package com.bettertick.ui.screens.more

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettertick.R
import com.bettertick.ui.theme.GroupedBackground
import com.bettertick.ui.theme.GroupedCard
import com.bettertick.ui.theme.StyleSkin
import com.bettertick.ui.theme.TextSecondary
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.TickBlue
import com.bettertick.ui.theme.controlOn
import com.bettertick.ui.theme.readableOn
import com.bettertick.ui.theme.skinHeader

data class ThemeColor(
    val name: String,
    val colors: List<Color>,
    val accentColor: Color = Color.Unspecified,
    // City / scene themes override the preview card with a full-bleed gradient.
    // Default themes leave these null and fall back to GroupedCard.
    val backgroundColors: List<Color>? = null,
    val cardColor: Color? = null,
    val previewTextColor: Color? = null,
    // Vector silhouette drawn onto the preview card (replaces emoji).
    val cityLandmark: CityLandmark? = null,
    val isPremium: Boolean = false,
    // Shows a row of accent-color swatches below the preview — user can pick
    // any palette color and it becomes the applied accent. Used by 어둠.
    val hasCustomAccent: Boolean = false,
    // Description text shown below the preview card. Used by 재료 너.
    val description: String? = null
)

@Composable
fun AppearanceScreen(
    onBack: () -> Unit
) {
    val tabs = listOf("테마", "아이콘", "표시")
    var selectedTab by remember { mutableIntStateOf(0) }
    val themeColors = remember {
        listOf(
            ThemeColor("기본값", listOf(Color(0xFF6E8EFB), Color(0xFF4772FA)), accentColor = TickBlue),
            ThemeColor("티얼 블루", listOf(Color(0xFF7ED6DF), Color(0xFF22A6B3)), accentColor = Color(0xFF22A6B3)),
            ThemeColor("터쿼이즈", listOf(Color(0xFF7CEBC6), Color(0xFF55E6A0)), accentColor = Color(0xFF55E6A0)),
            ThemeColor("갈대 녹색", listOf(Color(0xFFD4E09B), Color(0xFFC5D86D)), accentColor = Color(0xFFC5D86D)),
            ThemeColor("살구 노랑", listOf(Color(0xFFFAD7A0), Color(0xFFF5CBA7)), accentColor = Color(0xFFF0B27A)),
            ThemeColor("복숭아", listOf(Color(0xFFF5B7B1), Color(0xFFF1948A)), accentColor = Color(0xFFF1948A)),
            ThemeColor("라일락", listOf(Color(0xFFD7BDE2), Color(0xFFBB8FCE)), accentColor = Color(0xFFBB8FCE)),
            ThemeColor("진주색", listOf(Color(0xFFF2F3F4), Color(0xFFE5E8E8)), accentColor = Color(0xFFD5DBDB)),
            ThemeColor("자갈색", listOf(Color(0xFFBDC3C7), Color(0xFF95A5A6)), accentColor = Color(0xFF95A5A6)),
            ThemeColor(
                name = "어둠",
                colors = listOf(Color(0xFF2C2C2E), Color(0xFF121212)),
                accentColor = TickBlue,
                hasCustomAccent = true
            ),
            ThemeColor(
                name = "재료 너",
                colors = listOf(Color(0xFF81FBB8), Color(0xFF28C76F), Color(0xFF7367F0)),
                accentColor = Color(0xFF28C76F),
                isPremium = true,
                description = "매번 핸드폰 배경화면을 변경할 때마다, 당신의 Daydrift 화면도 새롭게 갱신됩니다."
            ),
            // City / scene themes — premium. Preview card shows a full gradient
            // background with a Canvas-drawn landmark silhouette at the bottom.
            ThemeColor(
                name = "베이징",
                colors = listOf(Color(0xFFC9C5F7), Color(0xFFA5A0E8)),
                accentColor = Color(0xFF5BA7E0),
                backgroundColors = listOf(Color(0xFFCFCBF4), Color(0xFFB8B4F0), Color(0xFFE89AB8)),
                cardColor = Color(0xFFF3F1FE),
                previewTextColor = Color(0xFF1A1830),
                cityLandmark = CityLandmark.BeijingPearlTower,
                isPremium = true
            ),
            ThemeColor(
                name = "런던",
                colors = listOf(Color(0xFFD8C8E0), Color(0xFFB9A8CC)),
                accentColor = Color(0xFF3B2F7E),
                backgroundColors = listOf(Color(0xFFDCCEE6), Color(0xFFC6B8D7)),
                cardColor = Color(0xFFEEE6F2),
                previewTextColor = Color(0xFF1F1A35),
                cityLandmark = CityLandmark.LondonBigBen,
                isPremium = true
            ),
            ThemeColor(
                name = "모스크바",
                colors = listOf(Color(0xFFC8E0E8), Color(0xFFB0CEDB)),
                accentColor = Color(0xFF0E4F68),
                backgroundColors = listOf(Color(0xFFD4E9F0), Color(0xFFBFDAE4)),
                cardColor = Color(0xFFEAF4F8),
                previewTextColor = Color(0xFF0F2A3A),
                cityLandmark = CityLandmark.MoscowStBasils,
                isPremium = true
            ),
            ThemeColor(
                name = "샌프란시스코",
                colors = listOf(Color(0xFFFFD0C1), Color(0xFFFFAA8A)),
                accentColor = Color(0xFFFF6D2C),
                backgroundColors = listOf(Color(0xFFFFD5C4), Color(0xFFFFB8A0)),
                cardColor = Color(0xFFFFE7DC),
                previewTextColor = Color(0xFF3A1D0F),
                cityLandmark = CityLandmark.SanFranciscoGoldenGate,
                isPremium = true
            ),
            ThemeColor(
                name = "서울",
                colors = listOf(Color(0xFFCDEDE6), Color(0xFFA5D8CC)),
                accentColor = Color(0xFF3FB7A0),
                backgroundColors = listOf(Color(0xFFD5F0E8), Color(0xFFB6E0D2)),
                cardColor = Color(0xFFEAF7F2),
                previewTextColor = Color(0xFF0F3A31),
                cityLandmark = CityLandmark.SeoulHanok,
                isPremium = true
            ),
            ThemeColor(
                name = "도쿄",
                colors = listOf(Color(0xFFFFD1DC), Color(0xFFFFA8BD)),
                accentColor = Color(0xFFE8577E),
                backgroundColors = listOf(Color(0xFFFFDCE5), Color(0xFFFFB9CC)),
                cardColor = Color(0xFFFFEEF2),
                previewTextColor = Color(0xFF3A0F1E),
                cityLandmark = CityLandmark.TokyoTower,
                isPremium = true
            )
        )
    }
    var detailTheme by remember { mutableStateOf<ThemeColor?>(null) }

    // Show detail screen when a color is tapped — preview + apply.
    // Pass the full list so the user can swipe left/right between themes.
    detailTheme?.let { theme ->
        ColorThemeDetailScreen(
            themes = themeColors,
            initialIndex = themeColors.indexOf(theme).coerceAtLeast(0),
            onBack = { detailTheme = null },
            onApply = { applied ->
                ThemeState.applyTheme(
                    name = applied.name,
                    accent = applied.accentColor,
                    dark = applied.name == ThemeState.DARK_THEME_NAME
                )
                detailTheme = null
            }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GroupedBackground)
    ) {
        // Back button + Tabs in same row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "뒤로",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = GroupedBackground,
                contentColor = MaterialTheme.colorScheme.onBackground,
                indicator = { tabPositions ->
                    if (selectedTab < tabPositions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab])
                                .padding(horizontal = 12.dp).clip(CircleShape),
                            color = ThemeState.accentColor.controlOn(GroupedBackground)
                        )
                    }
                },
                divider = {},
                modifier = Modifier.weight(1f)
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                            color = if (selectedTab == index) MaterialTheme.colorScheme.onBackground
                                else TextSecondary.readableOn(GroupedBackground),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            com.bettertick.ui.header.HeaderActions("options", emptyList())
        }

        // Content
        when (selectedTab) {
            0 -> ThemeTabContent(
                themeColors = themeColors,
                selectedTheme = ThemeState.themeName,
                onThemeSelected = { theme ->
                    detailTheme = theme
                }
            )
            1 -> PlaceholderContent("앱 아이콘 설정")
            2 -> PlaceholderContent("표시 설정")
        }
    }
}

@Composable
private fun ThemeTabContent(
    themeColors: List<ThemeColor>,
    selectedTheme: String,
    onThemeSelected: (ThemeColor) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FollowSystemRow()
        StyleSkinPanel()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(GroupedCard)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "색상 시리즈",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (ThemeState.styleSkin.isCozy) {
                Text("기본 스타일에서 쓸 강조색이에요. 캐릭터 색은 위에서 바꿔요.",
                    style = MaterialTheme.typography.bodySmall, color = TextSecondary.readableOn(GroupedCard))
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val fontScale = LocalDensity.current.fontScale
                // Allow space for the longest Korean labels without shrinking the font.
                val columns = ((maxWidth + 12.dp) / (66.dp * fontScale + 12.dp))
                    .toInt().coerceIn(2, 4)
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    themeColors.chunked(columns).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            row.forEach { theme ->
                                ThemeColorCard(
                                    theme = theme,
                                    isSelected = theme.name == selectedTheme,
                                    onClick = { onThemeSelected(theme) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FollowSystemRow() {
    val palette = ThemeState.palette
    val enabled = ThemeState.followSystemDark
    val track = ThemeState.accentColor.controlOn(GroupedCard)
    val thumb = palette.textSecondary.controlOn(palette.surfaceVariant)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(GroupedCard)
            .toggleable(enabled, role = Role.Switch, onValueChange = ThemeState::updateFollowSystemDark)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Default.DarkMode, null, Modifier.size(20.dp), tint = track)
        Text(
            text = "기기 다크 모드 연동",
            style = MaterialTheme.typography.bodyMedium.copy(lineBreak = LineBreak.Heading),
            fontWeight = FontWeight.Medium,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = enabled,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ThemeState.onAccentColor.controlOn(track),
                checkedTrackColor = track,
                uncheckedThumbColor = thumb,
                uncheckedTrackColor = palette.surfaceVariant,
                uncheckedBorderColor = thumb
            )
        )
    }
}

@Composable
private fun StyleSkinPanel() {
    val secondary = TextSecondary.readableOn(GroupedCard)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(GroupedCard).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("스타일 스킨", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground)
            Text("카드, 탭, 일기장을 한 번에 꾸며요.",
                style = MaterialTheme.typography.bodySmall.copy(lineBreak = LineBreak.Heading), color = secondary)
        }
        BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
            val compact = maxWidth < 218.dp * LocalDensity.current.fontScale
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StyleSkin.entries.chunked(if (compact) 1 else 2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { skin -> StyleSkinCard(skin, compact, Modifier.weight(1f)) }
                    }
                }
            }
        }
        if (ThemeState.styleSkin.isCozy) {
            CharacterPalettePicker()
        }
    }
}

@Composable
private fun CharacterPalettePicker() {
    val dark = ThemeState.isDark
    val active = ThemeState.paletteSkin
    val accent = ThemeState.accentColor.readableOn(GroupedCard)
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("스킨 색 조합", color = ThemeState.palette.textPrimary, style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold)
        Text("캐릭터마다 원하는 색을 따로 기억해요.", color = TextSecondary.readableOn(GroupedCard),
            style = MaterialTheme.typography.bodySmall)
        for (colors in StyleSkin.entries) {
            if (!colors.isCozy) continue
            val palette = colors.palette(dark)
            val picked = colors == active
            val shape = RoundedCornerShape(14.dp)
            Row(Modifier.fillMaxWidth().testTag("palette-" + colors.key).clip(shape)
                .then(if (picked) Modifier.border(1.5.dp, accent, shape) else Modifier)
                .selectable(picked, role = Role.RadioButton, onClick = { ThemeState.applyPalette(colors) })
                .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy((-5).dp)) {
                    for (swatch in listOf(palette.surfaceVariant, palette.card, requireNotNull(colors.accent(dark)))) {
                        Box(Modifier.size(22.dp).background(swatch, CircleShape)
                            .border(1.dp, palette.textPrimary.copy(alpha = .2f), CircleShape))
                    }
                }
                Text(colors.paletteLabel, Modifier.weight(1f),
                    color = if (picked) accent else ThemeState.palette.textPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (picked) FontWeight.Bold else FontWeight.Medium)
                if (picked) Icon(Icons.Default.Check, null, Modifier.size(20.dp), tint = accent)
            }
        }
    }
}

@Composable
private fun StyleSkinCard(skin: StyleSkin, compact: Boolean, modifier: Modifier = Modifier) {
    val dark = ThemeState.isDark
    val colors = ThemeState.colorsFor(skin)
    val palette = colors.palette(dark)
    val accent = (colors.accent(dark) ?: ThemeState.colorThemeAccent).controlOn(palette.background)
    val active = ThemeState.styleSkin == skin
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier.testTag("skin-${skin.key}").clip(shape)
            .background(palette.background)
            .border(if (active) 2.dp else 1.dp, if (active) accent else palette.divider, shape)
            .selectable(selected = active, role = Role.RadioButton, onClick = { ThemeState.applyStyleSkin(skin) })
    ) {
        if (compact) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 30.dp)) {
                SkinArtwork(skin, dark, Modifier.width(80.dp))
                SkinCaption(skin, dark)
            }
        } else {
            Column {
                SkinArtwork(skin, dark, Modifier.fillMaxWidth())
                SkinCaption(skin, dark)
            }
        }
        if (active) {
            SelectionBadge(accent, colors.onAccent(dark), Modifier.align(Alignment.TopEnd).padding(6.dp))
        }
    }
}

@Composable
private fun SkinArtwork(skin: StyleSkin, dark: Boolean, modifier: Modifier) {
    val sticker = skin.stickerRes
    Box(
        modifier.height(68.dp).then(
            if (skin.isCozy) Modifier.skinHeader(ThemeState.colorsFor(skin), dark)
            else Modifier.background(skin.palette(dark).card)
        ),
        contentAlignment = Alignment.Center
    ) {
        if (sticker != null) {
            Image(painterResource(sticker), null, Modifier.padding(horizontal = 6.dp).size(94.dp, 48.dp))
        } else {
            Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(68.dp))
        }
    }
}

@Composable
private fun SkinCaption(skin: StyleSkin, dark: Boolean) {
    val colors = ThemeState.colorsFor(skin)
    val palette = colors.palette(dark)
    Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(skin.label, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
        Text(colors.paletteLabel, style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary.readableOn(palette.background))
    }
}

@Composable
private fun SelectionBadge(fill: Color, ink: Color, modifier: Modifier) {
    Box(
        modifier.size(22.dp).background(fill, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Default.Check, null, Modifier.size(16.dp), tint = ink.controlOn(fill))
    }
}

@Composable
private fun ThemeColorCard(
    theme: ThemeColor,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Cache brush so it's not re-created on each recomposition.
    val brush = remember(theme) { Brush.linearGradient(theme.colors) }

    val accent = ThemeState.accentColor.controlOn(GroupedCard)
    Column(
        modifier = modifier.clip(RoundedCornerShape(12.dp))
            .semantics { selected = isSelected }
            .clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.18f)
                .clip(RoundedCornerShape(12.dp))
                .then(
                    if (isSelected) Modifier.border(2.dp, accent, RoundedCornerShape(12.dp))
                    else Modifier
                )
                .background(brush = brush)
        ) {
            // Vector landmark silhouette — bottom half of the card
            if (theme.cityLandmark != null) {
                CityLandmarkIllustration(
                    landmark = theme.cityLandmark,
                    color = theme.accentColor,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .aspectRatio(1.4f)
                )
            }
            // Premium crown badge top-left
            if (theme.isPremium) {
                Text(
                    text = "👑",
                    fontSize = 11.sp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = 4.dp, y = 4.dp)
                )
            }
            if (isSelected) {
                SelectionBadge(
                    accent, ThemeState.onAccentColor,
                    Modifier.align(Alignment.TopEnd).padding(4.dp)
                        .background(GroupedCard, CircleShape).padding(1.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = theme.name,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color = if (isSelected) ThemeState.palette.textPrimary else TextSecondary.readableOn(GroupedCard),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PlaceholderContent(title: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = TextSecondary
        )
    }
}
