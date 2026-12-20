package com.bettertick.ui.screens.diary

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettertick.ui.theme.DarkCard
import com.bettertick.ui.theme.DividerColor
import com.bettertick.ui.theme.TextSecondary

/** Drawn locally with vectors: no emoji font differences, downloads or image data. */
@Composable
internal fun CozyMoodPicker(selectedMood: Int, onMood: (Int) -> Unit) {
    val labels = listOf("선택 안 함", "아쉬움", "보통", "좋음", "아주 좋음")
    val shortLabels = listOf("아직", "속상", "보통", "좋음", "행복")
    val colors = listOf(Color(0xFFE8DCE9), Color(0xFFC9DCF3), Color(0xFFF1E3B9),
        Color(0xFFF8D5C5), Color(0xFFF5D0DF))
    val accent = MaterialTheme.colorScheme.primary
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        labels.forEachIndexed { index, label ->
            val active = selectedMood == index
            val shape = RoundedCornerShape(15.dp)
            Column(Modifier.weight(1f).testTag("skin-mood-$index").clip(shape)
                .background(if (active) accent.copy(alpha = 0.15f) else DarkCard)
                .border(1.dp, if (active) accent else DividerColor, shape)
                .selectable(selected = active, role = Role.RadioButton, onClick = { onMood(index) })
                .semantics { contentDescription = label }
                .padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)) {
                CozyFace(index, colors[index], Modifier.size(31.dp))
                Text(shortLabels[index], color = if (active) accent else TextSecondary,
                    fontSize = 10.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1)
            }
        }
    }
}

@Composable
private fun CozyFace(mood: Int, fill: Color, modifier: Modifier) {
    Canvas(modifier) {
        val d = size.minDimension
        val ink = Color(0xFF5A404C)
        val cheeks = Color(0xFFE9859C).copy(alpha = 0.63f)
        fun point(x: Float, y: Float) = Offset(d * x, d * y)
        drawCircle(fill, d * 0.48f, center)
        drawCircle(cheeks, d * 0.068f, point(0.25f, 0.61f))
        drawCircle(cheeks, d * 0.068f, point(0.75f, 0.61f))
        if (mood == 4) {
            for (x in listOf(0.29f, 0.61f)) {
                drawArc(ink, 180f, 180f, false, point(x, 0.36f),
                    Size(d * 0.10f, d * 0.13f), style = Stroke(d * 0.048f, cap = StrokeCap.Round))
            }
        } else {
            drawCircle(ink, d * 0.047f, point(0.34f, 0.43f))
            drawCircle(ink, d * 0.047f, point(0.66f, 0.43f))
        }
        when (mood) {
            0 -> drawCircle(ink, d * 0.034f, point(0.5f, 0.65f))
            1 -> drawArc(ink, 180f, 180f, false, point(0.41f, 0.63f),
                Size(d * 0.18f, d * 0.12f), style = Stroke(d * 0.045f, cap = StrokeCap.Round))
            2 -> drawLine(ink, point(0.43f, 0.65f), point(0.57f, 0.65f),
                strokeWidth = d * 0.045f, cap = StrokeCap.Round)
            else -> drawArc(ink, 0f, 180f, false, point(0.38f, 0.53f),
                Size(d * 0.24f, d * (if (mood == 4) 0.23f else 0.16f)),
                style = Stroke(d * 0.048f, cap = StrokeCap.Round))
        }
    }
}
