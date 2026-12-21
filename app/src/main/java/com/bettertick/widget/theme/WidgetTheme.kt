package com.bettertick.widget.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.layout.size
import androidx.glance.unit.ColorProvider
import com.bettertick.ui.theme.ThemeState

// Read skin state inside Glance composition, including after an in-place theme change.
object WidgetColors {
    val background get() = ColorProvider(WidgetPalette.current().background)
    val today get() = ColorProvider(ThemeState.palette.focusAccent
        ?: if (ThemeState.styleSkin.isCozy) WidgetPalette.current().accent else WidgetColorValues.blue)
    val onToday get() = ColorProvider(WidgetPalette.current().onAccent)
    val chartTrack get() = ColorProvider(if (ThemeState.styleSkin.isCozy) ThemeState.palette.surfaceVariant else Color(0xFF26272B))
    val surface: ColorProvider = ColorProvider(Color(0xFF1E1E1E))
    val card: ColorProvider = ColorProvider(Color(0xFF252525))
    val surfaceVariant: ColorProvider = ColorProvider(Color(0xFF2C2C2C))
    val accent: ColorProvider = ColorProvider(Color(0xFF4772FA))
    val textPrimary get() = ColorProvider(WidgetColorValues.textPrimary)
    val textSecondary: ColorProvider = ColorProvider(Color(0xFFB0B0B0))
    val textTertiary get() = ColorProvider(WidgetPalette.current().text3)
    val green: ColorProvider = ColorProvider(Color(0xFF4CAF50))
    val red: ColorProvider = ColorProvider(Color(0xFFEF5350))
    val yellow: ColorProvider = ColorProvider(Color(0xFFFFCA28))
    val blue: ColorProvider = ColorProvider(Color(0xFF42A5F5))
    val purple: ColorProvider = ColorProvider(Color(0xFFAB47BC))
    val pink: ColorProvider = ColorProvider(Color(0xFFEC407A))
    val transparent: ColorProvider = ColorProvider(Color.Transparent)
}

// Raw Color values for inline use
object WidgetColorValues {
    val background = Color(0xFF121212)
    val surface = Color(0xFF1E1E1E)
    val card = Color(0xFF252525)
    val surfaceVariant = Color(0xFF2C2C2C)
    val accent = Color(0xFF4772FA)
    val textPrimary get() = WidgetPalette.current().text
    val textSecondary = Color(0xFFB0B0B0)
    val textTertiary = Color(0xFF707070)
    val green = Color(0xFF4CAF50)
    val red = Color(0xFFEF5350)
    val yellow = Color(0xFFFFCA28)
    val blue = Color(0xFF42A5F5)
    val purple = Color(0xFFAB47BC)
    val pink = Color(0xFFEC407A)
}

/** Line icon (res/drawable/ic_widget_*) tinted with [tint]. */
@Composable
fun WidgetIcon(resId: Int, tint: Color, size: Dp) {
    Image(
        provider = ImageProvider(resId),
        contentDescription = null,
        modifier = GlanceModifier.size(size),
        colorFilter = ColorFilter.tint(ColorProvider(tint))
    )
}
