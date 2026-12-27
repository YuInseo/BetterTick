package com.bettertick.ui.screens.calendar.components

import com.bettertick.ui.theme.ThemeState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.shape.CircleShape
import com.bettertick.ui.theme.DiaryStamp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import com.bettertick.R
import com.bettertick.ui.screens.calendar.photos.LocalCalendarAlbum
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import com.bettertick.ui.theme.AppPrefs
import com.bettertick.ui.theme.saturdayInk
import com.bettertick.ui.theme.plannerSecondary
import com.bettertick.ui.theme.readableOn
import java.time.DayOfWeek
import androidx.compose.ui.unit.sp
import com.bettertick.data.model.SELECTABLE_LEAVE_TYPES
import com.bettertick.data.model.Task
import com.bettertick.data.model.usesWorkPresentation
import com.bettertick.data.model.leaveOn
import com.bettertick.data.model.calendarEntryTitle
import com.bettertick.data.model.normalizeShiftLabel
import com.bettertick.ui.screens.calendar.CalendarPrefs
import com.bettertick.ui.screens.calendar.LocalTaskColor
import com.bettertick.ui.screens.calendar.chipColors
import com.bettertick.ui.screens.tasks.components.leaveColor
import com.bettertick.ui.theme.DarkSurfaceVariant
import com.bettertick.ui.theme.TextTertiary
import com.bettertick.ui.theme.sundayInk
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import java.time.LocalDate
import java.time.YearMonth

// File-scope constants — previously allocated on every DayCell recomposition,
// which added GC churn during scroll.
private val DayCellBorderColor: Color
    get() = TextTertiary.copy(alpha = if (ThemeState.styleSkin.isCozy) 0.19f else 0.35f)

private data class MonthLanding(val month: YearMonth, val firstWeek: Int, val offset: Int = 0)

/**
 * Vertically scrollable calendar rendered week-by-week. Borders are drawn per
 * cell edge so each month's cells form a single continuous L-shaped outline
 * that flows naturally across shared week rows.
 */
