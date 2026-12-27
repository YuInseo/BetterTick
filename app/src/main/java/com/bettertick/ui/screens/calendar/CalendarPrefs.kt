package com.bettertick.ui.screens.calendar

import android.content.Context
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.bettertick.ui.theme.controlOn
import com.bettertick.ui.theme.readableOn
import androidx.compose.ui.graphics.toArgb
import com.bettertick.data.model.Tag
import com.bettertick.data.model.Task
import com.bettertick.data.model.TaskList
import com.bettertick.data.model.isShiftTask
import com.bettertick.data.model.shiftKind
import com.bettertick.data.model.shiftKindOn
import com.bettertick.data.model.rotationKinds
import com.bettertick.data.model.showOnSchedule
import java.time.LocalDate
import com.bettertick.ui.theme.PriorityHigh
import com.bettertick.ui.theme.PriorityLow
import com.bettertick.ui.theme.PriorityMedium
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.TickPalette
import com.bettertick.ui.theme.plannerSecondary
import com.bettertick.ui.screens.calendar.photos.GalleryLayout
import java.time.ZoneId
import java.time.ZonedDateTime

/** 캘린더 ⋮ > 옵션 보기 > 색상 > 색상별. */
enum class CalendarColorBy(val key: String, val label: String, val description: String) {
    LIST("list", "목록", "작업은 목록의 색상으로 표시됩니다 (텍스트의 명확성을 보장하기 위해 색상이 약간 조정됩니다)."),
    TAG("tag", "태그", "작업은 태그 색상으로 표시됩니다 (텍스트의 명확성을 위해 색상이 약간 조정됩니다)."),
    PRIORITY("priority", "우선순위", "작업은 우선순위 색상으로 표시됩니다 (텍스트의 명확성을 위해 색상이 약간 조정됩니다).")
}

/** 캘린더 ⋮ > 옵션 보기 > 스타일 — how task chips/blocks are painted. */
enum class CalendarChipStyle(val key: String, val label: String, val description: String) {
    FILLED("filled", "채우기", "색으로 채운 배경"),
    TINTED("tinted", "연한 배경", "옅은 배경에 색 글씨"),
    OUTLINED("outlined", "테두리", "왼쪽에 색 막대 표시")
}

/**
 * Calendar view options mirroring TickTick's calendar ⋮ menu
 * (필터 보기 범위 / 옵션 보기). Snapshot state so every calendar composable
 * recomposes on change; persisted to SharedPreferences.
 */
object CalendarPrefs {
    private const val PREFS = "calendar_view_prefs"

    var colorBy by mutableStateOf(CalendarColorBy.LIST)
        private set
    var chipStyle by mutableStateOf(CalendarChipStyle.FILLED)
        private set
    // Unset keeps the original session behaviour, including the position of the last grid.
    internal var defaultPhotoLayout by mutableStateOf<GalleryLayout?>(null)
        private set
    var showDetails by mutableStateOf(true)
        private set
    var showCompleted by mutableStateOf(true)
        private set
    // These choices are local to each surface. Never filter the repository or the worker roster.
    var showRotation by mutableStateOf(false)
        private set
    var showTaskRotation by mutableStateOf(false)
        private set
    var showWeeklyRotation by mutableStateOf(false)
        private set
    var showReminderRotation by mutableStateOf(false)
        private set
    var showCheckItems by mutableStateOf(false)
        private set
    var showRepeatCycles by mutableStateOf(true)
        private set
    var showFocusRecords by mutableStateOf(false)
        private set
    /** 접힌 상위 할일 — its subtasks are hidden in the day list. */
    var collapsedParents by mutableStateOf<Set<String>>(emptySet())
        private set
    var secondaryTzEnabled by mutableStateOf(false)
        private set
    /** Extra zone ids added in 시간대 설정; the first one is drawn as the
     *  secondary time axis in week / 3-day / day views. */
    var secondaryZones by mutableStateOf<List<String>>(emptyList())
        private set
    /** Preset temporarily overrides list/tag filters without clearing them. */
    var rotationOnly by mutableStateOf(false)
        private set

