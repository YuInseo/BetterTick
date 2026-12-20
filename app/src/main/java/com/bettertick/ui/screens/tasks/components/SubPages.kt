package com.bettertick.ui.screens.tasks.components

import android.content.Context
import com.bettertick.data.model.Task
import com.bettertick.data.model.followingSchedule
import com.bettertick.data.repository.TaskRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first

/**
 * 페이지 블록 (노션의 하위 페이지): each page block is a 하위 할일 of the task it
 * sits in, so it shows up under its parent everywhere and opens as its own page.
 * Reached through an entry point (looked up only when a page is used), so the
 * detail sheet still renders where Hilt isn't set up, e.g. UI tests.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SubPageEntryPoint {
    fun taskRepository(): TaskRepository
}

internal class SubPages(context: Context) {
    private val repo = EntryPointAccessors.fromApplication(context.applicationContext, SubPageEntryPoint::class.java)
        .taskRepository()

    /** Creates the child page under [parent]; returns it with its new id. */
    suspend fun create(parent: Task, database: Boolean = false): Task {
        val child = Task(
            title = if (database) "데이터베이스" else "",
            memos = if (database) listOf(com.bettertick.data.model.TaskMemo(kind = com.bettertick.data.model.NoteBlockKind.DATABASE)) else emptyList(),
            parentId = parent.id,
            listId = parent.listId,
            sortOrder = System.currentTimeMillis()
        ).followingSchedule(parent, fresh = true)
        return child.copy(id = repo.addTask(child))
    }

    fun observePages() = repo.observeAllTasks()

    suspend fun choices(exclude: Set<String>): List<Pair<String, String>> = repo.observeAllTasks().first()
        .filterNot { it.id in exclude }.map { it.id to it.title.ifBlank { "제목 없음" } }

    /** The page as it is now (null when it was deleted). */
    suspend fun load(id: String): Task? = repo.observeAllTasks().first().firstOrNull { it.id == id }

    suspend fun update(task: Task) = repo.updateTask(task)

    suspend fun toggle(task: Task, day: java.time.LocalDate?) = repo.toggleCompleteOn(task, day)

    suspend fun status(task: Task, action: com.bettertick.data.model.TaskStatusAction, day: java.time.LocalDate?) =
        repo.applyStatus(task, action, day)
}
