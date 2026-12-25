package com.bettertick.ui.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.res.painterResource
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
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = buildAnnotatedString {
                if (year != null) {
                    withStyle(SpanStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium)) {
                        append("${year}년  ")
                    }
                }
                append(title)
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.headlineMedium,
            color = SkinHeaderInk
        )
        ThemeState.styleSkin.stickerRes?.let { sticker ->
            Image(painterResource(sticker), null, Modifier.padding(start = 6.dp).size(64.dp, 32.dp))
        }
    }
}

/** One pastel surface behind the sticker, shared with the appearance preview. */
fun Modifier.skinHeader(
    skin: StyleSkin = ThemeState.styleSkin,
    dark: Boolean = ThemeState.isDark
): Modifier {
    if (!skin.isCozy) return this
    return clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
        .background(skin.palette(dark).surfaceVariant)
}