    /** List ids hidden from the calendar ("" = 기본함). */
    var hiddenListIds by mutableStateOf<Set<String>>(emptySet())
        private set
    /** Empty = every task; otherwise only tasks carrying one of these tags. */
    var tagFilter by mutableStateOf<Set<String>>(emptySet())
        private set
    /** null = follow the theme accent. */
    var inboxColor by mutableStateOf<Int?>(null)
        private set
    var noTagColor by mutableStateOf<Int?>(null)
        private set
    /** Priority (0 none … 3 high) → ARGB; missing = default. */
    var priorityColors by mutableStateOf<Map<Int, Int>>(emptyMap())
        private set
    /** Colors the user added — the app-wide 내 색상 ([com.bettertick.ui.theme.UserColors]). */
    val customColors: List<Int> get() = com.bettertick.ui.theme.UserColors.colors

    /** Per-day manual order set by dragging rows in the date panel:
     *  date → task ids top to bottom. Days without an entry use time order. */
    var dayOrders by mutableStateOf<Map<java.time.LocalDate, List<String>>>(emptyMap())
        private set

    /** Transient (not persisted): hides the global + button while the
     *  할 일 배정하기 panel occupies the bottom of the calendar. */
    var arrangePanelOpen by mutableStateOf(false)

    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        colorBy = CalendarColorBy.entries.firstOrNull { it.key == p.getString("color_by", null) } ?: CalendarColorBy.LIST
        chipStyle = CalendarChipStyle.entries.firstOrNull { it.key == p.getString("chip_style", null) } ?: CalendarChipStyle.FILLED
        defaultPhotoLayout = GalleryLayout.fromKey(p.getString("default_photo_layout", null))
        showDetails = p.getBoolean("show_details", true)
        showCompleted = p.getBoolean("show_completed", true)
        showRotation = p.getBoolean("show_rotation", false)
        showTaskRotation = p.getBoolean("show_task_rotation", false)
        showWeeklyRotation = p.getBoolean("show_weekly_rotation", false)
        showReminderRotation = p.getBoolean("show_reminder_rotation", false)
        showCheckItems = p.getBoolean("show_check_items", false)
        showRepeatCycles = p.getBoolean("show_repeat_cycles", true)
        showFocusRecords = p.getBoolean("show_focus_records", false)
        secondaryTzEnabled = p.getBoolean("secondary_tz", false)
        secondaryZones = p.getString("secondary_zones", "").orEmpty().split(",").filter { it.isNotBlank() }
        hiddenListIds = p.getStringSet("hidden_lists", emptySet()).orEmpty().map { if (it == INBOX_KEY) "" else it }.toSet()
        tagFilter = p.getStringSet("tag_filter", emptySet()).orEmpty().toSet()
        rotationOnly = false // A stored legacy filter must not hide ordinary tasks after update.
        collapsedParents = p.getStringSet("collapsed_parents", emptySet()).orEmpty().toSet()
        inboxColor = if (p.contains("inbox_color")) p.getInt("inbox_color", 0) else null
        noTagColor = if (p.contains("no_tag_color")) p.getInt("no_tag_color", 0) else null
        priorityColors = (0..3).mapNotNull { lvl ->
            if (p.contains("priority_color_$lvl")) lvl to p.getInt("priority_color_$lvl", 0) else null
        }.toMap()
        val keepFrom = java.time.LocalDate.now().minusDays(60)
        dayOrders = p.getString("day_orders", "").orEmpty().split(";").mapNotNull { entry ->
            val (d, ids) = entry.split("=", limit = 2).takeIf { it.size == 2 } ?: return@mapNotNull null
            val date = runCatching { java.time.LocalDate.parse(d) }.getOrNull() ?: return@mapNotNull null
            if (date.isBefore(keepFrom)) null
            else date to ids.split(",").filter { it.isNotBlank() }
        }.toMap()
    }

    fun updateDayOrder(date: java.time.LocalDate, ids: List<String>?) {
        dayOrders = if (ids.isNullOrEmpty()) dayOrders - date else dayOrders + (date to ids)
        edit {
            putString("day_orders", dayOrders.entries.joinToString(";") { (d, l) -> "$d=${l.joinToString(",")}" })
        }
    }

    /**
     * Applies the day's manual order to [tasks] (already time-sorted). Tasks
     * the user hasn't placed yet slot in before the first placed task that
     * starts later, so a new 7:00 task still lands near 7:00.
     */
    fun applyDayOrder(date: java.time.LocalDate, tasks: List<Task>): List<Task> =
        shiftsFirst(date, orderedTasks(date, tasks))

    /** Pin the rotation before clipping to three rows. Keep the order within each group. */
    internal fun shiftsFirst(date: LocalDate, tasks: List<Task>): List<Task> {
        if (tasks.size < 2) return tasks
        val (shifts, other) = tasks.partition { it.parentId.isBlank() && it.isShiftTask() }
        if (shifts.isEmpty()) return tasks
        if (shifts.size == 1) return shifts + other
        val (rotation, extra) = shifts.partition { shiftKind(it.shiftKindOn(date)) in rotationKinds }
        return rotation + extra + other
    }

    private fun orderedTasks(date: java.time.LocalDate, tasks: List<Task>): List<Task> {
        val order = dayOrders[date] ?: return tasks
        val rank = order.withIndex().associate { (i, id) -> id to i }
        val (placed, unplaced) = tasks.partition { it.id in rank }
        if (placed.isEmpty()) return tasks
        val result = placed.sortedBy { rank[it.id] }.toMutableList()
        unplaced.forEach { t ->
            val key = timeKey(t)
            val idx = result.indexOfFirst { it.id in rank && timeKey(it) > key }
            if (idx < 0) result += t else result.add(idx, t)
        }
        return result
    }

    private fun timeKey(t: Task): Int {
        val lt = t.dueDate?.toDate()?.toInstant()?.atZone(ZoneId.systemDefault())?.toLocalTime()
            ?: return Int.MAX_VALUE
        return if (lt == java.time.LocalTime.MIDNIGHT) Int.MAX_VALUE else lt.toSecondOfDay()
    }

    private const val INBOX_KEY = "__inbox__"

    private fun edit(block: android.content.SharedPreferences.Editor.() -> Unit) {
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.apply(block)?.apply()
    }

    fun toggleCollapsed(parentId: String) {
        collapsedParents = if (parentId in collapsedParents) collapsedParents - parentId else collapsedParents + parentId
        val v = collapsedParents
        edit { putStringSet("collapsed_parents", v) }
    }

    fun updateColorBy(v: CalendarColorBy) { colorBy = v; edit { putString("color_by", v.key) } }
    fun updateChipStyle(v: CalendarChipStyle) { chipStyle = v; edit { putString("chip_style", v.key) } }
    internal fun updateDefaultPhotoLayout(value: GalleryLayout?) {
        defaultPhotoLayout = value
        edit { putString("default_photo_layout", value?.key) }
    }
    fun updateShowDetails(v: Boolean) { showDetails = v; edit { putBoolean("show_details", v) } }
    fun updateShowCompleted(v: Boolean) { showCompleted = v; edit { putBoolean("show_completed", v) } }
    fun updateShowRotation(v: Boolean) { showRotation = v; edit { putBoolean("show_rotation", v) } }
    fun updateShowTaskRotation(v: Boolean) { showTaskRotation = v; edit { putBoolean("show_task_rotation", v) } }
    fun updateShowWeeklyRotation(v: Boolean) { showWeeklyRotation = v; edit { putBoolean("show_weekly_rotation", v) } }
    fun updateShowReminderRotation(v: Boolean) { showReminderRotation = v; edit { putBoolean("show_reminder_rotation", v) } }
    fun updateShowCheckItems(v: Boolean) { showCheckItems = v; edit { putBoolean("show_check_items", v) } }
    fun updateShowRepeatCycles(v: Boolean) { showRepeatCycles = v; edit { putBoolean("show_repeat_cycles", v) } }
    fun updateShowFocusRecords(v: Boolean) { showFocusRecords = v; edit { putBoolean("show_focus_records", v) } }
    fun updateSecondaryTzEnabled(v: Boolean) { secondaryTzEnabled = v; edit { putBoolean("secondary_tz", v) } }

    fun addSecondaryZone(id: String) {
        if (id in secondaryZones) return
        secondaryZones = secondaryZones + id
        edit { putString("secondary_zones", secondaryZones.joinToString(",")) }
    }

    fun removeSecondaryZone(id: String) {
        secondaryZones = secondaryZones - id
        edit { putString("secondary_zones", secondaryZones.joinToString(",")) }
    }

    fun updateRotationOnly(enabled: Boolean) {
        if (!com.bettertick.data.model.LegacyWorkFeatures.ENABLED) return
        rotationOnly = enabled
        edit { putBoolean("rotation_only", enabled) }
    }

    fun updateFilter(hiddenLists: Set<String>, tags: Set<String>) {
        hiddenListIds = hiddenLists
        tagFilter = tags
        edit {
            putStringSet("hidden_lists", hiddenLists.map { it.ifEmpty { INBOX_KEY } }.toSet())
            putStringSet("tag_filter", tags)
        }
    }

    fun updateInboxColor(c: Color?) {
        inboxColor = c?.toArgb()
        edit { if (c == null) remove("inbox_color") else putInt("inbox_color", c.toArgb()) }
    }

    fun updateNoTagColor(c: Color?) {
        noTagColor = c?.toArgb()
        edit { if (c == null) remove("no_tag_color") else putInt("no_tag_color", c.toArgb()) }
    }

    fun updatePriorityColor(level: Int, c: Color?) {
        priorityColors = if (c == null) priorityColors - level else priorityColors + (level to c.toArgb())
        edit { if (c == null) remove("priority_color_$level") else putInt("priority_color_$level", c.toArgb()) }
    }

    fun addCustomColor(c: Color) = com.bettertick.ui.theme.UserColors.add(c)

    // ── Color resolution ────────────────────────────────────────────────

    fun defaultPriorityColor(level: Int): Color = when (level) {
        3 -> PriorityHigh
        2 -> PriorityMedium
        1 -> PriorityLow
        else -> ThemeState.accentColor
    }

    fun priorityColorFor(level: Int): Color =
        priorityColors[level]?.let { Color(it) } ?: defaultPriorityColor(level)

    fun inboxColorValue(): Color = inboxColor?.let { Color(it) } ?: ThemeState.accentColor
    fun noTagColorValue(): Color = noTagColor?.let { Color(it) } ?: ThemeState.accentColor

    /** Resolve colors against an index built once per list/tag snapshot. */
    internal fun colorFor(task: Task, index: CalendarColorIndex): Color = when (colorBy) {
        CalendarColorBy.LIST -> index.forList(task.listId) ?: inboxColorValue()
        CalendarColorBy.TAG -> index.forTags(task.tagIds) ?: noTagColorValue()
        CalendarColorBy.PRIORITY -> priorityColorFor(task.priority)
    }

    /** With no date, keep series that can match at least one occurrence. */
    private fun isRotationShift(task: Task, day: LocalDate?): Boolean {
        if (!task.isShiftTask()) return false
        return task.shiftKindOn(day) in rotationKinds ||
            (day == null && task.dayShifts.values.any { it in rotationKinds })
    }

    /** Applies 필터 보기 범위 + 완료된 할일 보기. */
    fun passesFilter(task: Task, day: LocalDate? = null): Boolean {
        if (!showCompleted && task.isCompleted) return false
        if (day != null && !task.showOnSchedule(day, showRotation)) return false
        if (com.bettertick.data.model.LegacyWorkFeatures.ENABLED && rotationOnly) return isRotationShift(task, day)
        if (task.listId in hiddenListIds) return false
        if (tagFilter.isNotEmpty() && task.tagIds.none { it in tagFilter }) return false
        return true
    }
}

