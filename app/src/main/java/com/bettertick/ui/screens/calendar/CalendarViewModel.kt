package com.bettertick.ui.screens.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bettertick.data.model.Tag
import com.bettertick.data.model.Task
import com.bettertick.data.model.TaskList
import com.bettertick.data.model.forDay
import com.bettertick.data.model.occursOn
import com.bettertick.data.repository.ListRepository
import com.bettertick.data.repository.TagRepository
import com.bettertick.data.repository.TaskRepository
import com.bettertick.util.DateUtils.toLocalDate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val taskRepository: TaskRepository,
    private val listRepository: ListRepository,
    private val tagRepository: TagRepository,
    private val focusRepository: com.bettertick.data.repository.FocusRepository
) : ViewModel() {

    /** Focus sessions, drawn on the timeline when 전념 기록 보기 is on. */
    val focusSessions: StateFlow<List<com.bettertick.data.model.FocusSession>> =
        focusRepository.observeAllSessions()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 할 일 배정하기 — open tasks that have no date yet. */
    val undatedTasks: StateFlow<List<Task>> = taskRepository.observeAllTasks()
        .map { all -> all.filter { it.dueDate == null && !it.isCompleted && !it.isAbandoned } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun updateList(list: TaskList) {
        viewModelScope.launch { listRepository.updateList(list) }
    }

    fun updateTag(tag: Tag) {
        viewModelScope.launch { tagRepository.updateTag(tag) }
    }

    val tags: StateFlow<List<Tag>> = tagRepository.observeTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    suspend fun createTag(name: String): String {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return ""
        tags.value.firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
            ?.let { return it.id }
        return tagRepository.addTag(Tag(name = trimmed))
    }

    private val _selectedMonth = MutableStateFlow(YearMonth.now())
    val selectedMonth: StateFlow<YearMonth> = _selectedMonth.asStateFlow()

    private val _selectedDate = MutableStateFlow<LocalDate?>(LocalDate.now())
    val selectedDate: StateFlow<LocalDate?> = _selectedDate.asStateFlow()

    /** Months rendered in the scrollable list, centered on today. */
    val monthsList: List<YearMonth> = run {
        val center = YearMonth.now()
        (-MONTHS_RANGE..MONTHS_RANGE).map { center.plusMonths(it.toLong()) }
    }

    /** Years covered by [monthsList], used by the YEAR view's infinite scroll. */
    val yearsList: List<Int> = run {
        val first = monthsList.first().year
        val last = monthsList.last().year
        (first..last).toList()
    }

    // The grid and the flat list both subscribe while the calendar is visible.
    // Keep one cache listener and apply optimistic task updates once per snapshot.
    private val dateRangeSnapshots = taskRepository.observeTasksForDateRange(
        monthsList.first().atDay(1), monthsList.last().atEndOfMonth()
    ).shareCalendarSnapshots(viewModelScope)

    /**
     * Tasks across the full visible range (±MONTHS_RANGE months around today),
     * grouped by date. Loaded once; continuously updated from Firestore snapshot.
     */
    val tasksByDate: StateFlow<Map<LocalDate, List<Task>>> = run {
        val startDate = monthsList.first().atDay(1)
        val endDate = monthsList.last().atEndOfMonth()
        dateRangeSnapshots.map { tasks ->
            // Partition into one-shot vs recurring. One-shots group by due
            // date (cheap). Recurring tasks get expanded into every visible
            // date they apply to so calendar dots + the per-day list include
            // them — previously repeatRule was silently ignored here.
            val result = mutableMapOf<LocalDate, MutableList<Task>>()
            val recurring = mutableListOf<Task>()
            tasks.forEach { task ->
                if (task.repeatRule.isNullOrBlank()) {
                    val due = task.dueDate?.toLocalDate() ?: return@forEach
                    result.getOrPut(due) { mutableListOf() }.add(task)
                } else {
                    recurring += task
                }
            }
            if (recurring.isNotEmpty()) {
                var day = startDate
                while (!day.isAfter(endDate)) {
                    recurring.forEach { task ->
                        if (task.occursOn(day)) {
                            // 날짜별 체크: each day carries its own done state.
                            result.getOrPut(day) { mutableListOf() }.add(task.forDay(day))
                        }
                    }
                    day = day.plusDays(1)
                }
            }
            // Within each day, order by time of day (repeating tasks keep
            // their series start date, so compare the clock time, not the
            // timestamp). Tasks without a time (midnight / no due) go last.
            result.mapValues { (_, list) ->
                list.sortedWith(
                    compareBy<Task> { timeOfDayKey(it) }
                        .thenBy { it.sortOrder }
                )
            }
        }
            // Expanding repeats over the whole range is heavy: keep it off the
            // main thread so it never stalls scrolling.
            .flowOn(kotlinx.coroutines.Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())
    }

    private fun timeOfDayKey(task: Task): Int {
        val t = task.dueDate?.toDate()?.toInstant()
            ?.atZone(java.time.ZoneId.systemDefault())?.toLocalTime()
            ?: return Int.MAX_VALUE
        return if (t == java.time.LocalTime.MIDNIGHT) Int.MAX_VALUE else t.toSecondOfDay()
    }

    /** Tapping the currently selected date clears the selection (closes the panel). */
    fun selectDate(date: LocalDate) {
        if (_selectedDate.value == date) {
            _selectedDate.value = null
        } else {
            _selectedDate.value = date
            if (YearMonth.from(date) != _selectedMonth.value) {
                _selectedMonth.value = YearMonth.from(date)
            }
        }
    }

    /** Non-toggling select — used by timeline paging, where landing on the
     *  same date must not clear the selection. */
    fun setSelectedDate(date: LocalDate) {
        _selectedDate.value = date
        if (YearMonth.from(date) != _selectedMonth.value) {
            _selectedMonth.value = YearMonth.from(date)
        }
    }

    /** Explicit clear — used by the pull-down gesture on the week strip to
     *  expand back to the full-month view. */
    fun clearSelection() {
        _selectedDate.value = null
    }

    /** Flat list of all tasks in the visible range — used by WEEK timeline
     *  which does its own per-day partitioning (including recurring expansion). */
    val allTasks: StateFlow<List<Task>> = dateRangeSnapshots
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Called by the scrollable calendar when the visible month changes. */
    fun onVisibleMonthChanged(month: YearMonth) {
        if (_selectedMonth.value != month) {
            _selectedMonth.value = month
        }
    }

    /**
     * Called by the year view when the dominant visible year changes. Updates
     * [selectedMonth] in-place so the header reflects the scroll, keeping the
     * month part so that switching back to MONTH view lands on the same month
     * within the scrolled-to year.
     */
    fun onVisibleYearChanged(year: Int) {
        val current = _selectedMonth.value
        if (current.year != year) {
            _selectedMonth.value = YearMonth.of(year, current.monthValue)
        }
    }

    fun toggleTaskComplete(taskId: String, isCompleted: Boolean) {
        viewModelScope.launch {
            taskRepository.toggleComplete(taskId, isCompleted)
        }
    }

    /** Checkbox on [day]: a per-day repeating task flips only that occurrence. */
    fun toggleTaskCompleteOn(task: Task, day: LocalDate?) {
        viewModelScope.launch { taskRepository.toggleCompleteOn(task, day) }
    }

    fun applyStatus(task: Task, action: com.bettertick.data.model.TaskStatusAction, shownDate: LocalDate?) {
        viewModelScope.launch { taskRepository.applyStatus(task, action, shownDate) }
    }

    fun setAbandoned(taskId: String, isAbandoned: Boolean) {
        viewModelScope.launch {
            taskRepository.setAbandoned(taskId, isAbandoned)
        }
    }

    /** Drag to another day: the date changes, the time stays (09:00 stays 09:00). */
    fun moveTaskToDate(taskId: String, date: LocalDate) {
        viewModelScope.launch {
            taskRepository.moveToDate(taskId, date)
        }
    }

    /** Move a single occurrence of a recurring task, leaving the series intact. */
    fun moveTaskOccurrence(taskId: String, sourceDate: LocalDate, newDate: LocalDate) {
        viewModelScope.launch {
            taskRepository.moveOccurrence(taskId, sourceDate, newDate)
        }
    }

    /** Skip a single occurrence of a recurring task. */
    fun skipTaskOccurrence(taskId: String, date: LocalDate) {
        viewModelScope.launch {
            taskRepository.skipOccurrence(taskId, date)
        }
    }

    /** 하위 할일로 넣기: [child] now repeats with [parent], at its own time. */
    fun nestTask(child: Task, parent: Task) {
        viewModelScope.launch { taskRepository.nestTask(child, parent) }
    }

    /** 하위 할일 분리: [child] stays on [day] as a standalone one-off task. */
    fun unnestTask(child: Task, day: LocalDate) {
        viewModelScope.launch { taskRepository.unnestTask(child, day) }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            taskRepository.deleteTask(taskId)
        }
    }

    /**
     * Persist a task edit — notes, notion URL, title, etc. — from the detail
     * sheet. Fire-and-forget: Firestore's offline cache accepts the write
     * immediately so the UI doesn't need to wait.
     */
    fun updateTask(task: Task) {
        viewModelScope.launch {
            taskRepository.updateTask(task)
        }
    }

    fun duplicateTask(task: Task) = createTask(
        task.copy(id = "", isCompleted = false, completedAt = null,
            createdAt = com.google.firebase.Timestamp.now(), updatedAt = com.google.firebase.Timestamp.now())
    )

    fun createTask(task: Task) {
        viewModelScope.launch {
            taskRepository.addTask(task)
        }
    }

    /** Lists used to resolve the display name in the detail sheet header. */
    val lists: StateFlow<List<TaskList>> =
        listRepository.observeLists()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Looks up the display name for a task's list, falling back to 기본함. */
    fun listNameFor(listId: String): String {
        if (listId.isBlank()) return "기본함"
        return lists.value.firstOrNull { it.id == listId }?.name ?: "기본함"
    }

    companion object {
        // ± this many months around today are rendered in the scrollable
        // calendars. Also bounds the Firestore task range query, so don't
        // push this absurdly high — 60 covers a full decade either side.
        private const val MONTHS_RANGE = 60
    }
}