@Composable
internal fun ScrollableMonthCalendar(
    months: List<YearMonth>,
    selectedDate: LocalDate?,
    lookup: TaskDateLookup,
    initialMonth: YearMonth,
    onDateSelected: (LocalDate) -> Unit,
    onVisibleMonthChanged: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
    grid: MonthCalendarGrid = rememberMonthCalendarGrid(months),
    initialDate: LocalDate? = null,
    preview: Boolean = false
) {
    val today = remember { LocalDate.now() }
    val weeks = grid.weeks
    var listState by rememberSaveable(grid, stateSaver = LazyListState.Saver) {
        mutableStateOf(LazyListState(grid.startIndex(initialMonth, initialDate)))
    }
    val calendarWeeks = grid.rows
    // Read only by the cell showing the 1st of a month, not by every row.
    val scrolling = remember { derivedStateOf { listState.isScrollInProgress } }
    val latestSelect = rememberUpdatedState(onDateSelected)
    val select: (LocalDate) -> Unit = remember { { d -> latestSelect.value(d) } }
    val latestVisibleMonth = rememberUpdatedState(onVisibleMonthChanged)
    val monthScores = remember(weeks) { VisibleMonthScores(weeks) }
    var visibleMonth by remember(grid) { mutableStateOf(initialMonth) }
    var landing by remember(grid) {
        mutableStateOf<MonthLanding?>(MonthLanding(initialMonth, grid.startIndex(initialMonth, initialDate)))
    }

    // When a date is selected, animate the calendar so the week containing
    // that date sits at the top of the viewport — the bottom card then has
    // room to stretch upward as the dominant content.
    LaunchedEffect(selectedDate, grid) {
        val target = selectedDate ?: return@LaunchedEffect
        val idx = grid.weekIndexFor(target)
        if (idx >= 0) listState.animateScrollToItem(idx)
    }

    // Track the month that occupies the largest visible area, weighted by
    // each week's visible height × number of cells belonging to that month.
    LaunchedEffect(listState, monthScores, preview) {
        if (preview) return@LaunchedEffect
        snapshotFlow {
            val layoutInfo = listState.layoutInfo
            val viewportStart = layoutInfo.viewportStartOffset
            val viewportEnd = layoutInfo.viewportEndOffset
            monthScores.clear()
            // This runs for every new scroll position, so keep date conversion,
            // grouping and map allocations out of the frame path.
            val visibleItems = layoutInfo.visibleItemsInfo
            for (i in visibleItems.indices) {
                val item = visibleItems[i]
                val visible = minOf(item.offset + item.size, viewportEnd) - maxOf(item.offset, viewportStart)
                monthScores.add(item.index, visible)
            }
            // A sparse February can occupy less of the screen than March. Keep the
            // requested month at its actual opening week, including a late-day reveal.
            landing?.takeIf {
                visibleItems.isNotEmpty() && listState.firstVisibleItemIndex == it.firstWeek &&
                    listState.firstVisibleItemScrollOffset == it.offset
            }?.month ?: monthScores.dominantMonth()
        }
            .filterNotNull()
            .distinctUntilChanged()
            .collect { month ->
                if (month != landing?.month) landing = null
                visibleMonth = month
                latestVisibleMonth.value(month)
            }
    }

    CalendarPages(
        current = visibleMonth,
        previous = visibleMonth.minusMonths(1).takeIf { it in months },
        next = visibleMonth.plusMonths(1).takeIf { it in months },
        page = listState,
        enabled = !preview,
        preloadDelayMillis = if (scrolling.value) null else 180L,
        createPage = { LazyListState(grid.startIndex(it, null)) },
        onDragStart = { listState.stopScroll() },
        onLanding = { month, page ->
            visibleMonth = month
            // The previous page can be a cached list opened partway through the month.
            landing = MonthLanding(month, page.firstVisibleItemIndex, page.firstVisibleItemScrollOffset)
            listState = page
        }, modifier = modifier
    ) { pageState, active, pageLayer ->
        LazyColumn(
            state = pageState,
            userScrollEnabled = active && !preview,
            flingBehavior = rememberCalendarFlingBehavior(),
            // Room under the last week so it can scroll clear of the floating buttons.
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = CalendarActionClearance),
            modifier = pageLayer.padding(horizontal = 8.dp)
        ) {
            // Stable key = first day of the week. Keeps item identity across
            // scroll and prevents full recomposition of every row when the list
            // shifts.
            items(
                count = weeks.size,
                key = { idx -> weeks[idx].first().toEpochDay() }
            ) { weekIdx ->
                CalendarWeekRow(
                    week = calendarWeeks[weekIdx],
                    today = today,
                    selectedDate = selectedDate,
                    lookup = lookup,
                    onDateSelected = select,
                    monthChips = scrolling
                )
            }
        }
    }
}

private fun List<LocalDate>.dominantMonth(): YearMonth {
    return this
        .groupingBy { YearMonth.from(it) }
        .eachCount()
        .entries
        .maxByOrNull { it.value }!!
        .key
}

/** Sunday-starting week (List of 7 LocalDates) containing [date]. */
fun weekContaining(date: LocalDate): List<LocalDate> {
    val sundayOffset = com.bettertick.ui.theme.AppPrefs.dayIndexInWeek(date.dayOfWeek) // offset from the user's week start
    val sunday = date.minusDays(sundayOffset.toLong())
    return (0..6).map { sunday.plusDays(it.toLong()) }
}

/** Keep calendar geometry across the month ↔ day switch, and refresh it for a new week-start preference. */
@Composable
internal fun rememberMonthCalendarGrid(months: List<YearMonth>): MonthCalendarGrid {
    val weekStart = com.bettertick.ui.theme.AppPrefs.weekStart
    return remember(months, weekStart) { MonthCalendarGrid(buildWeeks(months)) }
}

internal class MonthCalendarGrid(val weeks: List<List<LocalDate>>) {
    val rows = weeks.indices.map { w ->
        CalendarWeek(weeks[w], List(7) { d -> computeBorderEdges(w, d, weeks) })
    }

    // Reopen with no more than two rows above the selected week.
    fun startIndex(month: YearMonth, date: LocalDate?): Int {
        val first = weekIndexFor(month.atDay(1)).coerceAtLeast(0)
        val anchor = date?.let(::weekIndexFor) ?: -1
        return maxOf(first, anchor - 2)
    }

    fun weekIndexFor(date: LocalDate): Int {
        val start = weeks.firstOrNull()?.firstOrNull() ?: return -1
        val dayIndex = date.toEpochDay() - start.toEpochDay()
        if (dayIndex < 0 || dayIndex >= weeks.size.toLong() * 7) return -1
        return (dayIndex / 7).toInt()
    }
}