fun parseColorOrNull(hex: String): Color? =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()

fun Color.toHex(): String = "#%06X".format(toArgb() and 0xFFFFFF)

/** Keep the first ID match and the order of tags on the task, even with malformed import data. */
internal class CalendarColorIndex(lists: List<TaskList>, tags: List<Tag>) {
    private val listColors = index(lists, { it.id }, { it.color })
    private val tagColors = index(tags, { it.id }, { it.color })

    fun forList(id: String): Color? = if (id.isBlank()) null else listColors[id]
    fun forTags(ids: List<String>): Color? = ids.firstNotNullOfOrNull(tagColors::get)

    private fun <T> index(items: List<T>, id: (T) -> String, color: (T) -> String): Map<String, Color?> =
        buildMap(items.size) {
            items.forEach {
                val key = id(it)
                if (!containsKey(key)) put(key, parseColorOrNull(color(it)))
            }
        }
}

/** Resolves the paint color for a task inside calendar views. */
val LocalTaskColor = compositionLocalOf<(Task) -> Color> { { ThemeState.accentColor } }

/** False inside the selected-week strip — its chips show titles only. */
val LocalChipShowTime = compositionLocalOf { true }

data class ChipColors(val background: Color, val content: Color, val bar: Color? = null)

/** Blend only the on-screen fill. The list, tag and shift colours remain user preferences. */
internal fun skinFilledChip(
    base: Color, completed: Boolean, palette: TickPalette, focused: Boolean = false
): ChipColors {
    if (completed) {
        val faded = base.copy(alpha = if (palette.isDark) .14f else .08f).compositeOver(palette.background)
        return ChipColors(faded, palette.textSecondary.readableOn(faded))
    }
    if (focused && palette.focusAccent != null) {
        // Keep the date accent on the date. The task keeps its own category hue.
        val fill = base.copy(alpha = .40f).compositeOver(palette.background)
        return ChipColors(fill, palette.textPrimary.readableOn(fill), bar = base.controlOn(fill))
    }
    // Give stronger hues more presence without making neutral chips glare in dark mode.
    val chroma = maxOf(base.red, base.green, base.blue) - minOf(base.red, base.green, base.blue)
    val fill = if (palette.isDark) base.copy(alpha = .34f + .10f * chroma).compositeOver(palette.background)
        else base.copy(alpha = .32f).compositeOver(palette.card)
    val ink = base.copy(alpha = if (palette.isDark) .24f else .38f).compositeOver(palette.textPrimary)
    return ChipColors(fill, ink.readableOn(fill))
}

