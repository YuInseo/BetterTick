package com.bettertick.ui.navigation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import com.bettertick.ui.screens.tasks.SmartList

// Small outline icons share the same stroke, corner treatment and optical size.
// The day number in the first calendar is drawn by DrawerRow at icon scale.
internal object TaskDrawerIcons {
    private const val calendar = "M7 2v4 M17 2v4 M3 9h18 " +
        "M7 4h10q4 0 4 4v10q0 4-4 4H7q-4 0-4-4V8q0-4 4-4Z"
    private const val circle = "M12 2.5a9.5 9.5 0 1 1 0 19a9.5 9.5 0 1 1 0-19Z"

    private fun outline(name: String, path: String) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = PathParser().parsePathString(path).toNodes(),
                stroke = SolidColor(Color.Black), strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
            )
        }.build()

    val search = outline("Search", "M10.5 3a7.5 7.5 0 1 1 0 15a7.5 7.5 0 1 1 0-15Z M16 16l5 5")
    val folder = outline("Folder",
        "M3 8q0-4 4-4h2q1 0 2 1l2 2h4q4 0 4 4v5q0 4-4 4H7q-4 0-4-4Z")
    val tag = outline("Tag", "M9 3 5 21 M19 3l-4 18 M4 9h17 M3 15h17")
    val sliders = outline("Sliders",
        "M3 7h9 M18 7h3 M3 17h3 M12 17h9 M15 4a3 3 0 1 1 0 6a3 3 0 1 1 0-6Z " +
            "M9 14a3 3 0 1 1 0 6a3 3 0 1 1 0-6Z")
    private val today = outline("Today", calendar)
    private val sunrise = outline("Sunrise",
        "M2 16h20 M6 20h12 M6 16a6 6 0 0 1 12 0 M12 3v3 M4 7l1.8 1.8 M20 7l-1.8 1.8")
    private val week = outline("Week", "$calendar M7.5 14v3 M12 14v3 M16.5 14v3")
    private val inbox = outline("Inbox",
        "M2.5 13l2-7q.6-2 3-2h9q2.4 0 3 2l2 7v3q0 4-4 4h-11q-4 0-4-4Z " +
            "M2.5 13H8q1 3 4 3t4-3h5.5")
    private val overdue = outline("Overdue", "$circle M12 6.5V12l3.5 2.5")
    private val undated = outline("Undated", "$calendar M9 15.5h6")
    private val done = outline("Done", "$circle M7.8 12l3 3 5.7-6")
    private val skipped = outline("Skipped", "$circle M8 12h8")

    fun forList(list: SmartList) = when (list) {
        SmartList.TODAY -> today
        SmartList.TOMORROW -> sunrise
        SmartList.NEXT7 -> week
        SmartList.INBOX -> inbox
        SmartList.OVERDUE -> overdue
        SmartList.UNDATED -> undated
        SmartList.COMPLETED -> done
        SmartList.WONT_DO -> skipped
    }
}
