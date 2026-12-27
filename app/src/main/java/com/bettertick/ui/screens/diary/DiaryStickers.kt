package com.bettertick.ui.screens.diary

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import com.bettertick.ui.theme.StyleSkin

private val ink = Color(0xFF543E52)
private val vanilla = Color(0xFFFFF8EF)
private val rose = Color(0xFFFFACB8)
private val gold = Color(0xFFFFCD69)

@Composable
internal fun DiaryPerforation(modifier: Modifier) {
    val tint = MaterialTheme.colorScheme.primary.copy(.28f)
    Canvas(modifier) {
        val dash = 4.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawLine(tint, Offset(x, center.y), Offset(minOf(x + dash, size.width), center.y),
                size.height, StrokeCap.Round)
            x += dash * 1.95f
        }
    }
}

private fun DrawScope.twinkle(x: Float, y: Float, r: Float, tint: Color) {
    drawPath(Path().apply {
        moveTo(x, y - r)
        quadraticBezierTo(x, y, x + r * .8f, y)
        quadraticBezierTo(x, y, x, y + r)
        quadraticBezierTo(x, y, x - r * .8f, y)
        quadraticBezierTo(x, y, x, y - r)
        close()
    }, tint)
}

private fun DrawScope.heart(x: Float, y: Float, r: Float, tint: Color) {
    drawPath(Path().apply {
        moveTo(x, y + r)
        cubicTo(x - r * 2, y - r * .35f, x - r * .7f, y - r * 1.5f, x, y - r * .55f)
        cubicTo(x + r * .7f, y - r * 1.5f, x + r * 2, y - r * .35f, x, y + r)
    }, tint)
}

/** A little journal keeper. The ornaments echo the active stationery set. */
@Composable
internal fun DiaryBunny(skin: StyleSkin, modifier: Modifier) {
    val cover = when (skin) {
        StyleSkin.PEACH -> Color(0xFFFF956B)
        StyleSkin.SAGE -> Color(0xFF70DFA0)
        StyleSkin.OCEAN -> Color(0xFF6ACAF0)
        StyleSkin.MAPLE -> Color(0xFFF58E55)
        else -> Color(0xFFC18BFF)
    }
    Canvas(modifier) {
        scale(size.width / 100f, size.height / 56f, pivot = Offset.Zero) {
            val outline = Stroke(1.3f, cap = StrokeCap.Round)
            drawOval(cover.copy(.25f), Offset(18f, 46f), Size(64f, 8f))
            twinkle(16f, 28f, 5f, vanilla)
            twinkle(84f, 34f, 4f, gold)
            drawCircle(rose, 1.6f, Offset(23f, 17f))
            drawCircle(cover, 1.5f, Offset(74f, 28f))
            when (skin) {
                StyleSkin.SAGE -> {
                    for (side in listOf(-1, 1)) {
                        rotate(side * 38f, Offset(80f, 16f)) {
                            drawOval(cover, Offset(76f, 3f), Size(8f, 14f))
                        }
                    }
                }
                StyleSkin.OCEAN -> {
                    drawCircle(vanilla, 5f, Offset(78f, 17f), style = outline)
                    drawCircle(vanilla, 1f, Offset(76f, 15f))
                    drawCircle(cover, 3f, Offset(86f, 8f))
                    twinkle(88f, 23f, 3f, gold)
                }
                StyleSkin.MAPLE -> {
                    rotate(35f, Offset(79f, 15f)) {
                        drawOval(cover, Offset(73f, 9f), Size(12f, 14f))
                        drawRoundRect(ink, Offset(72f, 8f), Size(14f, 6f),
                            androidx.compose.ui.geometry.CornerRadius(3f))
                        drawLine(ink, Offset(79f, 9f), Offset(79f, 5f), 1.6f, StrokeCap.Round)
                    }
                    twinkle(89f, 18f, 4f, gold)
                }
                StyleSkin.PEACH -> {
                    repeat(5) {
                        rotate(it * 72f, Offset(80f, 14f)) {
                            drawCircle(rose, 4f, Offset(80f, 9f))
                        }
                    }
                    drawCircle(gold, 3f, Offset(80f, 14f))
                }
                else -> {
                    drawPath(Path().apply {
                        moveTo(82f, 5f)
                        cubicTo(67f, 7f, 74f, 29f, 89f, 17f)
                        cubicTo(80f, 19f, 77f, 10f, 82f, 5f)
                    }, gold)
                    twinkle(88f, 7f, 3f, cover)
                }
            }
            // Ears disappear into the outline of the head.
            for (side in listOf(-1, 1)) {
                val x = 49f + side * 8f
                rotate(side * 13f, Offset(x, 20f)) {
                    drawOval(vanilla, Offset(x - 4.8f, 2f), Size(9.6f, 23f))
                    drawOval(ink, Offset(x - 4.8f, 2f), Size(9.6f, 23f), style = outline)
                    drawOval(rose.copy(.8f), Offset(x - 2f, 6f), Size(4f, 14f))
                }
            }
            drawOval(vanilla, Offset(29f, 14f), Size(40f, 30f))
            drawOval(ink, Offset(29f, 14f), Size(40f, 30f), style = outline)
            for (x in listOf(42f, 56f)) {
                drawCircle(ink, 1.55f, Offset(x, 26f))
                drawCircle(rose, 2.5f, Offset(49f + (x - 49f) * 1.6f, 30f))
            }
            drawArc(ink, 5f, 170f, false, Offset(47f, 27f), Size(4f, 3.3f), style = outline)
            heart(63f, 18f, 3.4f, cover)
            for (side in listOf(-1, 1)) {
                val edge = 49f + side * 18f
                val page = Path().apply {
                    moveTo(49f, 36f)
                    quadraticBezierTo(49f + side * 9f, 31f, edge, 32f)
                    lineTo(edge, 47f)
                    quadraticBezierTo(49f + side * 9f, 46f, 49f, 51f)
                    close()
                }
                drawPath(page, cover)
                drawPath(page, ink, style = outline)
                drawCircle(vanilla, 3.8f, Offset(edge, 39f))
                drawCircle(ink, 3.8f, Offset(edge, 39f), style = outline)
            }
            twinkle(58f, 40f, 4f, vanilla)
            heart(25f, 9f, 3f, rose)
        }
    }
}

