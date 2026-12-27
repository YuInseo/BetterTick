package com.bettertick.ui.screens.custom

import androidx.compose.foundation.background
import com.bettertick.ui.theme.DiaryStamp
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettertick.data.model.Task
import com.bettertick.data.model.abandonedOn
import com.bettertick.data.model.occursOn
import com.bettertick.data.model.shiftKind
import com.bettertick.data.model.shiftKindName
import com.bettertick.data.model.shiftKindOn
import com.bettertick.ui.screens.more.leaveName
import com.bettertick.ui.screens.tasks.components.leaveColor
import com.bettertick.ui.theme.AppPrefs
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.controlOn
import com.bettertick.ui.theme.labelFill
import com.bettertick.ui.theme.readableOn
import com.bettertick.ui.theme.saturdayInk
import com.bettertick.ui.theme.sundayInk
import com.bettertick.ui.theme.workShiftColor
import com.bettertick.util.DateUtils.toLocalDate
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/** Browsing a page doesn't mark an arbitrary date as selected. When we come
 * back, the last edited date is still the target for the week/month switch. */
internal data class RosterPosition(val anchor: LocalDate, val picked: LocalDate? = null) : java.io.Serializable {
    companion object {
        fun focus(date: LocalDate) = RosterPosition(date, date)
    }

    fun page(weekly: Boolean, step: Int): RosterPosition {
        if (weekly) return copy(anchor = anchor.plusWeeks(step.toLong()))
        val month = YearMonth.from(anchor).plusMonths(step.toLong())
        val day = picked?.takeIf { YearMonth.from(it) == month } ?: anchor.plusMonths(step.toLong())
        return copy(anchor = day)
    }
}

