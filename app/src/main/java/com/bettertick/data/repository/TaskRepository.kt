package com.bettertick.data.repository

import com.bettertick.data.model.checksPerDay
import com.bettertick.data.model.statusDay
import com.bettertick.data.model.completedOn

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.bettertick.data.firebase.FirestoreProvider
import com.bettertick.data.model.Task
import com.bettertick.data.model.SELECTABLE_LEAVE_TYPES
import com.bettertick.data.model.SHIFT_LABELS
import com.bettertick.data.model.isShiftTask
import com.bettertick.data.model.normalizeShiftLabel
import com.bettertick.data.model.TaskSyncSnapshot
import com.bettertick.data.model.taskSyncStatusFor
import com.bettertick.data.model.noteBlocks
import com.bettertick.data.model.commonNoteText
import com.bettertick.data.model.noteAttachments
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import com.bettertick.data.model.abandonedOn
import com.bettertick.data.model.abandonedKey
import com.bettertick.data.model.followingSchedule
import com.bettertick.data.model.followsSchedule
import com.bettertick.data.model.isSubtask
import com.bettertick.data.model.occursOn
import com.bettertick.data.model.unlinkedOn
import com.bettertick.widget.calendar.ReminderWidget
import com.google.firebase.Timestamp
import com.google.firebase.firestore.ListenSource
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SnapshotListenOptions
import com.google.firebase.firestore.Source
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton

private const val SYNC_PREFS = "sync_prefs"
private const val FULL_SYNC_EVERY_MS = 24L * 60 * 60 * 1000
private const val CLOCK_MARGIN_MS = 10L * 60 * 1000

/**
 * Offline-first task repository.
 *
 * READ strategy:
 * - Uses SnapshotListener with ListenSource.CACHE to read ONLY from local cache.
 * - No server reads are triggered by listeners → zero read costs while browsing.
 * - A single DEFAULT listener on the root collection syncs data in background.
 *
 * WRITE strategy:
 * - All writes go to local cache first (instant UI update).
 * - Firestore queues writes and syncs to server when online.
 * - No await() on writes for UI responsiveness (fire-and-forget locally).
 */