/**
 * Background / text colors for a task chip or timeline block, following the
 * chosen 스타일. Light base colors get dark text so labels stay readable
 * (TickTick: "텍스트의 명확성을 보장하기 위해 색상이 약간 조정됩니다").
 */
fun chipColors(base: Color, completed: Boolean, focused: Boolean = false): ChipColors =
    calendarChipColors(base, completed, focused, CalendarPrefs.chipStyle, ThemeState.palette, ThemeState.styleSkin.isCozy)

internal fun calendarChipColors(
    base: Color, completed: Boolean, focused: Boolean, style: CalendarChipStyle, palette: TickPalette, cozy: Boolean
): ChipColors {
    if (style == CalendarChipStyle.FILLED && cozy) return skinFilledChip(base, completed, palette, focused)
    val alpha = when (style) {
        CalendarChipStyle.FILLED -> if (completed) .4f else 1f
        CalendarChipStyle.TINTED -> if (completed) .10f else if (palette.isDark) .28f else .18f
        CalendarChipStyle.OUTLINED -> if (completed) .06f else .12f
    }
    val fill = base.copy(alpha = alpha).compositeOver(palette.background)
    val ink = when {
        completed -> palette.plannerSecondary
        style == CalendarChipStyle.FILLED -> Color.White
        else -> base
    }
    val bar = if (style == CalendarChipStyle.OUTLINED) {
        base.copy(alpha = if (completed) .45f else 1f).controlOn(fill)
    } else null
    return ChipColors(fill, ink.readableOn(fill), bar)
}

