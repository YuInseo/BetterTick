package com.bettertick.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp

val SkinHeaderInk: Color get() = TextPrimary

/** Flower, starlight and four-leaf clover prints shared by the top bars and skin previews. */
fun Modifier.skinHeader(
    skin: StyleSkin = ThemeState.styleSkin,
    dark: Boolean = ThemeState.isDark
): Modifier {
    if (!skin.isCozy) return this
    return clip(RoundedCornerShape(bottomStart = 23.dp, bottomEnd = 23.dp)).drawWithCache {
        val color = Brush.horizontalGradient(skin.headerColors(dark))
        val ink = skin.accent(dark) ?: Color.White
        // Keep the large background print violet, with gold reserved for the stars.
        val print = if (skin == StyleSkin.LAVENDER && dark) Color(0xFFB58AFF) else ink
        val wash = print.copy(alpha = if (dark) .17f else .14f)
        val starlight = if (dark) ink.copy(alpha = .72f) else wash
        val thread = ink.copy(alpha = .32f)
        val highlight = ink.copy(alpha = if (dark) .82f else .68f)
        val radius = 9.dp.toPx()
        val star = Path().apply {
            moveTo(0f, -radius)
            quadraticBezierTo(.16f * radius, -.16f * radius, radius * .8f, 0f)
            quadraticBezierTo(.16f * radius, .16f * radius, 0f, radius)
            quadraticBezierTo(-.16f * radius, .16f * radius, -radius * .8f, 0f)
            quadraticBezierTo(-.16f * radius, -.16f * radius, 0f, -radius)
        }
        onDrawBehind {
            drawRect(color)
            drawCircle(wash, size.height * .88f, Offset(size.width * .8f, size.height * 1.53f))
            var x = 13.dp.toPx()
            var i = 0
            while (x < size.width) {
                val y = if (i % 2 == 0) size.height * .17f else size.height * .76f
                val center = Offset(x, y)
                when (skin) {
                    StyleSkin.LAVENDER -> translate(x, y) { drawPath(star, starlight) }
                    StyleSkin.PEACH -> {
                        repeat(5) { petal ->
                            rotate(72f * petal, center) {
                                drawCircle(wash, radius * .47f, Offset(x, y - radius * .64f))
                            }
                        }
                        drawCircle(highlight, radius * .22f, center, alpha = .65f)
                    }
                    StyleSkin.SAGE -> repeat(4) { petal ->
                        rotate(90f * petal + 30f, center) {
                            drawOval(wash, Offset(x - radius * .46f, y - radius * 1.19f),
                                Size(radius * .92f, radius * 1.22f))
                        }
                    }
                    StyleSkin.CLASSIC -> Unit
                }
                drawCircle(if (i % 3 == 0) highlight else thread, 1.45.dp.toPx(),
                    Offset(x + radius * 1.8f, y + if (i % 2 == 0) radius * .56f else -radius * .54f))
                x += 47.dp.toPx()
                i++
            }
        }
    }
}
