package com.bettertick.ui.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.remember
import com.bettertick.update.HotUiUpdates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val SkinHeaderInk: Color get() = TextPrimary

/** Measure the name first. Only the remaining space is available for the skin illustration. */
@Composable
internal fun PlannerTitle(title: String, modifier: Modifier = Modifier, year: Int? = null) {
    val label = buildAnnotatedString {
        if (year != null) withStyle(SpanStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium)) {
            append("${year}년  ")
        }
        append(title)
    }
    val hot = HotUiUpdates.current
    val sticker = ThemeState.styleSkin.stickerRes
    val image = hot.stickers[ThemeState.styleSkin.key]
    val headline = MaterialTheme.typography.headlineMedium
    BoxWithConstraints(modifier) {
        val minStickerRoom = with(LocalDensity.current) { minOf(44, hot.stickerWidth).dp.roundToPx() }
        val labelWidth = if (sticker != null || year != null) rememberTextMeasurer().measure(
            label, style = headline, maxLines = 1
        ).size.width else 0
        val spare = constraints.maxWidth - labelWidth
        val compact = year != null && spare < if (sticker == null) 0 else minStickerRoom
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (compact) {
                // Keep the entire month visible even beside all three calendar actions.
                Column {
                    Text("${year}년", color = SkinHeaderInk, fontSize = 12.sp, lineHeight = 14.sp,
                        style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    Text(title, color = SkinHeaderInk, fontSize = 18.sp, lineHeight = 20.sp,
                        style = headline, maxLines = 1)
                }
            } else {
                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = headline, color = SkinHeaderInk)
            }
            if (sticker != null && (compact || spare >= minStickerRoom)) {
                val modifier = Modifier.padding(start = 6.dp).size(hot.stickerWidth.dp, hot.stickerHeight.dp)
                if (image != null) Image(remember(image) { image.asImageBitmap() }, null, modifier)
                else Image(painterResource(sticker), null, modifier)
            }
        }
    }
}

/** One pastel surface behind the sticker, shared with the appearance preview. */
fun Modifier.skinHeader(
    skin: StyleSkin = ThemeState.paletteSkin,
    dark: Boolean = ThemeState.isDark
): Modifier {
    if (!skin.isCozy) return this
    val radius = HotUiUpdates.current.headerRadius.dp
    return clip(RoundedCornerShape(bottomStart = radius, bottomEnd = radius))
        .background(skin.palette(dark).surfaceVariant)
        .stitchedEdge(skin.palette(dark))
}