/** Build continuous weeks covering all [months], honoring the chosen starting day. */
private fun buildWeeks(months: List<YearMonth>): List<List<LocalDate>> {
    if (months.isEmpty()) return emptyList()
    val firstMonth = months.first()
    val lastMonth = months.last()
    val firstDay = firstMonth.atDay(1)
    val startOffset = com.bettertick.ui.theme.AppPrefs.dayIndexInWeek(firstDay.dayOfWeek)
    val start = firstDay.minusDays(startOffset.toLong())
    val lastDay = lastMonth.atEndOfMonth()
    val endOffset = (6 - com.bettertick.ui.theme.AppPrefs.dayIndexInWeek(lastDay.dayOfWeek) + 7) % 7
    val end = lastDay.plusDays(endOffset.toLong())

    val weeks = mutableListOf<List<LocalDate>>()
    var current = start
    while (!current.isAfter(end)) {
        weeks.add((0..6).map { current.plusDays(it.toLong()) })
        current = current.plusDays(7)
    }
    return weeks
}

@Composable
internal fun CalendarWeekdays() {
    val palette = ThemeState.palette
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp)) {
        AppPrefs.weekdayLabels().forEach { day ->
            Text(
                text = day,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = when (day) {
                    "일" -> palette.sundayInk
                    "토" -> palette.saturdayInk
                    else -> palette.plannerSecondary
                },
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )
        }
    }
}

// Reuse the chip metrics for the drag surface and both neighbouring swipe pages.
@Composable
internal fun weekStripHeight() = with(LocalDensity.current) {
    43.dp + (12.sp.toDp() + 4.dp) * MAX_CHIPS_PER_DAY
}

private fun CalendarWeek.rowHeight(lookup: TaskDateLookup, chipHeight: androidx.compose.ui.unit.Dp) =
    43.dp + chipHeight * days.maxOf { lookup.tasksOn(it).size }.coerceIn(1, MAX_CHIPS_PER_DAY)

/** Use the same rounding as the lazy list so the strip never drifts from its matching row. */
@Composable
internal fun MonthCalendarGrid.weekTopPx(date: LocalDate, lookup: TaskDateLookup): Float {
    val density = LocalDensity.current
    return remember(this, date, lookup, density) {
        with(density) {
            val chipHeight = 12.sp.toDp() + 4.dp
            (startIndex(YearMonth.from(date), date) until weekIndexFor(date)).sumOf {
                rows[it].rowHeight(lookup, chipHeight).roundToPx()
            }.toFloat()
        }
    }
}

/** Public so CalendarScreen can render a single week in compact mode. */
@Composable
fun WeekRow(
    week: List<LocalDate>,
    weekIdx: Int,
    allWeeks: List<List<LocalDate>>,
    today: LocalDate,
    selectedDate: LocalDate?,
    lookup: TaskDateLookup,
    onDateSelected: (LocalDate) -> Unit,
    showMonthChips: Boolean = false,
    /** Fixed row height; null fits the row to its busiest day (1–3 chips). */
    height: androidx.compose.ui.unit.Dp? = null
) {
    val calendarWeek = remember(week, weekIdx, allWeeks) {
        CalendarWeek(week, List(7) { dayIdx -> computeBorderEdges(weekIdx, dayIdx, allWeeks) })
    }
    val chips = remember(showMonthChips) { if (showMonthChips) mutableStateOf(true) else null }
    val latestSelect = rememberUpdatedState(onDateSelected)
    val select: (LocalDate) -> Unit = remember { { d -> latestSelect.value(d) } }
    CalendarWeekRow(calendarWeek, today, selectedDate, lookup, select, chips, height)
}

/** One week of days with their border edges; immutable so rows can skip. */
@androidx.compose.runtime.Immutable
internal class CalendarWeek(val days: List<LocalDate>, val edges: List<BorderEdges>)

