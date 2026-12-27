package com.bettertick.ui.components

import android.os.Build
import android.view.WindowManager.LayoutParams
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

/** For full-window sheets whose content handles system bars and the keyboard itself. */
@Composable
internal fun FullScreenDialog(onDismissRequest: () -> Unit, content: @Composable () -> Unit) {
    // With target 35, screenHeightDp includes the system bars. Compose 1.6's custom-width
    // path forces that height even if the window starts below a cutout. Let the window
    // manager measure MATCH_PARENT instead, so its origin and IME insets agree.
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = Build.VERSION.SDK_INT >= 35,
            decorFitsSystemWindows = false
        )
    ) {
        if (Build.VERSION.SDK_INT >= 35) {
            val window = (LocalView.current.parent as? DialogWindowProvider)?.window
            LaunchedEffect(window) {
                if (window != null) {
                    window.attributes = window.attributes.apply {
                        width = LayoutParams.MATCH_PARENT
                        height = LayoutParams.MATCH_PARENT
                        flags = flags or LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS or
                            LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                        setFitInsetsTypes(0)
                    }
                }
            }
        }
        content()
    }
}