// ── Color pick palettes (sampled from TickTick 컬러 픽) ─────────────────

data class ColorPalette(val name: String, val colors: List<Color?>)

val TickColorPalettes: List<ColorPalette> = listOf(
    ColorPalette("추천", listOf(null) + listOf(0xFFFF6160, 0xFFFFAC38, 0xFFFED324, 0xFFE5EA48, 0xFF35D770, 0xFF4CA1FE, 0xFFCF72F4).map { Color(it) }),
    ColorPalette("마카롱", listOf(0xFFF68F8A, 0xFFF8C3B3, 0xFFFCDEAA, 0xFFC2DED0, 0xFF63C5D2, 0xFF70AAF3, 0xFFC09EEB, 0xFFF778AD).map { Color(it) }),
    ColorPalette("모란디 색상", listOf(0xFFD27762, 0xFFF6C988, 0xFFDBDE6B, 0xFFA7C9B9, 0xFF7BC9D3, 0xFF86AADE, 0xFFAC94C6, 0xFFC67B9A).map { Color(it) }),
    ColorPalette("로코코", listOf(0xFFBE7471, 0xFFDD882E, 0xFFE3CE7B, 0xFF76A591, 0xFF5DAE9B, 0xFF4682B4, 0xFF838BB0, 0xFFCB8A90).map { Color(it) }),
    ColorPalette("클래식", listOf(0xFFEC6665, 0xFFF1B04A, 0xFFFED966, 0xFFDCE359, 0xFF5DD2A8, 0xFF4AA6EF, 0xFFCF66F7, 0xFFEC70A4).map { Color(it) }),
    ColorPalette("멤피스 색조", listOf(0xFFEF2D24, 0xFFFF7D5D, 0xFFFFD457, 0xFF02DAB1, 0xFF34BAC5, 0xFF655EFA, 0xFFCE89FE, 0xFFF964C2).map { Color(it) }),
)

