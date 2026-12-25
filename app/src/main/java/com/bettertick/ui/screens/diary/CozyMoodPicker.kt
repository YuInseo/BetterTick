package com.bettertick.ui.screens.diary

import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.scale
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettertick.ui.theme.DarkSurface
import com.bettertick.ui.theme.DarkCard
import com.bettertick.ui.theme.controlOn
import com.bettertick.ui.theme.readableOn
import com.bettertick.ui.theme.TextSecondary

internal data class DiaryMood(val label: String, val description: String, val emoji: String, val fill: Color)

// Indexed by DiaryEntry.mood. Zero clears the mood and has no face in the date strip.
internal val diaryMoods = listOf(
    DiaryMood("아직", "선택 안 함", "😶", Color(0xFFE1C8FA)),
    DiaryMood("속상", "아쉬움", "😔", Color(0xFFB0D8EF)),
    DiaryMood("보통", "보통", "😐", Color(0xFFFFDC8E)),
    DiaryMood("좋음", "좋음", "🙂", Color(0xFFFAC298)),
    DiaryMood("행복", "아주 좋음", "😄", Color(0xFFFFB1C7))
)

/** Drawn locally with vectors: no emoji font differences, downloads or image data. */
@Composable
internal fun CozyMoodPicker(selectedMood: Int, compact: Boolean = false, onMood: (Int) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val outline = accent.controlOn(DarkCard)
    Row(Modifier.fillMaxWidth().selectableGroup()
        .padding(horizontal = 16.dp, vertical = 4.dp)
        .clip(RoundedCornerShape(23.dp)).background(DarkSurface).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        diaryMoods.forEachIndexed { index, mood ->
            val active = selectedMood == index
            val shape = RoundedCornerShape(19.dp)
            val scale by animateFloatAsState(if (active) 1.12f else 1f, label = "mood sticker")
            Column(Modifier.weight(1f).testTag("skin-mood-$index").clip(shape)
                .background(if (active) DarkCard else Color.Transparent)
                .then(if (active) Modifier.border(1.5.dp, outline, shape) else Modifier)
                .selectable(selected = active, role = Role.RadioButton, onClick = { onMood(index) })
                .semantics { contentDescription = mood.description }
                .padding(vertical = if (compact) 4.dp else 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp)) {
                MoodSticker(index, mood.fill, active, Modifier.size(if (compact) 32.dp else 37.dp).scale(scale))
                Text(mood.label, color = if (active) accent.readableOn(DarkCard) else TextSecondary.readableOn(DarkSurface),
                    fontSize = 11.sp, lineHeight = 15.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1)
            }
        }
    }
}
