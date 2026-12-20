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
import com.bettertick.ui.theme.TextSecondary

/** Drawn locally with vectors: no emoji font differences, downloads or image data. */
@Composable
internal fun CozyMoodPicker(selectedMood: Int, onMood: (Int) -> Unit) {
    val labels = listOf("선택 안 함", "아쉬움", "보통", "좋음", "아주 좋음")
    val shortLabels = listOf("아직", "속상", "보통", "좋음", "행복")
    val colors = listOf(Color(0xFFE1C8FA), Color(0xFFB0D8EF), Color(0xFFFFDC8E),
        Color(0xFFFAC298), Color(0xFFFFB1C7))
    val accent = MaterialTheme.colorScheme.primary
    Row(Modifier.fillMaxWidth().selectableGroup()
        .padding(horizontal = 16.dp, vertical = 4.dp)
        .clip(RoundedCornerShape(23.dp)).background(DarkSurface).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        labels.forEachIndexed { index, label ->
            val active = selectedMood == index
            val shape = RoundedCornerShape(19.dp)
            val scale by animateFloatAsState(if (active) 1.12f else 1f, label = "mood sticker")
            Column(Modifier.weight(1f).testTag("skin-mood-$index").clip(shape)
                .background(if (active) DarkCard else Color.Transparent)
                .then(if (active) Modifier.border(1.dp, accent.copy(.5f), shape) else Modifier)
                .selectable(selected = active, role = Role.RadioButton, onClick = { onMood(index) })
                .semantics { contentDescription = label }
                .padding(top = 6.dp, bottom = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp)) {
                MoodSticker(index, colors[index], active, Modifier.size(37.dp).scale(scale))
                Text(shortLabels[index], color = if (active) accent else TextSecondary,
                    fontSize = 11.sp, lineHeight = 15.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1)
            }
        }
    }
}