// ── Time zones ──────────────────────────────────────────────────────────

/** Common zones offered by 시간대 추가, with Korean city labels. */
val TimeZoneChoices: List<Pair<String, String>> = listOf(
    "Asia/Seoul" to "서울", "Asia/Tokyo" to "도쿄", "Asia/Shanghai" to "베이징",
    "Asia/Hong_Kong" to "홍콩", "Asia/Taipei" to "타이베이", "Asia/Singapore" to "싱가포르",
    "Asia/Bangkok" to "방콕", "Asia/Ho_Chi_Minh" to "호찌민", "Asia/Jakarta" to "자카르타",
    "Asia/Kolkata" to "뉴델리", "Asia/Dubai" to "두바이", "Europe/Moscow" to "모스크바",
    "Europe/Istanbul" to "이스탄불", "Europe/Berlin" to "베를린", "Europe/Paris" to "파리",
    "Europe/London" to "런던", "Atlantic/Reykjavik" to "레이캬비크", "America/Sao_Paulo" to "상파울루",
    "America/New_York" to "뉴욕", "America/Toronto" to "토론토", "America/Chicago" to "시카고",
    "America/Denver" to "덴버", "America/Los_Angeles" to "로스앤젤레스", "America/Vancouver" to "밴쿠버",
    "Pacific/Honolulu" to "호놀룰루", "Australia/Sydney" to "시드니", "Pacific/Auckland" to "오클랜드",
    "UTC" to "협정 세계시"
)

fun zoneCityName(id: String): String =
    TimeZoneChoices.firstOrNull { it.first == id }?.second ?: id.substringAfterLast('/').replace('_', ' ')

/** "GMT+9", "GMT-3:30" style label for the zone's current offset. */
fun zoneOffsetLabel(id: String): String {
    val seconds = runCatching { ZonedDateTime.now(ZoneId.of(id)).offset.totalSeconds }.getOrDefault(0)
    if (seconds == 0) return "GMT"
    val sign = if (seconds > 0) "+" else "-"
    val abs = kotlin.math.abs(seconds)
    val h = abs / 3600
    val m = (abs % 3600) / 60
    return if (m == 0) "GMT$sign$h" else "GMT$sign$h:%02d".format(m)
}
