package com.bettertick.ui.theme

import androidx.compose.ui.graphics.Color
import com.bettertick.data.model.shiftKind
import com.bettertick.ui.screens.tasks.LeavePrefs

/** The launcher can be light even when the app is dark. Saved colours always take precedence. */
internal fun workShiftColor(kind: String, dark: Boolean): Color? {
    val code = shiftKind(kind)
    return LeavePrefs.shiftColors[code]?.let { Color(it) } ?: workShiftDefault(code, dark)
}

internal fun workShiftDefault(code: String, dark: Boolean): Color? = when (code) {
    "주" -> if (dark) Color(0xFFFFB454) else Color(0xFFE77712)
    "야" -> if (dark) Color(0xFFAB9BFF) else Color(0xFF7351D8)
    "비" -> if (dark) Color(0xFF50D9BD) else Color(0xFF009579)
    "휴" -> if (dark) Color(0xFFFF899F) else Color(0xFFE04369)
    "일근" -> if (dark) Color(0xFF6CB9FF) else Color(0xFF2879D5)
    "당직" -> if (dark) Color(0xFFF296E8) else Color(0xFFBC3FBA)
    else -> null
}
