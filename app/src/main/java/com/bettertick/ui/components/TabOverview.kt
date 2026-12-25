package com.bettertick.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.plannerSecondary
import com.bettertick.ui.theme.readableOn
import kotlin.math.roundToInt

/** Shared spacing and hierarchy for the main tabs; each screen supplies real scoped data. */
@Composable
fun TabOverview(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    progress: Float? = null
) {
    val palette = ThemeState.palette
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier.fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(palette.card)
            .then(if (progress != null) Modifier.progressLandscape(accent, palette.isDark) else Modifier)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, fontSize = 13.sp,
                lineHeight = 18.sp, color = palette.plannerSecondary)
        }
        if (progress != null) CompletionRing(progress.coerceIn(0f, 1f))
    }
}

/** Low hills along the bottom edge, clear of both text lines even when they wrap. */
private fun Modifier.progressLandscape(accent: Color, dark: Boolean) = drawWithCache {
    val w = size.width
    val h = size.height
    val rise = 14.dp.toPx()
    val back = Path().apply {
        moveTo(w * .2f, h)
        cubicTo(w * .48f, h - rise * 1.9f, w * .72f, h + rise, w, h - rise * 2.4f)
        lineTo(w, h)
        close()
    }
    val front = Path().apply {
        moveTo(w * .48f, h)
        cubicTo(w * .73f, h - rise * .4f, w * .81f, h - rise * 2.2f, w, h - rise * 1.4f)
        lineTo(w, h)
        close()
    }
    val distant = accent.copy(alpha = if (dark) .09f else .06f)
    val near = accent.copy(alpha = if (dark) .13f else .09f)
    onDrawBehind {
        drawPath(back, distant)
        drawPath(front, near)
    }
}

@Composable
private fun CompletionRing(fraction: Float) {
    val palette = ThemeState.palette
    val track = palette.textPrimary.copy(alpha = .10f)
    val accent = MaterialTheme.colorScheme.primary.readableOn(palette.card, 3f)
    val animated = animateFloatAsState(fraction, tween(280), label = "Completion")
    // Android scales smaller text more than large text. Size from the actual label.
    val diameter = with(LocalDensity.current) { 12.sp.toDp() * 2.7f + 24.dp }
    Box(
        Modifier.progressSemantics(fraction)
            .size(diameter)
            .background(palette.card, androidx.compose.foundation.shape.CircleShape)
            .drawBehind {
                val stroke = Stroke(5.dp.toPx(), cap = StrokeCap.Round)
                val radius = (size.minDimension - stroke.width) / 2
                drawCircle(track, radius, style = stroke)
                if (animated.value > 0f) {
                    drawArc(accent, -90f, 360f * animated.value, false,
                        center - Offset(radius, radius), Size(radius * 2, radius * 2), style = stroke)
                }
            }
            .padding(9.dp),
        contentAlignment = Alignment.Center
    ) {
        if (fraction == 1f) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
        } else {
            Text("${(fraction * 100).roundToInt().coerceAtMost(99)}%",
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                maxLines = 1, softWrap = false,
                color = palette.textPrimary, modifier = Modifier.clearAndSetSemantics {})
        }
    }
}

@Composable
fun EmptyTabState(title: String, description: String, action: String, onAction: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ThemeState.styleSkin.stickerRes?.let { sticker ->
            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(sticker), null,
                modifier = Modifier.width(112.dp))
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = ThemeState.palette.textPrimary)
        Text(description, fontSize = 13.sp, lineHeight = 21.sp, color = ThemeState.palette.plannerSecondary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        FilledTonalButton(onClick = onAction, modifier = Modifier.padding(top = 6.dp)) { Text(action) }
    }
}
