package com.bettertick.ui.screens.tasks.components

import com.bettertick.ui.theme.TextPrimary
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalDensity
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.readableOn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.bettertick.ui.theme.AppPrefs
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bettertick.ui.theme.DarkSurface
import com.bettertick.ui.theme.DarkSurfaceVariant
import com.bettertick.ui.theme.TextSecondary
import com.bettertick.ui.theme.TextTertiary
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth

/**
 * Full date picker reachable from the quick-pick sheet's "날짜 선택" tile.
 * View-only for now — selection state is internal; callers get the final
 * result through [onConfirm].
 *
 * Rendered as a centered [Dialog] to match the reference. A bottom sheet
 * felt wrong for this surface because the calendar grid plus the options
 * list plus the footer buttons pushed the important action buttons to the
 * bottom of the screen where they competed with the nav bar.
 *
 * Layout:
 *  [날짜 | 지속 시간]  tab row
 *  month label + < > nav
 *  7-column date grid
 *  options list (시간 / 알림 / 반복)
 *  footer:  삭제 (left)      취소  확인 (right)
 */
@Composable
fun TaskDatePickerSheet(
    initialDate: LocalDate = LocalDate.now(),
    initialTime: LocalTime? = null,
    initialDurationMinutes: Int = 60,
    initialRepeat: RepeatChoice = RepeatChoice.None,
    initialRepeatEnd: RepeatEnd = RepeatEnd.Never,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onConfirm: (LocalDate, LocalTime?, Int, RepeatChoice, RepeatEnd) -> Unit,
    /** Saved reminder offsets; null = default (15분 전 once a time is set). */
    initialReminders: List<Int>? = null,
    /** Called with the chosen 알림 offsets right before [onConfirm]. */
    onRemindersChosen: (List<Int>) -> Unit = {},
    openTimePicker: Boolean = false,
    openRepeatPicker: Boolean = false,
    // 반복 > 근무 패턴 반복. 이 블록의 날짜를 기준으로 근무 패턴 설정을 연다.
    onShiftPatternRequested: ((LocalDate) -> Unit)? = null,
    /** Actual first day when editing a series from a later calendar occurrence. */
    seriesStart: LocalDate? = null
) {
    var selectedTab by remember { mutableStateOf(DateTab.Date) }
    var visibleMonth by remember { mutableStateOf(YearMonth.from(initialDate)) }
    // Time / alarm / repeat state — seeded from the task's persisted values
    // so reopening the picker shows what's already saved. Selecting a time
    // auto-populates a default alarm of 15분 전 so users don't have to
    // configure it separately for the common case.
    var selectedTime by remember { mutableStateOf(initialTime) }
    var alarmChoice by remember {
        mutableStateOf<AlarmChoice>(
            when {
                initialReminders != null -> initialReminders.firstOrNull()?.let { alarmChoiceFromMinutes(it) } ?: AlarmChoice.None
                initialTime != null -> AlarmChoice.Preset(15)
                else -> AlarmChoice.None
            }
        )
    }
    // A date-only change must not replace several saved reminders with just the first.
    val initialAlarm = remember { alarmChoice }
    var persistentAlarm by remember { mutableStateOf(false) }
    var repeatChoice by remember { mutableStateOf(initialRepeat) }
    var repeatEnd by remember { mutableStateOf(initialRepeatEnd) }
    var showTimePicker by remember { mutableStateOf(openTimePicker) }
    var showAlarmPicker by remember { mutableStateOf(false) }
    var showCustomAlarmPicker by remember { mutableStateOf(false) }
    var showRepeatPicker by remember { mutableStateOf(openRepeatPicker) }
    var showCustomRepeat by remember { mutableStateOf(false) }
    var showRepeatEndPicker by remember { mutableStateOf(false) }

    // Duration-tab state — seed start from the task's saved time (falling
    // back to 오후 2시) and end from start + saved duration. Lives alongside
    // date state so switching tabs preserves the user's in-progress picks.
    val seedTime = initialTime ?: LocalTime.of(14, 0)
    val seedDuration = if (initialDurationMinutes > 0) initialDurationMinutes else 60
    var durationStart by remember {
        mutableStateOf(LocalDateTime.of(initialDate, seedTime))
    }
    var durationEnd by remember {
        mutableStateOf(LocalDateTime.of(initialDate, seedTime).plusMinutes(seedDuration.toLong()))
    }
    var durationAllDay by remember { mutableStateOf(initialTime == null && seriesStart != null) }
    // Lifted from DurationContent so the TabRow + Footer below can
    // collapse while the wheel-picker (시작/끝) view is active. Otherwise
    // 날짜/지속시간 tabs + 삭제/취소/확인 bleed through the advanced UI.
    var durationAdvanced by remember { mutableStateOf(false) }

    // Both tabs edit the same local day and range. Switching tabs must not seed a
    // fresh time or discard a duration that was already adjusted in the timeline.
    var durationEdited by remember { mutableStateOf(false) }
    val selectedDate = durationStart.toLocalDate()
    fun moveStart(value: LocalDateTime) {
        val length = java.time.Duration.between(durationStart, durationEnd)
        durationStart = value
        durationEnd = value.plus(length)
    }
    val removingRepeat = initialRepeat != RepeatChoice.None && repeatChoice == RepeatChoice.None
    val start = scheduleStart(seriesStart, initialDate, selectedDate, removingRepeat)
    val endTooEarly = seriesStart != null && repeatChoice != RepeatChoice.None &&
        (repeatEnd as? RepeatEnd.ByDate)?.date?.isBefore(start) == true
    var pending by remember { mutableStateOf<SeriesChange?>(null) }

    fun applySelection() {
        // Only commit reminders after the user accepts any series-wide change.
        onRemindersChosen(
            if (initialReminders != null && initialAlarm == alarmChoice) initialReminders
            else alarmChoice.toMinutes()
        )
        val dateTab = selectedTab == DateTab.Date
        val time = if (dateTab) selectedTime else if (durationAllDay) null else durationStart.toLocalTime()
        val minutes = if ((dateTab && !durationEdited) || durationAllDay) initialDurationMinutes else java.time.Duration
            .between(durationStart, durationEnd).toMinutes().toInt().coerceAtLeast(1)
        onConfirm(start, time, minutes, repeatChoice, if (removingRepeat) RepeatEnd.Never else repeatEnd)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 440.dp).fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(DarkSurface)
                .then(if (durationAdvanced) Modifier else
                     Modifier.verticalScroll(rememberScrollState()))
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            if (!durationAdvanced) {
                TabRow(
                    selected = selectedTab,
                    onSelect = { selectedTab = it }
                )
                if (seriesStart != null) {
                    val scope = when {
                        removingRepeat -> "반복 해제 · ${selectedDate.koreanDate()}만 유지"
                        start != seriesStart -> "반복 전체 · 새 시작일 ${start.koreanDate()}"
                        else -> "반복 전체 · ${seriesStart.koreanDate()} 시작"
                    }
                    Text(scope, Modifier.fillMaxWidth().padding(top = 12.dp),
                        color = TextSecondary.readableOn(DarkSurface), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(16.dp))
            }

            if (selectedTab == DateTab.Date) {
                MonthNav(
                    month = visibleMonth,
                    onPrev = { visibleMonth = visibleMonth.minusMonths(1) },
                    onNext = { visibleMonth = visibleMonth.plusMonths(1) }
                )

                Spacer(Modifier.height(12.dp))

                DayOfWeekHeader()

                Spacer(Modifier.height(4.dp))

                DateGrid(
                    month = visibleMonth,
                    selected = selectedDate,
                    onSelect = { moveStart(it.atTime(durationStart.toLocalTime())) }
                )

                Spacer(Modifier.height(20.dp))

                ScheduleOptions(
                    timeLabel = selectedTime?.let(AppPrefs::formatTime),
                    alarmLabel = if (alarmChoice is AlarmChoice.None) null else alarmChoice.displayLabel(),
                    repeatLabel = if (repeatChoice is RepeatChoice.None) null else repeatChoice.displayLabel(selectedDate),
                    repeatEndLabel = if (repeatEnd is RepeatEnd.Never) null else repeatEnd.displayLabel(),
                    onTimeClick = { showTimePicker = true },
                    onAlarmClick = { showAlarmPicker = true },
                    onRepeatClick = { showRepeatPicker = true },
                    onRepeatEndClick = { showRepeatEndPicker = true },
                    onTimeClear = {
                        selectedTime = null
                        durationAllDay = true
                        alarmChoice = AlarmChoice.None
                        persistentAlarm = false
                    },
                    onAlarmClear = {
                        alarmChoice = AlarmChoice.None
                        persistentAlarm = false
                    },
                    onRepeatClear = {
                        repeatChoice = RepeatChoice.None
                        repeatEnd = RepeatEnd.Never
                    },
                    onRepeatEndClear = { repeatEnd = RepeatEnd.Never }
                )
            } else {
                DurationContent(
                    startDateTime = durationStart,
                    endDateTime = durationEnd,
                    isAllDay = durationAllDay,
                    onStartChange = {
                        durationStart = it
                        selectedTime = it.toLocalTime()
                        visibleMonth = YearMonth.from(it)
                        durationEdited = true
                    },
                    onEndChange = { durationEnd = it; durationEdited = true },
                    onAllDayChange = {
                        durationAllDay = it
                        selectedTime = if (it) null else durationStart.toLocalTime()
                    },
                    alarmChoice = alarmChoice,
                    repeatChoice = repeatChoice,
                    repeatEnd = repeatEnd,
                    onAlarmClick = { showAlarmPicker = true },
                    onRepeatClick = { showRepeatPicker = true },
                    onRepeatEndClick = { showRepeatEndPicker = true },
                    onAlarmClear = {
                        alarmChoice = AlarmChoice.None
                        persistentAlarm = false
                    },
                    onRepeatClear = {
                        repeatChoice = RepeatChoice.None
                        repeatEnd = RepeatEnd.Never
                    },
                    onRepeatEndClear = { repeatEnd = RepeatEnd.Never },
                    onRepeatUntil = { until ->
                        if (until != null) {
                            // Keep a rule the user already chose; otherwise
                            // repeat the block every day up to [until].
                            if (repeatChoice is RepeatChoice.None) repeatChoice = RepeatChoice.Daily
                            repeatEnd = RepeatEnd.ByDate(until)
                        } else {
                            // Picked the start day itself → single block.
                            if (repeatChoice is RepeatChoice.Daily) repeatChoice = RepeatChoice.None
                            repeatEnd = RepeatEnd.Never
                        }
                    },
                    advanced = durationAdvanced,
                    onAdvancedChange = { durationAdvanced = it }
                )
            }

            if (!durationAdvanced) {
                Spacer(Modifier.height(16.dp))
            }

            if (!durationAdvanced && endTooEarly) {
                Text("시작일보다 종료일이 빨라요. 반복 종료일을 다시 선택해 주세요.",
                    color = MaterialTheme.colorScheme.error.readableOn(DarkSurface),
                    style = MaterialTheme.typography.bodyMedium)
            }
            if (!durationAdvanced) Footer(
                onDelete = { if (seriesStart == null) onDelete() else pending = SeriesChange.CLEAR },
                onCancel = onDismiss,
                canConfirm = !endTooEarly,
                onConfirm = {
                    when {
                        seriesStart == null -> applySelection()
                        removingRepeat -> pending = SeriesChange.STOP
                        start != seriesStart -> pending = SeriesChange.START
                        else -> applySelection()
                    }
                }
            )

            Spacer(Modifier.height(8.dp))
        }
    }

    pending?.let { change ->
        SeriesChangeDialog(change, start, seriesStart, onBack = { pending = null }) {
            pending = null
            if (change == SeriesChange.CLEAR) onDelete() else applySelection()
        }
    }

    if (showTimePicker) {
        TaskTimePickerDialog(
            initialHour = selectedTime?.hour ?: 9,
            initialMinute = selectedTime?.minute ?: 0,
            onDismiss = { showTimePicker = false },
            onConfirm = { h, m ->
                val time = LocalTime.of(h, m)
                selectedTime = time
                durationAllDay = false
                moveStart(selectedDate.atTime(time))
                if (initialTime == null && seriesStart == null && !durationEdited) {
                    durationEnd = durationStart.plusMinutes(30)
                }
                // Default to 15분 전 when the user hasn't explicitly set an
                // alarm. This matches the reference app's default: most
                // users want a short heads-up rather than a fire-at-time
                // alarm. Cleared via the X on the 알림 row.
                if (alarmChoice is AlarmChoice.None) alarmChoice = AlarmChoice.Preset(15)
                showTimePicker = false
            }
        )
    }

    if (showAlarmPicker) {
        AlarmPickerDialog(
            current = alarmChoice,
            persistent = persistentAlarm,
            onDismiss = { showAlarmPicker = false },
            onPresetSelected = {
                alarmChoice = it
                showAlarmPicker = false
            },
            onCustomRequested = {
                // Hand off to the custom wheel dialog. Keep AlarmPicker
                // dismissed so it's not stacked behind; the user returns
                // straight to the date sheet on confirm/cancel.
                showAlarmPicker = false
                showCustomAlarmPicker = true
            },
            onPersistentChange = { persistentAlarm = it }
        )
    }

    if (showCustomAlarmPicker) {
        val existing = alarmChoice as? AlarmChoice.Custom
        CustomAlarmDialog(
            initialDays = existing?.days ?: 0,
            initialHours = existing?.hours ?: 0,
            initialMinutes = existing?.minutes ?: 15,
            onDismiss = { showCustomAlarmPicker = false },
            onConfirm = { d, h, m ->
                alarmChoice = AlarmChoice.Custom(d, h, m)
                showCustomAlarmPicker = false
            }
        )
    }

    if (showRepeatPicker) {
        RepeatPickerDialog(
            current = repeatChoice,
            referenceDate = selectedDate,
            onDismiss = { showRepeatPicker = false },
            onPresetSelected = {
                repeatChoice = it
                showRepeatPicker = false
            },
            onCustomRequested = {
                // Swap the preset list for the fullscreen editor. Only
                // one of these is visible at a time by design.
                showRepeatPicker = false
                showCustomRepeat = true
            },
            onShiftPatternRequested = onShiftPatternRequested?.let { request ->
                {
                    showRepeatPicker = false
                    request(selectedDate)
                }
            }
        )
    }

    if (showCustomRepeat) {
        CustomRepeatDialog(
            initial = repeatChoice as? RepeatChoice.Custom,
            referenceDate = selectedDate,
            onDismiss = { showCustomRepeat = false },
            onConfirm = { custom ->
                repeatChoice = custom
                showCustomRepeat = false
            }
        )
    }

    if (showRepeatEndPicker) {
        RepeatEndDialog(
            initial = repeatEnd,
            referenceDate = selectedDate,
            onDismiss = { showRepeatEndPicker = false },
            onConfirm = {
                repeatEnd = it
                showRepeatEndPicker = false
            }
        )
    }
}

