package com.bettertick.ui.screens.custom

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.foundation.border
import com.bettertick.ui.theme.DiaryStamp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettertick.data.model.Task
import com.bettertick.data.model.abandonedOn
import com.bettertick.data.model.completedOn
import com.bettertick.data.model.isShiftTask
import com.bettertick.data.model.occursOn
import com.bettertick.data.model.shiftKind
import com.bettertick.data.model.shiftKindName
import com.bettertick.data.model.shiftKindOn
import com.bettertick.ui.screens.more.leaveName
import com.bettertick.ui.screens.more.shiftHours
import com.bettertick.ui.screens.more.UpcomingRosterCards
import com.bettertick.ui.screens.more.rememberUpcomingRoster
import com.bettertick.ui.screens.more.workplaceForSchedule
import com.bettertick.ui.screens.tasks.LeavePrefs
import com.bettertick.ui.screens.tasks.components.leaveColor
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.labelFill
import com.bettertick.ui.theme.readableOn
import com.bettertick.ui.theme.workShiftColor
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

internal fun dashboardShiftIcon(code: String?) = when (code) {
    "주" -> Icons.Outlined.LightMode
    "야" -> Icons.Outlined.Bedtime
    "비" -> Icons.Outlined.LocalCafe
    "휴" -> Icons.Outlined.Weekend
    "일근" -> Icons.Outlined.WorkOutline
    "당직" -> Icons.Outlined.Schedule
    else -> Icons.Outlined.Add
}

/** A paper edge and two small marks around the existing shift glyph, with no extra tap targets. */
private fun Modifier.shiftSticker(fill: Color, rim: Color, accent: Color) =
    background(fill, DiaryStamp).border(1.25.dp, rim, DiaryStamp).drawWithCache {
        val side = size.minDimension
        val sparkle = Path().apply {
            val x = side * .9f
            val y = side * .1f
            moveTo(x, 0f)
            quadraticBezierTo(x, y, x + side * .08f, y)
            quadraticBezierTo(x, y, x, y * 2)
            quadraticBezierTo(x, y, x - side * .08f, y)
            quadraticBezierTo(x, y, x, 0f)
            close()
        }
        onDrawBehind {
            drawPath(sparkle, accent)
            drawCircle(accent, side * .035f, Offset(side * .1f, side * .9f))
        }
    }

/** The top row always opens today. Upcoming shifts are independent tap targets. */
@Composable
internal fun DashboardToday(
    block: DashBlock, today: LocalDate, tasks: List<Task>, onDay: (LocalDate, String?) -> Unit, fill: Boolean = false
) {
    val duties = remember(tasks, today) { dashboardShifts(tasks, today) }
    val shift = duties.firstOrNull()
    val code = shift?.let { shiftKind(it.shiftKindOn(today)) }
    val leave = shift?.dashboardLeave(today)
    val pending = remember(tasks, today) {
        tasks.count { it.parentId.isBlank() && it.occursOn(today) && !it.abandonedOn(today) &&
            !it.completedOn(today) && !it.isShiftTask() }
    }
    val date = "${today.monthValue}월 ${today.dayOfMonth}일 " + today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.KOREAN)
    val title = block.title.ifBlank { "오늘" }
    val palette = ThemeState.palette
    val surface = blockBackground()
    val tint = code?.let { workShiftColor(it, palette.isDark) } ?: ThemeState.accentColor
    val wash = tint.copy(alpha = if (palette.isDark) .115f else .085f).compositeOver(surface)
    val ink = palette.textPrimary.readableOn(wash)
    val caption = palette.textSecondary.readableOn(wash)
    val stacked = block.half || LocalDensity.current.fontScale > 1.25f
    val glyph = dashboardShiftIcon(code)
    val action = if (shift == null) "오늘 근무 등록" else "오늘 근무와 휴가 변경"
    val icon: @Composable () -> Unit = {
        val bg = tint.copy(alpha = if (palette.isDark) .16f else .12f).compositeOver(wash)
        val size = Modifier.size(if (stacked) 40.dp else 52.dp)
        val badge = if (ThemeState.styleSkin.isCozy) {
            val rim = if (palette.isDark) palette.textPrimary.copy(alpha = .4f) else palette.card
            size.shiftSticker(bg, rim, ThemeState.accentColor.copy(alpha = .78f))
        } else size.background(bg, CircleShape)
        Box(badge, contentAlignment = Alignment.Center) {
            Icon(glyph, null, modifier = Modifier.size(if (stacked) 24.dp else 28.dp), tint = tint.readableOn(bg, 3.2f))
        }
    }
    val details: @Composable () -> Unit = {
        Text("$title · $date", fontWeight = FontWeight.Medium, color = caption, fontSize = 13.sp)
        Spacer(Modifier.height(4.dp))
        val name = code?.let(::shiftKindName) ?: "근무 등록"
        val extra = if (duties.size > 1) " +${duties.size - 1}" else ""
        val badge: @Composable () -> Unit = {
            if (leave != null) {
                val color = leaveColor(leave)
                val bg = palette.labelFill(color)
                Text(leaveName(leave), color = color.readableOn(bg), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.background(bg, RoundedCornerShape(7.dp)).padding(horizontal = 8.dp, vertical = 3.dp))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(name + extra, fontWeight = FontWeight.Bold, fontSize = 23.sp, color = ink)
            if (!stacked) badge()
        }
        if (stacked) badge()
        Spacer(Modifier.height(3.dp))
        Text(listOfNotNull(shift?.shiftHours(), "남은 할 일 ${pending}개").joinToString("  ·  "),
            color = caption, fontSize = 13.sp)
    }
    Column(Modifier.fillMaxWidth().then(if (fill) Modifier.fillMaxHeight() else Modifier)
        .clip(RoundedCornerShape(18.dp)).background(surface)) {
        Column(Modifier.fillMaxWidth().then(if (fill) Modifier.fillMaxHeight() else Modifier)
            .background(Brush.horizontalGradient(listOf(wash, surface)))
            .testTag("work-today").clickable(role = Role.Button, onClickLabel = action) { onDay(today, shift?.id) }
            .padding(16.dp)) {
            if (stacked) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    icon()
                    Icon(Icons.Outlined.ChevronRight, null, tint = caption)
                }
                Spacer(Modifier.height(8.dp))
                details()
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    icon()
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) { details() }
                    Icon(Icons.Outlined.ChevronRight, null, tint = caption)
                }
            }
        }
        // Half blocks live in an intrinsic-height row. Keep their original compact layout.
        if (!block.half && !fill) {
            val workplaces = LeavePrefs.workplaces
            workplaceForSchedule(workplaces, today)?.let { active ->
                UpcomingRosterCards(rememberUpcomingRoster(active, workplaces, today, tasks), surface) { day ->
                    onDay(day.date, day.shifts.firstOrNull()?.taskId)
                }
            }
        }
    }
}
