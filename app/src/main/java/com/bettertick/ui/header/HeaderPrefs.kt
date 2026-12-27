package com.bettertick.ui.header

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import com.bettertick.ui.header.HeaderTool.*
import com.bettertick.ui.screens.custom.CustomTab
import com.bettertick.ui.screens.custom.CustomTabsPrefs
import com.bettertick.ui.screens.custom.DashBlockType

/** Stable ids, never icon positions, translated labels, or a user-editable tab name. */
internal enum class HeaderTool(val label: String, val icon: ImageVector) {
    DETAILS("세부 정보", Icons.Outlined.Notes),
    COMPLETED("완료 항목", Icons.Outlined.CheckCircle),
    SORT("그룹 및 정렬", Icons.AutoMirrored.Outlined.Sort),
    SECTIONS("섹션 설정", Icons.Outlined.ViewList),
    SELECT("선택", Icons.Outlined.Checklist),
    SHARE("공유", Icons.Outlined.Share),
    TODAY("오늘로 이동", Icons.Outlined.Today),
    VIEWS("달력 보기", Icons.Outlined.Layers),
    PHOTOS("사진", Icons.Outlined.PhotoLibrary),
    PLAN("주간 계획 시간", Icons.AutoMirrored.Outlined.EventNote),
    FILTER("필터", Icons.Outlined.FilterList),
    ROTATION("주야비휴 표시 설정", Icons.Outlined.Tune),
    OPTIONS("설정 및 옵션", Icons.Outlined.SettingsSuggest),
    ARRANGE("할 일 배정하기", Icons.Outlined.ViewAgenda),
    EDIT("편집", Icons.Outlined.Edit),
    TODAY_ONLY("오늘 항목만 보기", Icons.Outlined.Today),
    HELP("사용자 가이드", Icons.AutoMirrored.Outlined.HelpOutline),
    STATS("통계", Icons.Outlined.BarChart),
    ADD("추가", Icons.Outlined.Add),
    MANAGE("습관 관리", Icons.Outlined.Checklist),
    THIS_MONTH("이번 달", Icons.Outlined.Today),
    INCOME("수입 추가", Icons.Outlined.AddCircleOutline),
    EXPENSE("지출 추가", Icons.Outlined.RemoveCircleOutline),
    PERIOD("근무 기간 등록", Icons.Outlined.DateRange),
    NEW_PAGE("새 페이지", Icons.AutoMirrored.Outlined.NoteAdd),
    ARCHIVE("메모 보관함", Icons.Outlined.Inventory2),
    CHILD("하위 페이지 추가", Icons.AutoMirrored.Outlined.NoteAdd),
    BLOCKS("블록 관리", Icons.Outlined.Tune),
    DELETE("삭제", Icons.Outlined.Delete),
    REFRESH("Drive 사진 새로고침", Icons.Outlined.Refresh),
    PHOTO_SEARCH("사진 검색", Icons.Outlined.Search),
    PHOTO_LAYOUT("사진 보기 옵션", Icons.Outlined.MoreVert),
    QUICK_TASK("할 일 추가", Icons.Outlined.AddTask),
    SEARCH("할 일 검색", Icons.Outlined.Search),
    MEMOS("메모 페이지", Icons.Outlined.Description),
    SETTINGS("설정", Icons.Outlined.Settings),
    CALENDAR("달력", Icons.Outlined.CalendarMonth),
    DRAFTS("임시 저장한 할 일", Icons.Outlined.Drafts),
    HEADER_SETTINGS("상단 바 설정", Icons.Outlined.WebAsset)
}

internal data class HeaderPage(
    val key: String,
    val label: String,
    val tools: List<HeaderTool>,
    val defaults: List<HeaderTool>,
    val native: List<HeaderTool> = tools
)

private val shortcuts = listOf(QUICK_TASK, DRAFTS, SEARCH, MEMOS, CALENDAR, SETTINGS, HEADER_SETTINGS)

private fun page(
    key: String, label: String, native: List<HeaderTool>, defaults: List<HeaderTool> = native,
    exclude: Set<HeaderTool> = emptySet()
) = HeaderPage(key, label, (native + shortcuts).distinct() - exclude, defaults, native)

private val builtInPages = listOf(
    page("tasks", "할 일", listOf(DETAILS, COMPLETED, SORT, SECTIONS, SELECT, SHARE), emptyList()),
    page("calendar", "달력", listOf(TODAY, VIEWS, PHOTOS, PLAN, FILTER, ROTATION, OPTIONS, ARRANGE, SHARE),
        listOf(TODAY, VIEWS), setOf(CALENDAR)),
    page("photos", "달력 사진", listOf(REFRESH, PHOTO_SEARCH, PHOTO_LAYOUT), exclude = setOf(CALENDAR)),
    page("diary", "일기", listOf(MEMOS, QUICK_TASK, DELETE)),
    page("pages", "메모", listOf(ARCHIVE, NEW_PAGE), exclude = setOf(MEMOS)),
    page("page_editor", "메모 편집", listOf(CHILD, BLOCKS), exclude = setOf(MEMOS)),
    page("eisenhower", "매트릭스", listOf(EDIT, COMPLETED, TODAY_ONLY, HELP), emptyList()),
    page("pomodoro", "포커스", listOf(STATS, OPTIONS, ADD)),
    page("habits", "습관", listOf(MANAGE, OPTIONS, ADD), listOf(MANAGE, OPTIONS)),
    page("money", "가계부", listOf(OPTIONS, THIS_MONTH, INCOME, EXPENSE), listOf(OPTIONS)),
    page("more", "설정", emptyList(), exclude = setOf(SETTINGS)),
    page("options", "세부 설정", emptyList())
)

internal fun customHeaderPage(tab: CustomTab): HeaderPage {
    val roster = tab.blocks.any { it.type == DashBlockType.WEEK_SHIFTS }
    return page(tab.id, tab.name, if (roster) listOf(PERIOD, ROTATION, EDIT) else listOf(EDIT))
}

internal fun headerPages(): List<HeaderPage> = builtInPages + CustomTabsPrefs.tabs.map(::customHeaderPage)

internal fun headerPage(key: String): HeaderPage? =
    builtInPages.firstOrNull { it.key == key } ?: CustomTabsPrefs.tab(key)?.let(::customHeaderPage)

// null = follow defaults. An explicit empty selection must survive a restart.
internal fun headerSelection(page: HeaderPage, saved: String?): List<HeaderTool> {
    if (saved == null) return page.defaults
    val allowed = page.tools.associateBy { it.name }
    return saved.split(',').mapNotNull(allowed::get).distinct()
}

internal object HeaderPrefs {
    private lateinit var storage: SharedPreferences
    private var overrides by mutableStateOf<Map<String, String>>(emptyMap())

    fun init(context: Context) {
        storage = context.getSharedPreferences("page_headers", Context.MODE_PRIVATE)
        overrides = storage.all.mapNotNull { (key, value) -> (value as? String)?.let { key to it } }.toMap()
    }

    fun customized(key: String) = key in overrides
    fun selected(page: HeaderPage) = headerSelection(page, overrides[page.key])

    fun save(page: HeaderPage, selected: List<HeaderTool>) {
        val encoded = selected.distinct().filter { it in page.tools }.joinToString(",") { it.name }
        overrides = overrides + (page.key to encoded)
        storage.edit().putString(page.key, encoded).apply()
    }

    fun reset(page: HeaderPage) {
        overrides = overrides - page.key
        storage.edit().remove(page.key).apply()
    }
}