/**
 * Calendar-only dialog opened from the 지속 시간 tab's date card. Same
 * month nav + grid as the 날짜 tab, without tabs or option rows. Dates
 * before [minDate] are dimmed and not selectable.
 */
@Composable
internal fun DateOnlyCalendarDialog(
    initialDate: LocalDate,
    minDate: LocalDate? = null,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    var selectedDate by remember { mutableStateOf(initialDate) }
    var visibleMonth by remember { mutableStateOf(YearMonth.from(initialDate)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 440.dp).fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(DarkSurface)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            MonthNav(
                month = visibleMonth,
                onPrev = { visibleMonth = visibleMonth.minusMonths(1) },
                onNext = { visibleMonth = visibleMonth.plusMonths(1) }
            )

            Spacer(Modifier.height(12.dp))

            DayOfWeekHeader()

            Spacer(Modifier.height(4.dp))

            DateGrid(
                month = visibleMonth,
                selected = selectedDate,
                onSelect = { selectedDate = it },
                minDate = minDate
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(Modifier.weight(1f))
                Text(
                    text = "취소",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clickable { onDismiss() }
                        .padding(vertical = 8.dp, horizontal = 12.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "확인",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clickable { onConfirm(selectedDate) }
                        .padding(vertical = 8.dp, horizontal = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun TabRow(
    selected: DateTab,
    onSelect: (DateTab) -> Unit
) {
    Row {
        DateTab.entries.forEach { tab ->
            val isSelected = tab == selected
            Column(
                modifier = Modifier
                    .clickable { onSelect(tab) }
                    .padding(end = 20.dp)
            ) {
                Text(
                    text = tab.label,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = (if (isSelected) MaterialTheme.colorScheme.primary else TextSecondary).readableOn(DarkSurface)
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .height(2.dp)
                        .width(if (isSelected) 28.dp else 0.dp)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

@Composable
private fun MonthNav(
    month: YearMonth,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${month.year}년 ${month.monthValue}월",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onPrev) {
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                contentDescription = "이전 달",
                tint = TextSecondary
            )
        }
        Spacer(Modifier.width(8.dp))
        IconButton(onClick = onNext) {
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = "다음 달",
                tint = TextSecondary
            )
        }
    }
}

@Composable
private fun DayOfWeekHeader() {
    Row(modifier = Modifier.fillMaxWidth()) {
        com.bettertick.ui.theme.AppPrefs.weekdayLabels().forEach { label ->
            Text(
                text = label,
                fontSize = 12.sp,
                color = TextTertiary.readableOn(DarkSurface),
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DateGrid(
    month: YearMonth,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
    minDate: LocalDate? = null
) {
    val firstDay = month.atDay(1)
    val startOffset = com.bettertick.ui.theme.AppPrefs.dayIndexInWeek(firstDay.dayOfWeek)
    val daysInMonth = month.lengthOfMonth()
    val totalCells = startOffset + daysInMonth
    val weeks = (totalCells + 6) / 7

    Column(modifier = Modifier.fillMaxWidth()) {
        for (w in 0 until weeks) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (d in 0..6) {
                    val cellIdx = w * 7 + d
                    val dayNum = cellIdx - startOffset + 1
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        if (dayNum in 1..daysInMonth) {
                            val date = month.atDay(dayNum)
                            val enabled = minDate == null || !date.isBefore(minDate)
                            DateCell(
                                day = dayNum,
                                selected = date == selected,
                                enabled = enabled,
                                onClick = { onSelect(date) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DateCell(
    day: Int,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .then(
                if (selected) Modifier.background(MaterialTheme.colorScheme.primary) else Modifier
            )
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = day.toString(),
            maxLines = 1,
            fontSize = with(LocalDensity.current) { minOf(16.sp.toDp(), 23.dp).toSp() },
            lineHeight = with(LocalDensity.current) { minOf(20.sp.toDp(), 27.dp).toSp() },
            color = when {
                selected -> ThemeState.onAccentColor.readableOn(MaterialTheme.colorScheme.primary)
                enabled -> TextPrimary
                else -> TextTertiary.readableOn(DarkSurface, 3f)
            },
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
internal fun ScheduleOptions(
    timeLabel: String? = null,
    alarmLabel: String?,
    repeatLabel: String?,
    repeatEndLabel: String?,
    onTimeClick: (() -> Unit)? = null,
    onAlarmClick: () -> Unit,
    onRepeatClick: () -> Unit,
    onRepeatEndClick: () -> Unit,
    onTimeClear: () -> Unit = {},
    onAlarmClear: () -> Unit,
    onRepeatClear: () -> Unit,
    onRepeatEndClear: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(DarkSurfaceVariant)
    ) {
        if (onTimeClick != null) OptionRow(
            icon = Icons.Outlined.AccessTime,
            label = "시간",
            value = timeLabel ?: "없음",
            clearable = timeLabel != null,
            onClick = onTimeClick,
            onClear = onTimeClear
        )
        OptionRow(
            icon = Icons.Outlined.NotificationsNone,
            label = "알림",
            value = alarmLabel ?: "없음",
            clearable = alarmLabel != null,
            onClick = onAlarmClick,
            onClear = onAlarmClear
        )
        OptionRow(
            icon = Icons.Outlined.Refresh,
            label = "반복",
            value = repeatLabel ?: "없음",
            clearable = repeatLabel != null,
            onClick = onRepeatClick,
            onClear = onRepeatClear
        )
        // 반복 종료 only makes sense once a 반복 rule is set — otherwise the
        // end condition has nothing to bound. Hide the row entirely when
        // repeat is 없음 to keep the list tight.
        if (repeatLabel != null) {
            OptionRow(
                icon = Icons.Outlined.EventBusy,
                label = "반복 종료",
                value = repeatEndLabel ?: "없음",
                clearable = repeatEndLabel != null,
                onClick = onRepeatEndClick,
                onClear = onRepeatEndClear
            )
        }
    }
}

@Composable
private fun OptionRow(
    icon: ImageVector,
    label: String,
    value: String,
    clearable: Boolean,
    onClick: () -> Unit,
    onClear: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TextSecondary.readableOn(DarkSurfaceVariant, 3f),
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        val secondary = TextSecondary.readableOn(DarkSurfaceVariant)
        if (LocalDensity.current.fontScale > 1.25f) {
            Column(Modifier.weight(1f)) {
                Text(label, fontSize = 15.sp, color = TextPrimary)
                Text(value, fontSize = 14.sp, color = secondary)
            }
        } else {
            Text(label, fontSize = 15.sp, color = TextPrimary)
            Spacer(Modifier.width(8.dp))
            Text(value, fontSize = 14.sp, color = secondary, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.width(6.dp))
        if (clearable) {
            // Tap target is a separate Box so clearing doesn't also fire
            // the row's onClick (which would re-open the picker).
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clickable { onClear() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "$label 지우기",
                    tint = TextTertiary.readableOn(DarkSurfaceVariant, 3f),
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = TextTertiary.readableOn(DarkSurfaceVariant, 3f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

// The highlighted occurrence is a display date. It only becomes a new start if
// the user picks another day, or the date of a single task if repetition ends.
internal fun scheduleStart(
    seriesStart: LocalDate?, displayed: LocalDate, picked: LocalDate, removingRepeat: Boolean
): LocalDate = if (seriesStart != null && picked == displayed && !removingRepeat) seriesStart else picked

private fun LocalDate.koreanDate() = "${year}년 ${monthValue}월 ${dayOfMonth}일"

private enum class SeriesChange(val title: String, val action: String) {
    START("반복 시작일을 바꿀까요?", "시작일 변경"),
    STOP("반복을 해제할까요?", "반복 해제"),
    CLEAR("반복 일정을 지울까요?", "지우기")
}

@Composable
private fun SeriesChangeDialog(
    change: SeriesChange, start: LocalDate, previous: LocalDate?, onBack: () -> Unit, onApply: () -> Unit
) {
    val message = when (change) {
        SeriesChange.START -> if (previous != null && start.isBefore(previous)) {
            "시작일을 ${start.koreanDate()}로 앞당겨요. 반복 횟수가 정해져 있으면 마지막 날짜도 바뀔 수 있어요."
        } else {
            "${start.koreanDate()}부터 반복해요. 그전 일정은 달력에서 사라져요."
        }
        SeriesChange.STOP -> "${start.koreanDate()} 일정만 남고 다른 날짜에는 표시되지 않아요."
        SeriesChange.CLEAR -> "할 일은 남고 모든 날짜에서 반복 일정과 알림이 사라져요."
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onBack, containerColor = DarkSurface, tonalElevation = 0.dp,
        title = { Text(change.title, color = TextPrimary) },
        text = { Text(message, Modifier.verticalScroll(rememberScrollState()),
            color = TextSecondary.readableOn(DarkSurface)) },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onBack) {
                Text("돌아가기", color = TextSecondary.readableOn(DarkSurface))
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onApply) {
                Text(change.action, color = ThemeState.accentColor.readableOn(DarkSurface))
            }
        }
    )
}

@Composable
private fun Footer(
    onDelete: () -> Unit,
    onCancel: () -> Unit,
    canConfirm: Boolean,
    onConfirm: () -> Unit
) {
    val accent = ThemeState.accentColor.readableOn(DarkSurface)
    val large = LocalDensity.current.fontScale > 1.25f
    val clear: @Composable () -> Unit = {
        androidx.compose.material3.TextButton(onClick = onDelete) {
            Text("날짜 지우기", color = TextSecondary.readableOn(DarkSurface))
        }
    }
    if (large) clear()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (!large) clear()
        Spacer(Modifier.weight(1f))
        androidx.compose.material3.TextButton(onClick = onCancel) { Text("취소", color = accent) }
        androidx.compose.material3.TextButton(onClick = onConfirm, enabled = canConfirm) {
            Text("확인", color = if (canConfirm) accent else Color.Unspecified, fontWeight = FontWeight.Bold)
        }
    }
}

private enum class DateTab(val label: String) {
    Date("날짜"),
    Duration("지속 시간")
}

