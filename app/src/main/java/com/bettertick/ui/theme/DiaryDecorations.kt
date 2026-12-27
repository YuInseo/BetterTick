package com.bettertick.ui.theme

import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp

/** Shared by selected dates and the shift sticker. Fits the existing icon bounds. */
internal val DiaryStamp = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    moveTo(.315f * w, .085f * h)
    cubicTo(.40f * w, -.028f * h, .60f * w, -.028f * h, .685f * w, .085f * h)
    cubicTo(.83f * w, .052f * h, .948f * w, .17f * h, .915f * w, .315f * h)
    cubicTo(1.028f * w, .40f * h, 1.028f * w, .60f * h, .915f * w, .685f * h)
    cubicTo(.948f * w, .83f * h, .83f * w, .948f * h, .685f * w, .915f * h)
    cubicTo(.60f * w, 1.028f * h, .40f * w, 1.028f * h, .315f * w, .915f * h)
    cubicTo(.17f * w, .948f * h, .052f * w, .83f * h, .085f * w, .685f * h)
    cubicTo(-.028f * w, .60f * h, -.028f * w, .40f * h, .085f * w, .315f * h)
    cubicTo(.052f * w, .17f * h, .17f * w, .052f * h, .315f * w, .085f * h)
    close()
}

/** The thread stays inside the lower hem, away from labels and buttons. */
internal fun Modifier.stitchedEdge(p: TickPalette) = drawWithCache {
    val y = size.height - 5.dp.toPx()
    val margin = 19.dp.toPx()
    val thread = p.textSecondary.copy(alpha = if (p.isDark) .38f else .32f)
    val stitch = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
    onDrawBehind {
        if (size.height >= 48.dp.toPx() && size.width > 2 * margin) {
            drawLine(thread, Offset(margin, y), Offset(size.width - margin, y),
                strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round, pathEffect = stitch)
        }
    }
}

internal fun TickPalette.tabFill(accent: Color) =
    accent.copy(alpha = if (isDark) .16f else .12f).compositeOver(surface)

/** Echo the mascot's ears or water spout without adding a hit area or spoken label. */
internal fun Modifier.mascotTab(skin: StyleSkin, fill: Color, ink: Color) = drawWithCache {
    val w = size.width
    val h = size.height
    val ears = Path().apply {
        for (side in listOf(-1f, 1f)) {
            fun x(distance: Float) = w * (.5f + side * distance)
            moveTo(x(.13f), h * .22f)
            when (skin) {
                StyleSkin.PEACH -> {
                    cubicTo(x(.37f), -h * .06f, x(.39f), -h * .06f, x(.39f), h * .40f)
                }
                StyleSkin.LAVENDER -> {
                    cubicTo(x(.11f), -h * .15f, x(.36f), -h * .15f, x(.29f), h * .31f)
                }
                StyleSkin.SAGE -> {
                    cubicTo(x(.25f), -h * .22f, x(.54f), h * .12f, x(.36f), h * .42f)
                }
                StyleSkin.OCEAN -> {
                    moveTo(x(0f), h * .23f)
                    cubicTo(x(.035f), -h * .09f, x(.24f), -h * .04f, x(.18f), h * .12f)
                    quadraticBezierTo(x(.09f), h * .07f, x(.06f), h * .26f)
                }
                StyleSkin.MAPLE -> {
                    lineTo(x(.37f), h * .015f)
                    quadraticBezierTo(x(.44f), -h * .025f, x(.41f), h * .39f)
                }
                StyleSkin.CLASSIC -> Unit
            }
            lineTo(x(.16f), h * .45f)
            close()
        }
    }
    val blush = ink.copy(alpha = .43f)
    onDrawBehind {
        drawPath(ears, fill)
        drawRoundRect(fill, Offset(0f, h * .16f), Size(w, h * .84f), CornerRadius(h * .42f))
        drawCircle(blush, 1.4.dp.toPx(), Offset(w * .16f, h * .65f))
        drawCircle(blush, 1.4.dp.toPx(), Offset(w * .84f, h * .65f))
    }
}
