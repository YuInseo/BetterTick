package com.bettertick.ui.theme

import androidx.compose.foundation.Image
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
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

/** Flower, starlight and four-leaf clover prints shared by the top bars and skin previews. */
fun Modifier.skinHeader(
    skin: StyleSkin = ThemeState.styleSkin,
    dark: Boolean = ThemeState.isDark
): Modifier {
    if (!skin.isCozy) return this
    return clip(RoundedCornerShape(bottomStart = 23.dp, bottomEnd = 23.dp)).drawWithCache {
        val color = Brush.horizontalGradient(skin.headerColors(dark))
        val ink = skin.accent(dark) ?: Color.White
        val wash = ink.copy(alpha = if (dark) .13f else .11f)
        val dot = ink.copy(alpha = if (dark) .28f else .22f)
        val radius = 7.dp.toPx()
        val star = Path().apply {
            moveTo(0f, -radius)
            quadraticBezierTo(.16f * radius, -.16f * radius, radius * .8f, 0f)
            quadraticBezierTo(.16f * radius, .16f * radius, 0f, radius)
            quadraticBezierTo(-.16f * radius, .16f * radius, -radius * .8f, 0f)
            quadraticBezierTo(-.16f * radius, -.16f * radius, 0f, -radius)
        }
        onDrawBehind {
            drawRect(color)
            var x = 22.dp.toPx()
            var i = 0
            while (x < size.width) {
                val y = if (i % 2 == 0) size.height * .14f else size.height * .84f
                val center = Offset(x, y)
                when (skin) {
                    StyleSkin.LAVENDER -> translate(x, y) { drawPath(star, wash) }
                    StyleSkin.PEACH -> {
                        repeat(5) { petal ->
                            rotate(72f * petal, center) {
                                drawCircle(wash, radius * .47f, Offset(x, y - radius * .64f))
                            }
                        }
                        drawCircle(dot, radius * .20f, center)
                    }
                    StyleSkin.SAGE -> repeat(4) { petal ->
                        rotate(90f * petal + 30f, center) {
                            drawOval(wash, Offset(x - radius * .46f, y - radius * 1.19f),
                                Size(radius * .92f, radius * 1.22f))
                        }
                    }
                    StyleSkin.CLASSIC -> Unit
                }
                if (i % 3 == 1) {
                    drawCircle(dot, 1.dp.toPx(), Offset(x + radius * 1.6f, y - radius * .5f))
                }
                x += 78.dp.toPx()
                i++
            }
        }
    }
}