@Singleton
class TaskRepository @Inject constructor(
    private val firestoreProvider: FirestoreProvider,
    @ApplicationContext private val appContext: Context
) {
    // Cache-only listen options — reads ONLY from local disk, never hits server
    private val cacheOptions = SnapshotListenOptions.Builder()
        .setSource(ListenSource.CACHE)
        .build()

    private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val noteDrafts = NoteDraftStore(appContext.getSharedPreferences("pending_note_edits_v1", Context.MODE_PRIVATE))
    private val sendNotes = Mutex()

    private fun Flow<List<Task>>.withNoteDrafts(ownerPath: String? = null): Flow<List<Task>> = flow {
        val collection = ownerPath ?: firestoreProvider.tasksCollection().path
        emitAll(combine(this@withNoteDrafts, noteDrafts.drafts) { tasks, drafts ->
            if (drafts.isEmpty()) tasks else tasks.map { task ->
                drafts["$collection/${task.id}"]?.applyTo(task) ?: task
            }
        })
    }

    private val memoWrites = Mutex()

    private fun memoCollection(ownerId: String) = firestoreProvider.tasksCollection().also {
        requireMemoOwner(ownerId, it.path)
    }

    internal fun observeMemoPages(ownerId: String): Flow<List<Task>> = flow {
        val collection = memoCollection(ownerId)
        val pages = callbackFlow<List<DocumentSnapshot>> {
            val registration = collection.whereEqualTo("listId", MEMO_PAGE_LIST)
                .addSnapshotListener(cacheOptions) { snapshot, error ->
                    if (error != null) { close(error); return@addSnapshotListener }
                    trySend(snapshot?.documents.orEmpty())
                }
            awaitClose { registration.remove() }
        }.map { docs -> docs.mapNotNull { it.toMemoPage() } }
            .withNoteDrafts(collection.path)
            .map { rows ->
                memoCollection(ownerId)
                rows.sortedByDescending { it.updatedAt }
            }
        emitAll(pages)
    }.flowOn(Dispatchers.Default)

    internal suspend fun createMemoPage(ownerId: String, database: Boolean = false): Task =
        memoWrites.withLock {
            val page = newMemoPage(database)
            val ref = memoCollection(ownerId).document(page.id)
            val pending = ref.set(page.memoPageFields())
            // A second edit can follow immediately, including while disconnected.
            val local = ref.get(Source.CACHE).await()
            if (pending.isComplete) pending.await()
            memoCollection(ownerId)
            checkNotNull(local.toMemoPage()) { "페이지를 기기에 저장하지 못했어요." }
        }

    // Only createMemoPage allocates a document. Never recreate a deleted page from an old editor.
    private suspend fun editMemoPage(
        ownerId: String,
        page: Task,
        patch: suspend (DocumentReference, Task) -> Map<String, Any?>
    ) {
        memoWrites.withLock {
            page.requireMemoPage()
            val ref = memoCollection(ownerId).document(page.id)
            val current = checkNotNull(ref.get(Source.CACHE).await().toMemoPage()) {
                "페이지를 찾지 못했어요. 다시 열어 주세요."
            }
            memoCollection(ownerId)
            val fields = patch(ref, current)
            if (fields.isNotEmpty()) {
                memoCollection(ownerId)
                val pending = ref.update(fields)
                val local = ref.get(Source.CACHE).await()
                if (pending.isComplete) pending.await()
                checkNotNull(local.toMemoPage()) { "페이지 변경 사항을 저장하지 못했어요." }
            }
        }
    }

    internal suspend fun saveMemoPage(ownerId: String, before: Task, after: Task) =
        editMemoPage(ownerId, before) { ref, current ->
            val fields = current.memoTitlePatch(before, after, Timestamp.now())
            if (before.memos != after.memos) {
                withContext(Dispatchers.IO) { noteDrafts.save(ref.path, before.noteBlocks(), after.memos) }
                widgetScope.launch(Dispatchers.IO) { flushNoteDrafts(ref.parent) }
            }
            fields
        }

    internal suspend fun setMemoPagePinned(ownerId: String, page: Task, pinned: Boolean) =
        editMemoPage(ownerId, page) { _, current ->
            if (current.isPinned == pinned) emptyMap() else memoPinPatch(pinned, Timestamp.now())
        }

    internal suspend fun setMemoPageArchived(ownerId: String, page: Task, archived: Boolean) =
        editMemoPage(ownerId, page) { _, current ->
            if (current.isAbandoned == archived) emptyMap() else memoArchivePatch(archived, Timestamp.now())
        }

    // Optimistic UI overrides — toggleComplete/setAbandoned가 Firestore round-trip
    // 결과에 의존하지 않고 즉시 시각 반영되도록 한다. snapshot listener의 cache
    // 처리가 늦거나 Kotlin 매퍼가 필드명을 헷갈려도 UI는 무조건 업데이트됨.
    // app 재시작하면 Firestore 캐시(offline-first)에서 다시 채워지므로 영구.
    private val _optimisticCompleted = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val _optimisticAbandoned = MutableStateFlow<Map<String, Boolean>>(emptyMap())

    private fun List<Task>.applyOverrides(
        completed: Map<String, Boolean>,
        abandoned: Map<String, Boolean>
    ): List<Task> = map { t ->
        var v = t
        completed[t.id]?.let { v = v.copy(isCompleted = it) }
        abandoned[t.id]?.let { v = v.copy(isAbandoned = it) }
        v
    }

    private fun refreshWidget() {
        widgetScope.launch {
            runCatching { ReminderWidget().updateAll(appContext) }
        }
    }

    fun observeAllTasks(): Flow<List<Task>> = combine(
        rawObserveAllTasks().withNoteDrafts(),
        _optimisticCompleted,
        _optimisticAbandoned
    ) { tasks, completed, abandoned -> tasks.applyOverrides(completed, abandoned) }

    private fun rawObserveAllTasks(): Flow<List<Task>> = callbackFlow {
        val registration = firestoreProvider.tasksCollection()
            .orderBy("sortOrder", Query.Direction.ASCENDING)
            .addSnapshotListener(cacheOptions) { snapshot, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                trySend(snapshot?.documents?.mapNotNull { it.toTask() } ?: emptyList())
            }
        awaitClose { registration.remove() }
    }

    fun observeTasksByList(listId: String): Flow<List<Task>> = combine(
        rawObserveTasksByList(listId).withNoteDrafts(),
        _optimisticCompleted,
        _optimisticAbandoned
    ) { tasks, completed, abandoned -> tasks.applyOverrides(completed, abandoned) }

    private fun rawObserveTasksByList(listId: String): Flow<List<Task>> = callbackFlow {
        val registration = firestoreProvider.tasksCollection()
            .whereEqualTo("listId", listId)
            .orderBy("sortOrder", Query.Direction.ASCENDING)
            .addSnapshotListener(cacheOptions) { snapshot, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                trySend(snapshot?.documents?.mapNotNull { it.toTask() } ?: emptyList())
            }
        awaitClose { registration.remove() }
    }

    fun observeIncompleteTasks(): Flow<List<Task>> = callbackFlow<List<Task>> {
        val registration = firestoreProvider.tasksCollection()
            .orderBy("sortOrder", Query.Direction.ASCENDING)
            .addSnapshotListener(cacheOptions) { snapshot, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                trySend(snapshot?.documents?.mapNotNull { it.toTask() } ?: emptyList())
            }
        awaitClose { registration.remove() }
    }.withNoteDrafts()

    fun observeTasksForDateRange(startDate: LocalDate, endDate: LocalDate): Flow<List<Task>> = combine(
        rawObserveTasksForDateRange(startDate, endDate).withNoteDrafts(),
        _optimisticCompleted,
        _optimisticAbandoned
    ) { tasks, completed, abandoned -> tasks.applyOverrides(completed, abandoned) }

    private fun rawObserveTasksForDateRange(startDate: LocalDate, endDate: LocalDate): Flow<List<Task>> = callbackFlow {
        val startTs = Timestamp(Date.from(startDate.atStartOfDay(ZoneId.systemDefault()).toInstant()))
        val endTs = Timestamp(Date.from(endDate.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant()))

        val registration = firestoreProvider.tasksCollection()
            .whereGreaterThanOrEqualTo("dueDate", startTs)
            .whereLessThan("dueDate", endTs)
            .addSnapshotListener(cacheOptions) { snapshot, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                trySend(snapshot?.documents?.mapNotNull { it.toTask() } ?: emptyList())
            }
        awaitClose { registration.remove() }
    }

    /**
     * Background sync listener — the ONLY listener that talks to the server.
     * Call this once at app startup to keep local cache fresh.
     * Uses default source (server + cache) with metadata changes.
     */
    private val syncSnapshot = MutableStateFlow<TaskSyncSnapshot?>(null)
    private val syncGeneration = java.util.concurrent.atomic.AtomicLong()

    internal fun observeTaskSyncStatus(userId: String) =
        combine(syncSnapshot, noteDrafts.drafts) { snapshot, drafts ->
            taskSyncStatusFor("users/$userId/tasks", snapshot, drafts.keys)
        }

    fun startBackgroundSync(): Flow<Boolean> = callbackFlow {
        val collection = firestoreProvider.tasksCollection()
        val page = collection.path
        val generation = syncGeneration.incrementAndGet()
        syncSnapshot.value = null
        var confirmedAt: Long? = null
        val registration = collection.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (syncGeneration.get() == generation) {
                val isFromCache = snapshot?.metadata?.isFromCache ?: true
                val pending = snapshot?.metadata?.hasPendingWrites() ?: false
                if (!isFromCache && !pending && error == null) confirmedAt = System.currentTimeMillis()
                if (snapshot != null || error != null) {
                    syncSnapshot.value = TaskSyncSnapshot(page, isFromCache, pending, error != null, confirmedAt)
                }
                if (!isFromCache && noteDrafts.drafts.value.isNotEmpty()) {
                    launch(Dispatchers.IO) { flushNoteDrafts(collection) }
                }
                trySend(isFromCache)
            }
        }
        awaitClose {
            registration.remove()
            if (syncGeneration.compareAndSet(generation, generation + 1)) syncSnapshot.value = null
        }
    }

    // --- WRITES: all go to local cache first, sync automatically ---

    suspend fun addTask(task: Task): String {
        val docRef = firestoreProvider.tasksCollection().document()
        docRef.set(task.copy(id = docRef.id))  // no .await() → instant local write
        refreshWidget()
        return docRef.id
    }

    /** One explicit workplace registration produces a whole cycle or nothing. */
    internal suspend fun addWorkplaceShifts(tasks: List<Task>) {
        firestoreProvider.tasksCollection().putWorkplaceShifts(tasks)
        refreshWidget()
    }

    /** Re-plan from the existing synced cache on submit. Never replace an existing shift. */
    internal suspend fun addDashboardPeriod(plan: (List<Task>) -> List<Task>) {
        occurrenceWrites.withLock {
            val collection = firestoreProvider.tasksCollection()
            val sync = syncSnapshot.value
            val wait = "일정 동기화가 끝난 뒤 다시 등록해 주세요. 선택한 기간은 유지돼요."
            check(sync != null && sync.collectionPath == collection.path && !sync.fromCache &&
                !sync.listenerFailed && !sync.pendingWrites) { wait }
            val snapshot = collection.get(Source.CACHE).await()
            check(!snapshot.metadata.hasPendingWrites()) { wait }
            val tasks = withContext(Dispatchers.Default) {
                plan(snapshot.documents.mapNotNull {
                    if (it.hasMemoPageMarker()) null else checkNotNull(it.toTask()) { wait }
                })
            }
            check(syncSnapshot.value === sync && collection.path == firestoreProvider.tasksCollection().path) { wait }
            collection.putWorkplaceShifts(tasks)
        }
        refreshWidget()
    }

    internal suspend fun createDashboardShift(draft: Task, day: LocalDate) {
        val tasks = firestoreProvider.tasksCollection()
        occurrenceWrites.withLock {
            // Include old documents without sortOrder, without downloading the entire account.
            val cached = tasks.get(Source.CACHE).await()
            check(cached.documents.none { doc -> doc.toTask()?.isActiveDashboardShift(day) == true }) {
                DASHBOARD_SHIFT_EXISTS
            }
            tasks.registerDashboardShift(draft, day)
        }
        refreshWidget()
    }

    /** Compare both day fields on the server before writing either one. */
    internal suspend fun saveDashboardShift(original: Task, updated: Task, day: LocalDate) {
        val ref = firestoreProvider.tasksCollection().document(original.id)
        occurrenceWrites.withLock {
            val cached = ref.get(Source.CACHE).await()
            check(!cached.metadata.hasPendingWrites() && cached.toTask()?.matchesDashboardShift(original, day) == true) {
                DASHBOARD_SHIFT_CHANGED
            }
            ref.patchDashboardShift(original, updated, day)
        }
        refreshWidget()
    }

    /** Generic task deletion detaches children, and generic skipping retains the leave debit. */
    internal suspend fun removeDashboardShift(original: Task, day: LocalDate) {
        check(original.canRemoveDashboardShift(day)) { DASHBOARD_SHIFT_LINKED }
        val tasks = firestoreProvider.tasksCollection()
        val ref = tasks.document(original.id)
        occurrenceWrites.withLock {
            fun safe(current: Task?): Boolean = current != null && current.matchesDashboardShift(original, day) &&
                current.canRemoveDashboardShift(day) && ref.path !in noteDrafts.drafts.value &&
                (!original.repeatRule.isNullOrBlank() || current.copy(
                    createdAt = original.createdAt, updatedAt = original.updatedAt) == original)

            val cachedRoot = ref.get(Source.CACHE).await()
            check(!cachedRoot.metadata.hasPendingWrites() && safe(cachedRoot.toTask())) { DASHBOARD_SHIFT_CHANGED }
            // Android Firestore transactions cannot query children. Require the local and
            // remote trees to agree, then re-read every discovered document in the transaction.
            val descendants = dashboardDescendants(original, day) { parents, limit ->
                val query = tasks.whereIn("parentId", parents).limit(limit.toLong())
                suspend fun rows(source: Source): Map<String, Task> {
                    val result = query.get(source).await()
                    check(result.size() < limit) { DASHBOARD_SHIFT_LINKED }
                    check(!result.metadata.hasPendingWrites()) { DASHBOARD_SHIFT_CHANGED }
                    return result.documents.associate { doc ->
                        check(doc.reference.path !in noteDrafts.drafts.value) { DASHBOARD_SHIFT_LINKED }
                        doc.id to checkNotNull(doc.toTask()) { DASHBOARD_SHIFT_CHANGED }
                    }
                }
                val local = rows(Source.CACHE)
                check(local.values.all { it.canSkipDashboardChild(day) }) { DASHBOARD_SHIFT_LINKED }
                val remote = rows(Source.SERVER)
                check(local.keys == remote.keys && local.all { (id, child) ->
                    remote.getValue(id).matchesDashboardChild(child, day)
                }) { DASHBOARD_SHIFT_CHANGED }
                remote.values.toList()
            }
            val removed = tasks.firestore.runTransaction { tx ->
                val current = tx.get(ref).toTask() ?: return@runTransaction false
                if (!safe(current)) return@runTransaction false
                for (child in descendants) {
                    val childRef = tasks.document(child.id)
                    val latest = tx.get(childRef).toTask() ?: return@runTransaction false
                    if (!latest.matchesDashboardChild(child, day)) return@runTransaction false
                }
                val drafts = noteDrafts.drafts.value
                if (ref.path in drafts || descendants.any { tasks.document(it.id).path in drafts }) {
                    return@runTransaction false
                }
                if (current.repeatRule.isNullOrBlank()) tx.delete(ref)
                else {
                    val now = Timestamp.now()
                    tx.update(ref, dashboardSkipFields(current, day) + ("updatedAt" to now))
                    val skip = mapOf("exceptions" to FieldValue.arrayUnion(day.toString()), "updatedAt" to now)
                    descendants.filter { it.occursOn(day) }.forEach { tx.update(tasks.document(it.id), skip) }
                }
                true
            }.await()
            check(removed) { DASHBOARD_SHIFT_CHANGED }
        }
        refreshWidget()
    }

    /** Confirm that the overlay's write is visible on this device before closing it.
     * Waiting for set().await() instead would leave an offline user stuck in the sheet. */
    suspend fun saveOverlayTask(task: Task, id: String) {
        val ref = firestoreProvider.tasksCollection().document(id)
        ref.putOverlayTask(task)
        refreshWidget()
    }

    suspend fun updateTask(task: Task) {
        // A subtask's day / repeat always come from its parent; an edit to
        // it keeps only its own time and length.
        val toWrite = if (task.isSubtask) {
            cachedTask(task.parentId)?.let { task.followingSchedule(it) } ?: task
        } else task
        val ref = firestoreProvider.tasksCollection().document(task.id)
        val original = task.editorOriginal
        if (original == null) {
            if (ref.path in noteDrafts.drafts.value) {
                // Applying a flag or a date while offline must not enqueue a stale memo array.
                ref.set(toWrite.copy(updatedAt = Timestamp.now()), com.google.firebase.firestore.SetOptions.mergeFields(
                    "id", "title", "listId", "tagIds", "dueDate", "durationMinutes", "completed", "completedAt",
                    "abandoned", "abandonedAt", "priority", "repeatRule", "repeatEnd", "exceptions", "notionUrl",
                    "createdAt", "updatedAt", "sortOrder", "kanbanColumn", "reminders", "pinned", "leaves",
                    "dayShifts", "parentId", "completedDates", "checkWholeSeries"))
            } else ref.set(toWrite.copy(updatedAt = Timestamp.now()))
        } else {
            if (original.memos != toWrite.memos || original.notes != toWrite.notes || original.dayNotes != toWrite.dayNotes) {
                withContext(Dispatchers.IO) { noteDrafts.save(ref.path, original.noteBlocks(), toWrite.memos) }
                widgetScope.launch(Dispatchers.IO) { flushNoteDrafts(ref.parent) }
            }
            ref.update(editorFields(original, toWrite))
        }
        syncSubtasks(toWrite)
        refreshWidget()
    }

    private suspend fun flushNoteDrafts(collection: CollectionReference) = sendNotes.withLock {
        val prefix = collection.path + "/"
        for ((path, pending) in noteDrafts.drafts.value) {
            if (!path.startsWith(prefix)) continue
            val ref = collection.document(path.removePrefix(prefix))
            try {
                val saved = collection.firestore.runTransaction { tx ->
                    val record = tx.get(ref)
                    // A new offline page might not have reached the server yet. Preserve
                    // its draft until this exact page exists, even if a different record does.
                    val latest = if (isMemoPageId(ref.id)) {
                        record.toMemoPage() ?: return@runTransaction false
                    } else record.toTask()
                    if (latest != null) {
                        val merged = pending.applyTo(latest)
                        tx.update(ref, mapOf("memos" to merged.memos, "notes" to merged.notes,
                            "attachments" to merged.attachments, "dayNotes" to merged.dayNotes,
                            "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()))
                    }
                    true
                }.await()
                if (saved) noteDrafts.acknowledge(path, pending.revision)
            } catch (e: com.google.firebase.firestore.FirebaseFirestoreException) {
                // The draft stays visible locally. Reconnect and the background worker retry it.
                if (e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.UNAVAILABLE) return@withLock
                android.util.Log.w("BetterTick", "노트 동기화 대기: ${e.code}")
            }
        }
    }

    private fun editorFields(base: Task, next: Task): Map<String, Any?> = buildMap {
        fun field(name: String, before: Any?, after: Any?) { if (before != after) put(name, after) }
        put("updatedAt", Timestamp.now())
        field("title",base.title,next.title)
        field("dueDate",base.dueDate,next.dueDate)
        field("durationMinutes",base.durationMinutes,next.durationMinutes)
        field("repeatRule",base.repeatRule,next.repeatRule)
        field("repeatEnd",base.repeatEnd,next.repeatEnd)
        field("tagIds",base.tagIds,next.tagIds)
        field("listId",base.listId,next.listId)
        // A board column belongs only to the list that defined it.
        if (base.listId != next.listId) put("kanbanColumn", "")
        field("priority",base.priority,next.priority)
        field("reminders",base.reminders,next.reminders)
        field("pinned",base.isPinned,next.isPinned)
        field("isPinned",base.isPinned,next.isPinned)
        field("abandoned",base.isAbandoned,next.isAbandoned)
        field("isAbandoned",base.isAbandoned,next.isAbandoned)
        field("abandonedAt",base.abandonedAt,next.abandonedAt)
        field("dayShifts",base.dayShifts,next.dayShifts)
        putAll(editorLeaveFields(base.leaves, next.leaves))
        field("notionUrl",base.notionUrl,next.notionUrl)
        field("checkWholeSeries",base.checkWholeSeries,next.checkWholeSeries)
    }

    // --- 하위 할일 ---

    private suspend fun cachedTask(id: String): Task? = runCatching {
        firestoreProvider.tasksCollection().document(id).get(Source.CACHE).await().toTask()
    }.getOrNull()

    private suspend fun cachedSubtasks(parentId: String): List<Task> = runCatching {
        firestoreProvider.tasksCollection().whereEqualTo("parentId", parentId)
            .get(Source.CACHE).await().documents.mapNotNull { it.toTask() }
    }.getOrDefault(emptyList())

    /** Re-copies [parent]'s schedule onto its subtasks that drifted, then theirs, all the way down. */
    private suspend fun syncSubtasks(parent: Task, depth: Int = 0) {
        if (parent.id.isBlank() || depth > 16) return
        cachedSubtasks(parent.id).forEach { child ->
            val synced = child.followingSchedule(parent)
            if (!child.followsSchedule(parent)) {
                firestoreProvider.tasksCollection().document(child.id)
                    .set(synced.copy(updatedAt = Timestamp.now()))
            }
            syncSubtasks(synced, depth + 1)
        }
    }

    private suspend fun syncSubtasks(parentId: String) {
        cachedTask(parentId)?.let { syncSubtasks(it) }
    }

    /**
     * Nests [child] under [parent]: it now repeats with the parent, at its own
     * time. [child]'s own subtasks stay under it and follow its new schedule.
     */
    suspend fun nestTask(child: Task, parent: Task) {
        if (child.id.isBlank() || parent.id.isBlank() || child.id == parent.id) return
        val nested = child.followingSchedule(parent, fresh = true)
        firestoreProvider.tasksCollection().document(child.id)
            .set(nested.copy(updatedAt = Timestamp.now()))
        syncSubtasks(nested)
        refreshWidget()
    }

    /** Takes [child] out of its parent; it stays on [day] as a one-off task. */
    suspend fun unnestTask(child: Task, day: LocalDate) {
        if (child.id.isBlank()) return
        firestoreProvider.tasksCollection().document(child.id)
            .set(child.unlinkedOn(day).copy(updatedAt = Timestamp.now()))
        refreshWidget()
    }

    /**
     * 완료 / 취소됨 / 내일로 미루기 / 되돌리기. [shownDate] is the day the task
     * was tapped on (calendar day or widget day) — a recurring task only
     * moves that one occurrence.
     */
    suspend fun applyStatus(task: Task, action: com.bettertick.data.model.TaskStatusAction, shownDate: LocalDate?) {
        val day = task.statusDay(shownDate)
        when (action) {
            com.bettertick.data.model.TaskStatusAction.COMPLETE -> {
                if (day != null) {
                    // Only this day: lift its 취소 and check it.
                    setOccurrenceAbandoned(task.id, day, false)
                    setOccurrenceComplete(task.id, day, true)
                } else {
                    if (task.isAbandoned) setAbandoned(task.id, false)
                    toggleComplete(task.id, true)
                }
            }
            com.bettertick.data.model.TaskStatusAction.REOPEN -> {
                if (day != null) {
                    setOccurrenceAbandoned(task.id, day, false)
                    setOccurrenceComplete(task.id, day, false)
                } else {
                    if (task.isAbandoned) setAbandoned(task.id, false)
                    if (task.isCompleted) toggleComplete(task.id, false)
                }
            }
            com.bettertick.data.model.TaskStatusAction.CANCEL -> {
                if (day != null) {
                    // 반복 일정: cancel just this day, the other days stay as they are.
                    setOccurrenceComplete(task.id, day, false)
                    setOccurrenceAbandoned(task.id, day, true)
                } else {
                    if (task.isCompleted) toggleComplete(task.id, false)
                    setAbandoned(task.id, true)
                }
            }
            com.bettertick.data.model.TaskStatusAction.POSTPONE -> postponeToTomorrow(task, shownDate)
        }
    }

    /** 내일로 미루기: the day after the shown day (or after today, if that day already passed). */
    private suspend fun postponeToTomorrow(task: Task, shownDate: LocalDate?) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val due = task.dueDate?.toDate()?.toInstant()?.atZone(zone)
        val from = shownDate ?: due?.toLocalDate() ?: today
        val target = (if (from.isBefore(today)) today else from).plusDays(1)
        if (!task.repeatRule.isNullOrBlank()) {
            moveOccurrence(task.id, from, target)
            return
        }
        val time = due?.toLocalTime() ?: java.time.LocalTime.MIDNIGHT
        setDueDate(task.id, Timestamp(Date.from(target.atTime(time).atZone(zone).toInstant())))
        refreshWidget()
    }

    /**
     * Pull edits made on other devices into the local cache (every cache
     * listener then repaints). Runs from the 15-minute widget worker, so it
     * must stay cheap on Firestore reads:
     *
     * - Usually only tasks whose `updatedAt` changed since the last pull are
     *   fetched (an unchanged collection costs a single read).
     * - Once a day a full pull also drops tasks deleted elsewhere and picks up
     *   old documents without `updatedAt`.
     */
    suspend fun refreshFromServer() {
        flushNoteDrafts(firestoreProvider.tasksCollection())
        val prefs = appContext.getSharedPreferences(SYNC_PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val lastFull = prefs.getLong("tasks_full_sync", 0L)
        val lastPull = prefs.getLong("tasks_pull", 0L)
        val full = now - lastFull > FULL_SYNC_EVERY_MS || lastPull == 0L
        val ok = kotlinx.coroutines.withTimeoutOrNull(10_000) {
            runCatching {
                if (full) {
                    firestoreProvider.tasksCollection().get(Source.SERVER).await()
                } else {
                    // Margin for other devices' clocks (updatedAt is set on the client).
                    val since = Timestamp(Date(lastPull - CLOCK_MARGIN_MS))
                    firestoreProvider.tasksCollection()
                        .whereGreaterThan("updatedAt", since)
                        .get(Source.SERVER).await()
                }
            }.isSuccess
        } == true
        if (ok) {
            prefs.edit().apply {
                putLong("tasks_pull", now)
                if (full) putLong("tasks_full_sync", now)
            }.apply()
        }
    }

    suspend fun toggleComplete(taskId: String, isCompleted: Boolean) {
        val repeating = cachedTask(taskId)?.takeIf { it.checksPerDay() }
        if (repeating != null) {
            applyStatus(repeating, if (isCompleted) com.bettertick.data.model.TaskStatusAction.COMPLETE
                else com.bettertick.data.model.TaskStatusAction.REOPEN, null)
            return
        }
        // 1) 즉시 optimistic 반영 → UI 곧바로 토글
        _optimisticCompleted.update { it + (taskId to isCompleted) }
        // 2) 양 필드명에 동시 write (Kotlin is* Boolean 매퍼 필드명 SDK별 차이 우회)
        val updates = mapOf(
            "isCompleted" to isCompleted,
            "completed" to isCompleted,
            "completedAt" to if (isCompleted) Timestamp.now() else null,
            "updatedAt" to Timestamp.now()
        )
        runCatching {
            firestoreProvider.tasksCollection().document(taskId)
                .set(updates, com.google.firebase.firestore.SetOptions.merge())
        }.onFailure { e ->
            android.util.Log.e("TaskRepository", "toggleComplete write failed $taskId", e)
        }
        refreshWidget()
    }

    /** 날짜별 체크: marks only the occurrence on [day] done / not done. */
    /** 날짜별 취소: mark / unmark only [day] of a repeating task as cancelled. */
    suspend fun setOccurrenceAbandoned(taskId: String, day: LocalDate, abandoned: Boolean) {
        val key = com.bettertick.data.model.abandonedKey(day)
        runCatching {
            firestoreProvider.tasksCollection().document(taskId).update(
                mapOf(
                    "completedDates" to if (abandoned) com.google.firebase.firestore.FieldValue.arrayUnion(key)
                        else com.google.firebase.firestore.FieldValue.arrayRemove(key),
                    "updatedAt" to Timestamp.now()
                )
            )
        }.onFailure { e ->
            android.util.Log.e("TaskRepository", "setOccurrenceAbandoned failed $taskId", e)
        }
        refreshWidget()
    }

    suspend fun setOccurrenceComplete(taskId: String, day: LocalDate, done: Boolean) {
        val key = day.toString()
        runCatching {
            firestoreProvider.tasksCollection().document(taskId).update(
                mapOf(
                    "completedDates" to if (done) com.google.firebase.firestore.FieldValue.arrayUnion(key)
                        else com.google.firebase.firestore.FieldValue.arrayRemove(key),
                    "updatedAt" to Timestamp.now()
                )
            )
        }.onFailure { e ->
            android.util.Log.e("TaskRepository", "setOccurrenceComplete failed $taskId", e)
        }
        refreshWidget()
    }

    /**
     * Check / uncheck [task] as shown on [day]: a repeating task that checks
     * per day only flips that occurrence, anything else flips the task.
     */
    suspend fun toggleCompleteOn(task: Task, day: LocalDate?) {
        val occurrence = task.statusDay(day)
        if (occurrence != null) {
            if (task.abandonedOn(occurrence)) {
                applyStatus(task, com.bettertick.data.model.TaskStatusAction.REOPEN, occurrence)
                return
            }
            setOccurrenceComplete(task.id, occurrence, !task.completedOn(occurrence))
        } else {
            applyStatus(task, if (task.isCompleted || task.isAbandoned) com.bettertick.data.model.TaskStatusAction.REOPEN else com.bettertick.data.model.TaskStatusAction.COMPLETE, day)
        }
    }

    suspend fun setAbandoned(taskId: String, isAbandoned: Boolean) {
        _optimisticAbandoned.update { it + (taskId to isAbandoned) }
        val updates = mapOf(
            "isAbandoned" to isAbandoned,
            "abandoned" to isAbandoned,
            "abandonedAt" to if (isAbandoned) Timestamp.now() else null,
            "updatedAt" to Timestamp.now()
        )
        runCatching {
            firestoreProvider.tasksCollection().document(taskId)
                .set(updates, com.google.firebase.firestore.SetOptions.merge())
        }.onFailure { e ->
            android.util.Log.e("TaskRepository", "setAbandoned write failed $taskId", e)
        }
        refreshWidget()
    }

    /** Moves a task to [date], keeping its time of day (all-day tasks stay all-day). */
    suspend fun moveToDate(taskId: String, date: LocalDate) {
        val zone = ZoneId.systemDefault()
        val time = cachedTask(taskId)?.dueDate?.toDate()?.toInstant()?.atZone(zone)?.toLocalTime()
            ?: java.time.LocalTime.MIDNIGHT
        setDueDate(taskId, Timestamp(Date.from(date.atTime(time).atZone(zone).toInstant())))
    }

    suspend fun setDueDate(taskId: String, dueDate: Timestamp?) {
        firestoreProvider.tasksCollection().document(taskId).update(
            mapOf(
                "dueDate" to dueDate,
                "updatedAt" to Timestamp.now()
            )
        )
        syncSubtasks(taskId)
        refreshWidget()
    }

    /** The task deleted last and when (epoch ms) — lets the UI offer 실행 취소. */
    private val _recentlyDeleted = kotlinx.coroutines.flow.MutableStateFlow<Pair<Task, Long>?>(null)
    val recentlyDeleted: kotlinx.coroutines.flow.StateFlow<Pair<Task, Long>?> = _recentlyDeleted
    /** Subtasks freed by the last delete, so 실행 취소 can nest them again. */
    private var freedSubtaskIds: List<String> = emptyList()

    suspend fun deleteTask(taskId: String) {
        val doc = firestoreProvider.tasksCollection().document(taskId)
        val existing = runCatching { doc.get(Source.CACHE).await().toTask() }.getOrNull()
        // Its subtasks become standalone and keep the schedule they had.
        val freed = cachedSubtasks(taskId)
        freed.forEach { child ->
            firestoreProvider.tasksCollection().document(child.id)
                .update(mapOf("parentId" to "", "updatedAt" to Timestamp.now()))
        }
        doc.delete()
        if (existing != null) {
            freedSubtaskIds = freed.map { it.id }
            _recentlyDeleted.value = existing to System.currentTimeMillis()
        }
        refreshWidget()
    }

    /** Puts back the task [deleteTask] removed last, under its old id. */
    suspend fun undoDelete() {
        val task = _recentlyDeleted.value?.first ?: return
        _recentlyDeleted.value = null
        if (task.id.isBlank()) return
        firestoreProvider.tasksCollection().document(task.id).set(task)
        freedSubtaskIds.forEach { id ->
            firestoreProvider.tasksCollection().document(id)
                .update(mapOf("parentId" to task.id, "updatedAt" to Timestamp.now()))
        }
        freedSubtaskIds = emptyList()
        refreshWidget()
    }

    fun clearRecentlyDeleted() {
        _recentlyDeleted.value = null
    }

    private val occurrenceWrites = Mutex()
    private val _recentOccurrence = MutableStateFlow<OccurrenceUndo?>(null)
    internal val recentOccurrence: kotlinx.coroutines.flow.StateFlow<OccurrenceUndo?> = _recentOccurrence

    suspend fun skipOccurrence(taskId: String, date: LocalDate) = occurrenceWrites.withLock {
        val root = cachedTask(taskId) ?: return@withLock
        val tasks = firestoreProvider.tasksCollection()
        tasks.skipScheduledTree(root, date, ::cachedSubtasks)?.let {
            _recentOccurrence.value = it
            refreshWidget()
        }
    }

    suspend fun moveOccurrence(taskId: String, sourceDate: LocalDate, newDate: LocalDate) {
        if (sourceDate == newDate) return
        occurrenceWrites.withLock {
            val root = cachedTask(taskId) ?: return
            val tasks = firestoreProvider.tasksCollection()
            tasks.moveScheduledDayWithUndo(root, sourceDate, newDate, ::cachedSubtasks)?.let {
                _recentOccurrence.value = it
                refreshWidget()
            }
        }
    }

    internal fun dismissOccurrence(ticket: OccurrenceUndo) {
        _recentOccurrence.compareAndSet(ticket, null)
    }

    internal suspend fun undoOccurrence(ticket: OccurrenceUndo): Boolean = occurrenceWrites.withLock {
        if (!_recentOccurrence.compareAndSet(ticket, null)) return@withLock false
        try {
            val tasks = firestoreProvider.tasksCollection()
            if (tasks.path != ticket.path) return@withLock false
            // Do not delete a one-off copy from a stale/offline view. Wait until the
            // original write is acknowledged, then guard and restore on the server.
            val copies = ticket.changes.mapNotNull { it.copy }.map { it.id }.toSet()
            val ready = withTimeoutOrNull(8_000) {
                ticket.saved.await()
                if (firestoreProvider.tasksCollection().path != ticket.path) return@withTimeoutOrNull false
                // Local edits may still be waiting to sync, so guard both views.
                val localRows = (ticket.changes.map { it.original.id } + copies).associateWith { id ->
                    tasks.document(id).get(Source.CACHE).await().toTask()
                }
                if (!ticket.canRestore(localRows)) return@withTimeoutOrNull false
                for (ids in copies.chunked(30)) {
                    val query = tasks.whereIn("parentId", ids)
                    if (query.get(Source.CACHE).await().documents.any { it.id !in copies } ||
                        query.get(Source.SERVER).await().documents.any { it.id !in copies }) return@withTimeoutOrNull false
                }
                true
            } ?: false
            if (!ready) return@withLock false
            // Once a server mutation starts, wait for its actual outcome instead of
            // timing out the caller while the transaction could still commit.
            val restored = tasks.restoreScheduledOccurrence(ticket)
            if (restored) refreshWidget()
            restored
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("TaskRepository", "Could not undo occurrence", e)
            false
        }
    }

}

/** A registration only adds documents. Never accept a caller-supplied id for a batch. */
internal suspend fun CollectionReference.putWorkplaceShifts(tasks: List<Task>) {
    require(tasks.size in 1..31 && tasks.all { it.id.isEmpty() })
    val batch = firestore.batch()
    tasks.forEach { task ->
        val ref = document()
        batch.set(ref, task.copy(id = ref.id))
    }
    batch.commit().await()
}

private const val DASHBOARD_SHIFT_CHANGED = "근무 일정이 변경됐어요. 다시 열어 확인해 주세요."
private const val DASHBOARD_SHIFT_LINKED = "메모나 하위 할 일 등 연결된 기록이 있어요. 할 일 상세에서 확인해 주세요."

private const val DASHBOARD_SHIFT_EXISTS = "이미 등록된 근무가 있어요. 다시 열어 확인해 주세요."

private fun Task.isActiveDashboardShift(day: LocalDate) =
    !isSubtask && dueDate != null && occursOn(day) && !abandonedOn(day) && isShiftTask()

/** Two devices registering the same day here contend on the same document. A previous
 * shift moved to another date must never be overwritten or prevent a replacement. */
internal suspend fun CollectionReference.registerDashboardShift(draft: Task, day: LocalDate) {
    check(draft.id.isEmpty() && draft.repeatRule.isNullOrBlank() && draft.isActiveDashboardShift(day))
    firestore.runTransaction { tx ->
        var index = 0
        var ref = document("shift-$day")
        while (true) {
            val snapshot = tx.get(ref)
            if (!snapshot.exists()) break
            check(snapshot.toTask()?.isActiveDashboardShift(day) == false) { DASHBOARD_SHIFT_EXISTS }
            check(++index <= 10) { DASHBOARD_SHIFT_CHANGED }
            ref = document("shift-$day-$index")
        }
        tx.set(ref, draft.copy(id = ref.id))
        true
    }.await()
}

internal suspend fun DocumentReference.patchDashboardShift(original: Task, updated: Task, day: LocalDate) {
    val fields = dashboardShiftFields(original, updated, day)
    if (fields.isEmpty()) return
    val saved = firestore.runTransaction { tx ->
        if (tx.get(this).toTask()?.matchesDashboardShift(original, day) != true) return@runTransaction false
        tx.update(this, fields + ("updatedAt" to Timestamp.now()))
        true
    }.await()
    check(saved) { DASHBOARD_SHIFT_CHANGED }
}

internal fun Task.matchesDashboardShift(original: Task, day: LocalDate): Boolean =
    id == original.id && title == original.title && !isSubtask && !original.isSubtask &&
        !abandonedOn(day) && !original.abandonedOn(day) &&
        dueDate == original.dueDate && durationMinutes == original.durationMinutes &&
        repeatRule == original.repeatRule && repeatEnd == original.repeatEnd && occursOn(day) &&
        dayShifts[day.toString()] == original.dayShifts[day.toString()] &&
        leaves[day.toString()] == original.leaves[day.toString()]

private fun Task.dashboardSuffix() = title.trim().removePrefix(normalizeShiftLabel(title)).trim()

private fun String.isExactLeaveSuffix(): Boolean {
    val suffix = replace('（', '(').replace('）', ')')
    return SELECTABLE_LEAVE_TYPES.any { suffix == "($it)" }
}

/** Limit even a stale or over-broad draft to the two selected map entries. */
internal fun dashboardShiftFields(original: Task, updated: Task, day: LocalDate): Map<String, Any> = buildMap {
    check(original.id.isNotBlank() && '/' !in original.id && original.id == updated.id &&
        !original.isSubtask && !updated.isSubtask && !original.abandonedOn(day) &&
        original.isShiftTask() && original.occursOn(day)) { DASHBOARD_SHIFT_CHANGED }
    if (original.title != updated.title) {
        val before = original.dashboardSuffix()
        val after = updated.dashboardSuffix()
        check(original.repeatRule.isNullOrBlank() && updated.isShiftTask() &&
            (before == after || (after.isEmpty() && before.isExactLeaveSuffix()))) { DASHBOARD_SHIFT_CHANGED }
        put("title", updated.title)
    }
    val key = day.toString()
    val kind = updated.dayShifts[key]
    if (kind != original.dayShifts[key]) {
        check(kind == null || kind in SHIFT_LABELS) { DASHBOARD_SHIFT_CHANGED }
        put("dayShifts.$key", kind ?: FieldValue.delete())
    }
    val leave = updated.leaves[key]
    if (leave != original.leaves[key]) {
        check(leave.isNullOrEmpty() || leave in SELECTABLE_LEAVE_TYPES) { DASHBOARD_SHIFT_CHANGED }
        put("leaves.$key", leave ?: FieldValue.delete())
    }
}

internal fun Task.canRemoveDashboardShift(day: LocalDate): Boolean {
    if (id.isBlank() || '/' in id || isSubtask || !isShiftTask() || !occursOn(day) ||
        completedOn(day) || abandonedOn(day)) return false
    val key = day.toString()
    if (!repeatRule.isNullOrBlank()) return !hasDashboardDayHistory(day)
    // A one-off is physically deleted. Protect custom title annotations and other dated history.
    val suffix = dashboardSuffix()
    if (suffix.isNotEmpty() && !suffix.isExactLeaveSuffix()) return false
    return notes.isBlank() && memos.isEmpty() && dayNotes.isEmpty() && attachments.isEmpty() &&
        notionUrl.isBlank() && exceptions.isEmpty() && completedDates.isEmpty() &&
        completedAt == null && abandonedAt == null && dayShifts.keys.all { it == key } && leaves.keys.all { it == key }
}

private fun Task.hasDashboardDayHistory(day: LocalDate): Boolean {
    val key = day.toString()
    return key in dayNotes || memos.any { it.day == key } ||
        key in completedDates || abandonedKey(day) in completedDates
}

/** An already skipped child stays untouched. Never hide a separate dated record. */
internal fun Task.canSkipDashboardChild(day: LocalDate): Boolean {
    if (!isSubtask || id.isBlank() || '/' in id || id == parentId ||
        repeatRule.isNullOrBlank() || dueDate == null || !leaves[day.toString()].isNullOrBlank()) return false
    return !occursOn(day) || (!completedOn(day) && !abandonedOn(day) &&
        !hasDashboardDayHistory(day) && day.toString() !in dayShifts)
}

internal fun Task.matchesDashboardChild(expected: Task, day: LocalDate): Boolean =
    id == expected.id && parentId == expected.parentId && title == expected.title &&
        dueDate == expected.dueDate && durationMinutes == expected.durationMinutes &&
        repeatRule == expected.repeatRule && repeatEnd == expected.repeatEnd &&
        occursOn(day) == expected.occursOn(day) && canSkipDashboardChild(day) && expected.canSkipDashboardChild(day)

/** One bounded parent-id query per level, with an extra row to detect truncation. */
internal suspend fun dashboardDescendants(
    root: Task, day: LocalDate, load: suspend (parents: List<String>, limit: Int) -> List<Task>
): List<Task> {
    val maxChildren = if (root.repeatRule.isNullOrBlank()) 0 else 30 // Firestore whereIn limit
    val seen = mutableSetOf(root.id)
    val descendants = mutableListOf<Task>()
    var parents = listOf(root)
    while (parents.isNotEmpty()) {
        val ids = parents.map { it.id }
        val limit = maxChildren - descendants.size + 1
        val children = load(ids, limit)
        check(children.size < limit && children.all { child ->
            seen.add(child.id) && child.canSkipDashboardChild(day) && parents.any {
                it.id == child.parentId && (it.occursOn(day) || !child.occursOn(day))
            }
        }) { DASHBOARD_SHIFT_LINKED }
        descendants += children
        parents = children
    }
    return descendants
}

internal fun dashboardSkipFields(original: Task, day: LocalDate): Map<String, Any> = buildMap {
    check(!original.repeatRule.isNullOrBlank() && original.canRemoveDashboardShift(day)) { DASHBOARD_SHIFT_LINKED }
    val key = day.toString()
    put("exceptions", FieldValue.arrayUnion(key))
    // Leave history reads dates even on skipped occurrences.
    if (key in original.leaves) put("leaves.$key", FieldValue.delete())
}

/** A stale editor must not replace other dates on a recurring task. */
internal fun editorLeaveFields(before: Map<String, String>, after: Map<String, String>): Map<String, Any> {
    if (before == after) return emptyMap()
    return buildMap {
        for (day in before.keys + after.keys) {
            if (before[day] == after[day]) continue
            // Only canonical dates can become dotted Firestore field paths. Leave legacy keys untouched.
            if (runCatching { LocalDate.parse(day) }.getOrNull()?.toString() != day) continue
            // An explicit empty string suppresses a legacy title suffix. Only a removed key is a deletion.
            put("leaves.$day", after[day] ?: FieldValue.delete())
        }
    }
}

/** Compatibility entry point for the offline write regression fixtures. */
internal suspend fun CollectionReference.moveScheduledDay(
    root: Task, from: LocalDate, to: LocalDate, children: suspend (String) -> List<Task>
): Boolean = moveScheduledDayWithUndo(root, from, to, children) != null

/** Queue the exceptions and the corresponding one-off tasks in a single offline-capable write. */
internal suspend fun CollectionReference.moveScheduledDayWithUndo(
    root: Task,
    from: LocalDate,
    to: LocalDate,
    children: suspend (String) -> List<Task>
): OccurrenceUndo? {
    if (from == to || root.repeatRule.isNullOrBlank() || !root.occursOn(from)) return null
    val changes = mutableListOf<OccurrenceChange>()
    val batch = firestore.batch()
    val seen = mutableSetOf<String>()
    val now = Timestamp.now()
    val source = from.toString()
    suspend fun move(task: Task, parent: String) {
        if (!seen.add(task.id)) return
        val copy = document()
        val blocks = task.noteBlocks().filter { it.day.isBlank() || it.day == source }
            .map { if (it.day.isBlank()) it else it.copy(day = "") }
        val detached = task.unlinkedOn(to).copy(
            id = copy.id, parentId = parent, createdAt = now, updatedAt = now,
            isCompleted = task.completedOn(from), isAbandoned = task.abandonedOn(from),
            completedDates = emptyList(), checkWholeSeries = false,
            leaves = task.leaves[source]?.let { mapOf(to.toString() to it) }.orEmpty(),
            dayShifts = task.dayShifts[source]?.let { mapOf(to.toString() to it) }.orEmpty(),
            memos = blocks, notes = blocks.commonNoteText(), attachments = blocks.noteAttachments(),
            dayNotes = emptyMap()
        )
        val original = document(task.id)
        // The leave ledger deliberately reads dated entries even on exceptions.
        // Transfer just this day's leave in the same offline-capable batch.
        val exceptions = FieldValue.arrayUnion(source)
        if (source in task.leaves) {
            batch.update(original, FieldPath.of("leaves", source), FieldValue.delete(),
                FieldPath.of("exceptions"), exceptions, FieldPath.of("updatedAt"), now)
        } else {
            batch.update(original, mapOf("exceptions" to exceptions, "updatedAt" to now))
        }
        batch.set(copy, detached)
        changes += OccurrenceChange(task, detached)
        children(task.id).filter { it.occursOn(from) }.forEach { move(it, copy.id) }
    }
    move(root, "")
    if (changes.size > 250) return null // Firestore permits at most 500 writes.
    return OccurrenceUndo(path, from, to, changes, batch.commit())
}

internal suspend fun CollectionReference.skipScheduledTree(
    root: Task, day: LocalDate, children: suspend (String) -> List<Task>
): OccurrenceUndo? {
    if (root.repeatRule.isNullOrBlank() || !root.occursOn(day)) return null
    val batch = firestore.batch()
    val changes = mutableListOf<OccurrenceChange>()
    val seen = mutableSetOf<String>()
    val now = Timestamp.now()
    suspend fun skip(task: Task) {
        if (!seen.add(task.id)) return
        if (!task.repeatRule.isNullOrBlank() && task.occursOn(day)) {
            batch.update(document(task.id), mapOf(
                "exceptions" to FieldValue.arrayUnion(day.toString()), "updatedAt" to now
            ))
            changes += OccurrenceChange(task)
        }
        children(task.id).forEach { skip(it) }
    }
    skip(root)
    if (changes.size > 500) return null
    return OccurrenceUndo(path, day, null, changes, batch.commit())
}

/** Append just this exception. A stale copy must not erase other skipped dates or completion history. */
internal fun DocumentReference.skipScheduledDay(task: Task, date: LocalDate): Boolean {
    if (id != task.id || task.repeatRule.isNullOrBlank() || !task.occursOn(date)) return false
    update(mapOf(
        "exceptions" to com.google.firebase.firestore.FieldValue.arrayUnion(date.toString()),
        "updatedAt" to Timestamp.now()
    ))
    return true
}

internal suspend fun DocumentReference.putOverlayTask(task: Task) {
    val pending = set(task.copy(id = id))
    val local = get(Source.CACHE).await()
    if (pending.isComplete) pending.await()
    check(local.exists() && local.getString("title") == task.title)
}

private fun DocumentSnapshot.hasMemoPageMarker() = isMemoPageId(id) && get("listId") == MEMO_PAGE_LIST

private fun DocumentSnapshot.toMemoPage(): Task? =
    if (isMemoPageRecord(id, get("id"), get("listId"),
            contains("sortOrder") || contains("dueDate") || contains("parentId"))) readTask() else null

private fun DocumentSnapshot.toTask(): Task? = if (hasMemoPageMarker()) null else readTask()

/**
 * Firestore's mapper turns Kotlin `isCompleted` into a "completed" field on
 * write but can't map it back onto the `val`, so Boolean `is*` flags read
 * as false. Read them from the document directly (either field name).
 */
private fun DocumentSnapshot.readTask(): Task? =
    toObject(Task::class.java)?.copy(
        id = id,
        isCompleted = getBoolean("completed") ?: getBoolean("isCompleted") ?: false,
        isAbandoned = getBoolean("abandoned") ?: getBoolean("isAbandoned") ?: false,
        isPinned = getBoolean("pinned") ?: getBoolean("isPinned") ?: false
    )

internal suspend fun CollectionReference.restoreScheduledOccurrence(ticket: OccurrenceUndo): Boolean {
    if (path != ticket.path) return false
    val tasks = this
    val copies = ticket.changes.mapNotNull { it.copy }.map { it.id }
    return tasks.firestore.runTransaction { tx ->
        val rows = (ticket.changes.map { it.original.id } + copies).associateWith { id ->
            tx.get(tasks.document(id)).toTask()
        }
        if (!ticket.canRestore(rows)) return@runTransaction false
        ticket.changes.forEach { change ->
            val original = tasks.document(change.original.id)
            val exception = FieldValue.arrayRemove(ticket.date.toString())
            val leave = change.original.leaves[ticket.date.toString()]
            val now = Timestamp.now()
            if (change.copy != null && leave != null) {
                tx.update(original, FieldPath.of("exceptions"), exception,
                    FieldPath.of("leaves", ticket.date.toString()), leave, FieldPath.of("updatedAt"), now)
            } else {
                tx.update(original, mapOf("exceptions" to exception, "updatedAt" to now))
            }
            change.copy?.let { tx.delete(tasks.document(it.id)) }
        }
        true
    }.await()
}