@Composable
private fun CalendarWeekRow(
    week: CalendarWeek,
    today: LocalDate,
    selectedDate: LocalDate?,
    lookup: TaskDateLookup,
    onDateSelected: (LocalDate) -> Unit,
    monthChips: androidx.compose.runtime.State<Boolean>?,
    height: androidx.compose.ui.unit.Dp? = null
) {
    // Rows only as tall as their chips need, so a week of one-chip days
    // doesn't leave a blank band above the next week's dates.
    val chipHeight = with(LocalDensity.current) { 12.sp.toDp() + 4.dp }
    val rowHeight = height ?: remember(week, lookup, chipHeight) {
        week.rowHeight(lookup, chipHeight)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight)
    ) {
        week.days.forEachIndexed { dayIdx, date ->
            DayCell(
                date = date,
                isToday = date == today,
                isSelected = date == selectedDate,
                focused = date == (selectedDate ?: today),
                lookup = lookup,
                monthChips = monthChips,
                edges = week.edges[dayIdx],
                onDateSelected = onDateSelected,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
    }
}

private const val MAX_CHIPS_PER_DAY = 3

private val RoomyDateBadge = RoundedCornerShape(10.dp)

@androidx.compose.runtime.Immutable
internal data class BorderEdges(
    val top: Boolean,
    val right: Boolean,
    val bottom: Boolean,
    val left: Boolean
)

/** A cell draws a border on an edge if the neighbor is a different month. */
private fun computeBorderEdges(
    weekIdx: Int,
    dayIdx: Int,
    weeks: List<List<LocalDate>>
): BorderEdges {
    val current = weeks[weekIdx][dayIdx]
    val currentYm = YearMonth.from(current)

    fun sameMonthAt(w: Int, d: Int): Boolean {
        if (w < 0 || w > weeks.lastIndex) return false
        if (d < 0 || d > 6) return false
        return YearMonth.from(weeks[w][d]) == currentYm
    }

    return BorderEdges(
        top = !sameMonthAt(weekIdx - 1, dayIdx),
        right = !sameMonthAt(weekIdx, dayIdx + 1),
        bottom = !sameMonthAt(weekIdx + 1, dayIdx),
        left = !sameMonthAt(weekIdx, dayIdx - 1)
    )
}

@Composable
private fun DayCell(
    date: LocalDate,
    isToday: Boolean,
    isSelected: Boolean,
    focused: Boolean,
    lookup: TaskDateLookup,
    monthChips: androidx.compose.runtime.State<Boolean>?,
    edges: BorderEdges,
    onDateSelected: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val cozy = ThemeState.styleSkin.isCozy
    val focus = ThemeState.palette.focusAccent
    val palette = ThemeState.palette
    val primary = MaterialTheme.colorScheme.primary
    val dateAccent = if (focused && focus != null) focus else if (cozy) primary
        else remember(primary, palette) { primary.readableOn(palette.background, 3f) }
    val maxVisibleTasks = MAX_CHIPS_PER_DAY
    val tasks = lookup.tasksOn(date)
    val leaveTypes = remember(tasks, date) {
        tasks.mapNotNull { task ->
            task.takeIf { it.usesWorkPresentation() }?.leaveOn(date)?.takeIf { it in SELECTABLE_LEAVE_TYPES }
        }.distinct()
    }
    val leaveInk = leaveTypes.firstOrNull()?.let { calendarLeaveInk(it, ThemeState.isDark) }
    // Only the 1st of a month subscribes to the scrolling state.
    val showMonthChip = date.dayOfMonth == 1 && monthChips?.value == true
    // Give enlarged digits room inside the selection border without moving the week below.
    val badgeWidth = with(LocalDensity.current) { maxOf(30.dp, 14.sp.toDp() * 1.25f + 7.dp) }

    Column(
        modifier = modifier
            .drawBehind {
                if (monthChips == null) return@drawBehind
                val sw = 1.dp.toPx()
                val w = size.width
                val h = size.height
                if (edges.top) drawLine(DayCellBorderColor, Offset(0f, 0f), Offset(w, 0f), sw)
                if (edges.bottom) drawLine(DayCellBorderColor, Offset(0f, h), Offset(w, h), sw)
                if (edges.left && date.dayOfMonth == 1) drawLine(DayCellBorderColor, Offset(0f, 0f), Offset(0f, h), sw)
                if (edges.right && date.dayOfMonth == date.lengthOfMonth()) drawLine(DayCellBorderColor, Offset(w, 0f), Offset(w, h), sw)
            }
            .clickable { onDateSelected(date) }
            .semantics { selected = isSelected }
            .padding(1.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(4.dp))
        // Keep the same badge box in both states so the day cell
        // never shifts when the "4월" chip appears — only the text swaps.
        val count = LocalCalendarAlbum.current?.byDay?.get(date)?.size ?: 0
        // Keep the wider shoulders around enlarged digits and the photo corner.
        val badgeShape = when {
            !cozy -> CircleShape
            count > 0 || LocalDensity.current.fontScale > 1.25f -> RoomyDateBadge
            else -> DiaryStamp
        }
        val markerSize = when {
            count == 0 -> 0.dp
            LocalDensity.current.fontScale > 1.6f -> 10.dp
            LocalDensity.current.fontScale > 1.2f -> 12.dp
            else -> 14.dp
        }
        // Anchor the photo to the date's corner, independent of the column width.
        // The four dp above the badge are already reserved in every week row.
        Box(Modifier.width(badgeWidth + markerSize).height(30.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(width = badgeWidth, height = 30.dp)
                    .then(
                        when {
                            isSelected && leaveInk != null -> Modifier
                                .background(selectedDateBadgeTint(leaveInk), badgeShape)
                                .border(1.5.dp, dateAccent, badgeShape)
                            isSelected -> Modifier.background(dateAccent, badgeShape)
                            isToday -> Modifier
                                .border(if (cozy) 1.dp else 1.5.dp,
                                    if (cozy) dateAccent.copy(alpha = .78f) else dateAccent, badgeShape)
                            else -> Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (showMonthChip) "${date.monthValue}월" else date.dayOfMonth.toString(),
                    fontSize = if (showMonthChip) with(LocalDensity.current) {
                        minOf(11.sp.toDp(), (badgeWidth - 5.dp) / 2.2f).toSp()
                    } else 14.sp,
                    lineHeight = 17.sp,
                    modifier = if (leaveTypes.isEmpty()) Modifier else Modifier.semantics {
                        stateDescription = leaveTypes.joinToString(", ")
                    },
                    fontWeight = if (isToday || isSelected || showMonthChip || leaveInk != null) FontWeight.Bold else FontWeight.Medium,
                    color = when {
                        leaveInk != null -> leaveInk
                        isSelected -> MaterialTheme.colorScheme.onPrimary.readableOn(dateAccent)
                        isToday -> dateAccent.readableOn(palette.background)
                        isCalendarRedDay(date) -> palette.sundayInk
                        date.dayOfWeek == DayOfWeek.SATURDAY -> palette.saturdayInk
                        else -> MaterialTheme.colorScheme.onBackground
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false
                )
            }
            if (count > 0) {
                Icon(painterResource(R.drawable.ic_calendar_photo_mark), "사진 ${count}장",
                    modifier = Modifier.align(Alignment.TopEnd)
                        .offset(y = (-4).dp)
                        .size(markerSize)
                        .background(palette.background, RoundedCornerShape(32)),
                    tint = dateAccent.readableOn(palette.background))
            }
        }

        if (tasks.isNotEmpty()) {
            Spacer(modifier = Modifier.height(3.dp))
            val visibleTasks = tasks.take(maxVisibleTasks)
            val overflow = tasks.size - visibleTasks.size

            visibleTasks.forEachIndexed { index, task ->
                val isLastWithOverflow = overflow > 0 && index == visibleTasks.lastIndex
                if (isLastWithOverflow) {
                    // Last visible chip shares its row with the overflow badge
                    // so the hidden-count reads "after the last task" rather
                    // than stacked on its own line below the chip list.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CalendarTaskChip(
                            task = task,
                            modifier = Modifier.weight(1f),
                            day = date,
                            focused = focused
                        )
                        Spacer(modifier = Modifier.size(2.dp))
                        Text(
                            text = "+$overflow",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.plannerSecondary
                        )
                    }
                } else {
                    CalendarTaskChip(task = task, day = date, focused = focused)
                }
                Spacer(modifier = Modifier.height(2.dp))
            }
        }
    }
}

/**
 * Month-grid / week-strip chip. Color comes from 옵션 보기 > 색상 (via
 * [LocalTaskColor]) and its paint from 스타일; 자세히 보기 prefixes the start
 * time of timed tasks.
 */
@Composable
fun CalendarTaskChip(
    task: Task,
    modifier: Modifier = Modifier.fillMaxWidth(),
    /** Cell date — lets a 근무 chip show the 병가 / 지휴 used that day. */
    day: java.time.LocalDate? = null,
    /** False hides the leading "9:00 " — the week strip shows titles only. */
    showTime: Boolean = com.bettertick.ui.screens.calendar.LocalChipShowTime.current,
    focused: Boolean = false
) {
    val isShift = day != null && task.usesWorkPresentation()
    val leave = if (isShift) task.leaveOn(day) else null
    val title = task.calendarEntryTitle(day)
    val label = when {
        leave == null -> title
        androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.2f -> leave
        else -> "${normalizeShiftLabel(title)} $leave"
    }
    val colors = chipColors(
        com.bettertick.ui.screens.tasks.components.shiftAwareColor(task, day, LocalTaskColor.current(task)),
        task.isCompleted,
        focused = focused && !isShift
    )
    // On narrow days, preserve the leave label instead of clipping it after the time.
    val time = if (leave == null && showTime && CalendarPrefs.showDetails) {
        task.dueDate?.toDate()?.toInstant()?.atZone(java.time.ZoneId.systemDefault())?.toLocalTime()
            ?.takeIf { it != java.time.LocalTime.MIDNIGHT }
            ?.let { "${it.hour}:${if (it.minute < 10) "0" else ""}${it.minute} " } ?: ""
    } else ""
    val chipShape = if (ThemeState.styleSkin.isCozy) CozyCalendarChipShape else ClassicCalendarChipShape
    val bar = colors.bar
    // Filled/tinted chips don't need a clipping layer: just draw the rounded background.
    // Only a leading stripe must be clipped at its ends.
    val chipPaint = if (bar == null) Modifier.background(colors.background, chipShape)
        else Modifier.clip(chipShape).background(colors.background).drawBehind {
            drawRect(bar, size = size.copy(width = 1.5.dp.toPx()))
        }
    Row(
        modifier = modifier.then(chipPaint),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val decoration = if (task.isCompleted) androidx.compose.ui.text.style.TextDecoration.LineThrough else null
        Spacer(Modifier.width(2.dp))
        if (time.isNotEmpty()) {
            // A large font or the +N badge can squeeze out the entire title.
            // Measure in the actual cell and reserve room for two Korean characters.
            Text(time, fontSize = 9.sp, lineHeight = 12.sp, color = colors.content,
                maxLines = 1, softWrap = false, textDecoration = decoration,
                modifier = Modifier.layout { measurable, constraints ->
                    val prefix = measurable.measure(constraints)
                    val minTitle = 8.sp.roundToPx() * minOf(2, label.length) + 2.dp.roundToPx()
                    if (prefix.width + minTitle <= constraints.maxWidth) {
                        layout(prefix.width, prefix.height) { prefix.placeRelative(0, 0) }
                    } else layout(0, 0) {}
                })
        }
        Text(label, fontSize = if (time.isEmpty() && leave == null) 10.sp else 9.sp,
            lineHeight = 12.sp, color = colors.content, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Clip, textDecoration = decoration,
            modifier = Modifier.padding(top = 1.dp, bottom = 1.dp, end = 2.dp))
    }
}

private val CozyCalendarChipShape = RoundedCornerShape(4.dp)
private val ClassicCalendarChipShape = RoundedCornerShape(2.dp)

/** Translucent badge keeps leave ink legible without adding a solid color block. */
internal fun selectedDateBadgeTint(ink: Color): Color = ink.copy(alpha = .12f)

internal fun calendarLeaveInk(type: String, dark: Boolean, cozy: Boolean = ThemeState.styleSkin.isCozy): Color {
    if (dark) {
        if (!cozy) return leaveColor(type)
        if (type == "특휴") return Color(0xFFE4A397)
        return Color.White.copy(alpha = .35f).compositeOver(leaveColor(type))
    }
    val ink = when (type) {
        "병가" -> Color(0xFFB82E25)
        "전병가" -> Color(0xFFAB315A)
        "후병가" -> Color(0xFF923877)
        "연차" -> Color(0xFF1D7440)
        "전반차" -> Color(0xFF187459)
        "후반차" -> Color(0xFF216D62)
        "특휴" -> Color(0xFF8F5907)
        else -> Color(0xFF6D44C9) // 지휴
    }
    // The selected date has an additional 12% tint behind its number.
    return if (cozy) Color.Black.copy(alpha = .42f).compositeOver(ink) else ink
}

internal val CalendarRedDay: Color
    get() = if (ThemeState.styleSkin.isCozy) ThemeState.palette.sundayInk else Color(0xFFE5483F)

/** Sundays and Korean public holidays (with the user's own corrections) show in red. */
internal fun isCalendarRedDay(date: LocalDate): Boolean =
    com.bettertick.data.model.KoreanHolidays.isRedDay(date)