/** The stock template shows one calendar. Switching scale keeps the date in view. */
@Composable
internal fun DashboardCalendar(
    today: LocalDate, tasks: List<Task>, onDay: (LocalDate) -> Unit, onOpenCalendar: () -> Unit,
    sharedPosition: MutableState<RosterPosition>? = null
) {
    var week by rememberSaveable { mutableStateOf(false) }
    val state: MutableState<RosterPosition> = sharedPosition
        ?: rememberSaveable(today) { mutableStateOf(RosterPosition(today)) }
    var position by state
    val anchor = position.anchor
    fun page(step: Int) { position = position.page(week, step) }
    val month = YearMonth.from(anchor)
    val first = if (week) anchor.minusDays(AppPrefs.dayIndexInWeek(anchor.dayOfWeek).toLong()) else month.atDay(1)
    val count = if (week) 7 else month.lengthOfMonth()
    val last = first.plusDays(count.toLong() - 1)
    val title = if (week) "${first.monthValue}.${first.dayOfMonth} – ${last.monthValue}.${last.dayOfMonth}"
        else "${month.year}년 ${month.monthValue}월"
    val unit = if (week) "주" else "달"
    val surface = blockBackground()
    val palette = ThemeState.palette
    val ink = palette.textPrimary.readableOn(surface)
    val secondary = palette.textSecondary.readableOn(surface)
    val accent = ThemeState.accentColor.readableOn(surface)
    val arrows: @Composable (Modifier) -> Unit = { modifier ->
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button) {
                page(-1)
            }, contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.ChevronLeft, "이전 $unit", tint = ink)
            }
            Text(title, Modifier.weight(1f).semantics { heading(); liveRegion = LiveRegionMode.Polite },
                color = ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button) {
                page(1)
            }, contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.ChevronRight, "다음 $unit", tint = ink)
            }
        }
    }
    val modes: @Composable (Modifier) -> Unit = { modifier ->
        Row(modifier.selectableGroup().clip(RoundedCornerShape(14.dp))
            .background(ink.copy(alpha = .065f)), verticalAlignment = Alignment.CenterVertically) {
            listOf(true, false).forEach { showWeek ->
                val selected = week == showWeek
                val active = ThemeState.accentColor
                val tag = if (showWeek) "work-mode-week" else "work-mode-month"
                Box(Modifier.weight(1f).testTag(tag)
                    .selectable(selected, role = Role.Tab) { week = showWeek }
                    .heightIn(min = 48.dp).padding(4.dp)
                    .background(if (selected) active else Color.Transparent, RoundedCornerShape(11.dp))
                    .padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                    Text(if (showWeek) "주간" else "월간", color = if (selected) ThemeState.onAccentColor.readableOn(active) else secondary,
                        fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }
    // Only full-width pairs reach this layout. Half blocks have an intrinsic height parent.
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 308.dp || LocalDensity.current.fontScale > 1.1f) {
            Column {
                arrows(Modifier.fillMaxWidth())
                modes(Modifier.fillMaxWidth())
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                arrows(Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                modes(Modifier.width(104.dp))
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    RosterGrid(first, count, today, tasks, onDay = { date ->
        position = RosterPosition.focus(date)
        onDay(date)
    }, picked = position.picked, onPage = ::page)
    HorizontalDivider(color = secondary.copy(alpha = .13f), modifier = Modifier.padding(top = 8.dp))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (today !in first..last || (position.picked != null && position.picked != today)) {
            Text("오늘", color = accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button) { position = RosterPosition(today) }.padding(horizontal = 12.dp, vertical = 14.dp))
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onOpenCalendar)
            .heightIn(min = 48.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("달력 열기", fontWeight = FontWeight.Medium, color = accent, fontSize = 14.sp)
            Icon(Icons.Outlined.OpenInNew, null, tint = accent, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
internal fun DashboardWeek(
    today: LocalDate, tasks: List<Task>, onDay: (LocalDate) -> Unit,
    onBalances: (LocalDate) -> Unit, compact: Boolean = false
) {
    var offset by rememberSaveable(today) { mutableIntStateOf(0) }
    val anchor = today.plusWeeks(offset.toLong())
    val first = anchor.minusDays(AppPrefs.dayIndexInWeek(anchor.dayOfWeek).toLong())
    val last = first.plusDays(6)
    val range = "${first.monthValue}.${first.dayOfMonth} – ${last.monthValue}.${last.dayOfMonth}"
    val title = when {
        offset == 0 && !compact -> "이번 주  $range"
        first.year == today.year -> range
        else -> "${first.year}년 $range"
    }
    RosterHeader(title, "주", compact, offset) { offset = it }
    RosterGrid(first, 7, today, tasks, onDay, onPage = { offset += it })
    Spacer(Modifier.height(10.dp))
    DashboardBalances(date = anchor, today = today, tasks = tasks, onBalances = onBalances, compact = compact)
}

@Composable
internal fun DashboardMonth(
    today: LocalDate, tasks: List<Task>, onDay: (LocalDate) -> Unit,
    onOpenCalendar: () -> Unit, compact: Boolean = false
) {
    var offset by rememberSaveable(today) { mutableIntStateOf(0) }
    val month = YearMonth.from(today).plusMonths(offset.toLong())
    RosterHeader("${month.year}년 ${month.monthValue}월", "달", compact, offset) { offset = it }
    RosterGrid(month.atDay(1), month.lengthOfMonth(), today, tasks, onDay, onPage = { offset += it })
    val ink = ThemeState.accentColor.readableOn(blockBackground())
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onOpenCalendar).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) {
        Text("달력 열기", color = ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Icon(Icons.Outlined.ChevronRight, null, tint = ink, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun RosterHeader(
    title: String, unit: String, compact: Boolean, offset: Int, change: (Int) -> Unit
) {
    val narrow = compact || LocalDensity.current.fontScale > 1.25f
    val surface = blockBackground()
    val ink = ThemeState.palette.textPrimary.readableOn(surface)
    val accent = ThemeState.accentColor.readableOn(surface)
    val label: @Composable (Modifier) -> Unit = { modifier ->
        Text(title, modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite }, color = ink, fontSize = 16.sp,
            fontWeight = FontWeight.Bold, textAlign = if (narrow) TextAlign.Center else TextAlign.Start)
    }
    val controls: @Composable () -> Unit = {
        Row(
            modifier = if (narrow) Modifier.fillMaxWidth() else Modifier,
            horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically
        ) {
            val button = if (narrow) Modifier.weight(1f) else Modifier.width(48.dp)
            Box(button.height(48.dp).clip(CircleShape).clickable(role = Role.Button) { change(offset - 1) },
                contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.ChevronLeft, "이전 $unit", tint = ink, modifier = Modifier.size(22.dp))
            }
            if (offset != 0) {
                Box(button.heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button) { change(0) }, contentAlignment = Alignment.Center) {
                    Text("오늘", color = accent, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                }
            }
            Box(button.height(48.dp).clip(CircleShape).clickable(role = Role.Button) { change(offset + 1) },
                contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.ChevronRight, "다음 $unit", tint = ink, modifier = Modifier.size(22.dp))
            }
        }
    }
    if (narrow) {
        label(Modifier.fillMaxWidth())
        controls()
    } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            label(Modifier.weight(1f))
            controls()
        }
    }
}

private data class Duty(val kind: String, val leave: String?)

private data class RosterDay(val date: LocalDate, val duties: List<Duty>, val taskCount: Int)

/** Expand only the visible range, preserving the same task order as the day editor. */
private fun rosterDays(tasks: List<Task>, first: LocalDate, count: Int): List<RosterDay> {
    val dates = List(count) { first.plusDays(it.toLong()) }
    val byDay = dates.associateWith { mutableListOf<Task>() }
    for (task in tasks) {
        val start = task.dueDate?.toLocalDate() ?: continue
        if (task.repeatRule.isNullOrBlank()) {
            if (!task.isAbandoned) byDay[start]?.add(task)
        } else {
            for (date in dates) {
                if (task.occursOn(date) && !task.abandonedOn(date)) byDay.getValue(date).add(task)
            }
        }
    }
    return dates.map { date ->
        val rows = byDay.getValue(date)
        val duties = dashboardShifts(rows, date).map {
            Duty(shiftKind(it.shiftKindOn(date)), it.dashboardLeave(date))
        }
        RosterDay(date, duties, rows.size - duties.size)
    }
}

@Composable
private fun RosterGrid(
    first: LocalDate, count: Int, today: LocalDate, tasks: List<Task>, onDay: (LocalDate) -> Unit,
    picked: LocalDate? = null, onPage: (Int) -> Unit
) {
    val days = remember(tasks, first, count) { rosterDays(tasks, first, count) }
    val lead = AppPrefs.dayIndexInWeek(first.dayOfWeek)
    val labels = AppPrefs.weekdayLabels()
    val surface = blockBackground()
    val secondary = ThemeState.palette.textSecondary.readableOn(surface)
    // The half-width parent asks for intrinsic heights. Keep the whole grid in one scroll
    // container so dates stay aligned with their weekdays, even at large text sizes.
    val density = LocalDensity.current
    val minWidth = with(density) { (11.sp.toDp() * 3 + 6.dp).coerceAtLeast(38.dp) * 7 }
    val scroll = rememberScrollState()
    val overflow = scroll.maxValue
    LaunchedEffect(first, lead, overflow, minWidth, today, picked) {
        if (overflow in 1 until Int.MAX_VALUE) {
            val full = with(density) { minWidth.roundToPx() }
            val target = picked?.takeIf { d -> days.any { it.date == d } } ?: today
            val focus = if (days.any { it.date == target }) AppPrefs.dayIndexInWeek(target.dayOfWeek) else lead
            val center = (focus + .5f) * full / 7
            scroll.scrollTo((center - (full - overflow) / 2).toInt().coerceIn(0, overflow))
        }
    }
    // Never take horizontal drags away from a wide, pannable grid (large type / half blocks).
    val turn by rememberUpdatedState(onPage)
    val pager = if (overflow != 0) Modifier else Modifier.pointerInput(first, count) {
        var distance = 0f
        val threshold = 40.dp.toPx()
        detectHorizontalDragGestures(
            onDragStart = { distance = 0f },
            onHorizontalDrag = { _, delta -> distance += delta },
            onDragEnd = {
                if (distance <= -threshold) turn(1)
                else if (distance >= threshold) turn(-1)
            }
        )
    }
    Column(Modifier.fillMaxWidth().testTag("work-grid").horizontalScroll(scroll, enabled = overflow != 0)
        .then(pager).width(minWidth)) {
        Row(Modifier.fillMaxWidth()) {
            labels.forEachIndexed { i, label ->
                Text(label, Modifier.weight(1f).clearAndSetSemantics {}, textAlign = TextAlign.Center,
                    color = dateInk(AppPrefs.weekStart.plus(i.toLong()), secondary, surface),
                    fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(4.dp))
        for (week in 0 until (lead + count + 6) / 7) {
            val start = week * 7 - lead
            val dots = (start..start + 6).any { (days.getOrNull(it)?.taskCount ?: 0) > 0 }
            Row(Modifier.fillMaxWidth()) {
                for (index in start..start + 6) {
                    val item = days.getOrNull(index)
                    if (item == null) Spacer(Modifier.weight(1f))
                    else RosterCell(item, item.date == today, item.date == picked, dots, count == 7, onDay, Modifier.weight(1f))
                }
            }
        }
    }
    if (overflow in 1 until Int.MAX_VALUE) {
        Text("좌우로 밀어 날짜 보기", color = secondary, fontSize = 11.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
    }
}

private fun dateInk(day: DayOfWeek, normal: Color, surface: Color) = when (day) {
    DayOfWeek.SUNDAY -> ThemeState.palette.sundayInk
    DayOfWeek.SATURDAY -> ThemeState.palette.saturdayInk
    else -> normal
}.readableOn(surface)

@Composable
private fun RosterCell(
    item: RosterDay, today: Boolean, picked: Boolean, dots: Boolean, weekly: Boolean, onDay: (LocalDate) -> Unit,
    modifier: Modifier
) {
    val date = item.date
    val palette = ThemeState.palette
    val surface = blockBackground()
    val accent = ThemeState.accentColor.controlOn(surface)
    val label = buildString {
        if (today) append("오늘, ")
        append("${date.year}년 ${date.monthValue}월 ${date.dayOfMonth}일 ")
        append(date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.KOREAN))
        item.duties.forEach { duty ->
            append(", ${shiftKindName(duty.kind)}")
            duty.leave?.let { append(", ${leaveName(it)}") }
        }
        if (item.taskCount > 0) append(", 할 일 ${item.taskCount}개")
    }
    val prefix = if (weekly) "work-week" else "work-month"
    Column(
        modifier.testTag("$prefix-$date").clip(RoundedCornerShape(9.dp))
            .clickable(role = Role.Button, onClickLabel = "근무와 일정 보기") { onDay(date) }
            .clearAndSetSemantics { contentDescription = label; selected = picked }
            .heightIn(min = 48.dp).padding(horizontal = 1.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val stamp = if ((today || picked) && ThemeState.styleSkin.isCozy && LocalDensity.current.fontScale <= 1.25f)
            DiaryStamp else CircleShape
        Box(Modifier.background(if (today) accent else Color.Transparent, stamp)
            .then(if (picked && !today) Modifier.border(1.5.dp, accent, stamp) else Modifier)
            .size(with(LocalDensity.current) { 14.sp.toDp() * 2 }), contentAlignment = Alignment.Center) {
            Text(date.dayOfMonth.toString(), fontSize = 14.sp,
                fontWeight = if (today) FontWeight.Bold else FontWeight.Medium,
                color = if (today) Color.White.readableOn(accent) else dateInk(date.dayOfWeek, palette.textPrimary, surface))
        }
        item.duties.forEach { duty ->
            RosterBadge(duty.kind, workShiftColor(duty.kind, palette.isDark) ?: accent)
            duty.leave?.let {
                Text(leaveName(it), fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center, letterSpacing = 0.sp, color = leaveColor(it).readableOn(surface),
                    modifier = Modifier.padding(top = 2.dp))
            }
        }
        if (dots) {
            Row(Modifier.height(7.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(item.taskCount.coerceAtMost(3)) {
                    Box(Modifier.size(4.dp).clip(CircleShape).background(accent))
                }
            }
        }
    }
}

@Composable
private fun RosterBadge(label: String, tint: Color) {
    val fill = ThemeState.palette.labelFill(tint)
    Spacer(Modifier.height(2.dp))
    Text(label, color = tint.readableOn(fill), fontSize = 12.sp, lineHeight = 16.sp,
        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, letterSpacing = 0.sp,
        modifier = Modifier.widthIn(min = with(LocalDensity.current) { 12.sp.toDp() * 2 + 8.dp })
            .background(fill, RoundedCornerShape(7.dp)).padding(vertical = 2.dp))
}