/** Light dot paper stops at the text inset. Leave a plain canvas while typing. */
internal fun Modifier.diaryPaper(accent: Color, typing: Boolean) = drawWithCache {
    val ink = accent.copy(alpha = .09f)
    val step = 14.dp.toPx()
    val radius = .8.dp.toPx()
    onDrawBehind {
        if (!typing) {
            var y = 54.dp.toPx()
            while (y < size.height - step) {
                var x = step
                while (x < size.width - step) {
                    drawCircle(ink, radius, Offset(x, y))
                    x += step
                }
                y += step
            }
        }
    }
}

@Composable
internal fun DiaryBookmark(modifier: Modifier) {
    val tint = MaterialTheme.colorScheme.primary
    val mark = MaterialTheme.colorScheme.onPrimary
    Canvas(modifier) {
        val w = size.width
        drawPath(Path().apply {
            lineTo(w, 0f)
            lineTo(w, size.height)
            lineTo(w / 2f, size.height - w / 3f)
            lineTo(0f, size.height)
            close()
        }, tint)
        for (x in listOf(w * .15f, w * .85f)) {
            var y = 1.dp.toPx()
            while (y < size.height - w * .29f) {
                drawLine(mark.copy(alpha = .65f), Offset(x, y), Offset(x, y + w * .1f),
                    .65.dp.toPx(), StrokeCap.Round)
                y += w * .21f
            }
        }
        heart(w / 2f, w * .55f, w * .24f, mark)
    }
}

/** Same values as the stored moods. The silhouette, eyes and mouth vary independently of color. */
@Composable
internal fun MoodSticker(mood: Int, fill: Color, selected: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        scale(size.width / 44f, size.height / 44f, pivot = Offset.Zero) {
            val stroke = Stroke(1.9f, cap = StrokeCap.Round)
            val rim = Color.White.copy(.94f)
            val at = Offset(22f, 24f)
            fun ear(x: Float) {
                val center = Offset(x, 12f)
                when (mood) {
                    0, 4 -> rotate(if (x < 22) -16f else 16f, center) {
                        drawOval(rim, Offset(x - 5.6f, .8f), Size(11.2f, 21f))
                        drawOval(fill, Offset(x - 4f, 2.3f), Size(8f, 18f))
                        drawOval(rose, Offset(x - 1.8f, 5f), Size(3.6f, 10f))
                    }
                    1 -> {
                        drawCircle(rim, 6.6f, Offset(x, 15f))
                        drawCircle(fill, 5f, Offset(x, 15f))
                    }
                    2 -> {
                        val tip = if (x < 22) 8f else 36f
                        val triangle = Path().apply {
                            moveTo(tip, 22f)
                            lineTo(tip, 6f)
                            lineTo(22f, 15f)
                            close()
                        }
                        drawPath(triangle, rim, style = Stroke(3f))
                        drawPath(triangle, fill)
                    }
                    else -> {
                        drawCircle(rim, 7f, center)
                        drawCircle(fill, 5.5f, center)
                        drawCircle(rose, 3f, center)
                    }
                }
            }
            ear(12f)
            ear(32f)
            drawOval(rim, Offset(3.5f, 7.5f), Size(37f, 33f))
            drawOval(fill, Offset(5f, 9f), Size(34f, 30f))
            for (side in listOf(-1, 1)) {
                val x = at.x + 6.5f * side
                drawOval(Color(0xFFF0879D).copy(.7f), Offset(19f + 10f * side, 25f), Size(6f, 4.6f))
                if (mood == 4) {
                    drawArc(ink, 190f, 160f, false, Offset(x - 2.6f, 20f), Size(5.2f, 6f), style = stroke)
                } else {
                    drawCircle(ink, 1.75f, Offset(x, 22f))
                    if (mood == 1) drawLine(ink, Offset(x, 17.5f), Offset(x - side * 2.6f, 16f), 1.3f, StrokeCap.Round)
                }
                if (mood == 2) {
                    for (y in listOf(25f, 28f)) drawLine(ink, Offset(22f + 12f * side, y),
                        Offset(22f + 16f * side, y), 1.1f, StrokeCap.Round)
                }
            }
            when (mood) {
                0 -> drawCircle(ink, 1.3f, Offset(22f, 28f))
                1 -> {
                    drawArc(ink, 185f, 170f, false, Offset(18.5f, 27f), Size(7f, 5f), style = stroke)
                    drawOval(Color(0xFF65ABE4), Offset(27f, 24.5f), Size(3.3f, 6f))
                }
                2 -> drawLine(ink, Offset(19.6f, 27f), Offset(24.4f, 27f), 1.8f, StrokeCap.Round)
                3 -> drawArc(ink, 0f, 180f, false, Offset(18f, 23f), Size(8f, 7.5f), style = stroke)
                else -> {
                    drawArc(ink, 0f, 180f, true, Offset(17.5f, 21.5f), Size(9f, 10f))
                    drawOval(rose, Offset(20f, 28.7f), Size(4f, 2f))
                }
            }
            if (selected) {
                twinkle(4f, 13f, 4.5f, gold)
                twinkle(39f, 29f, 4f, gold)
            }
        }
    }
}
