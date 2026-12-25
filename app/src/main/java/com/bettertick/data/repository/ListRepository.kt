package com.bettertick.data.repository

import com.bettertick.data.firebase.FirestoreProvider
import com.bettertick.data.model.TaskList
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import com.google.firebase.firestore.ListenSource
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SnapshotListenOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ListRepository @Inject constructor(
    private val firestoreProvider: FirestoreProvider
) {
    private val cacheOptions = SnapshotListenOptions.Builder()
        .setSource(ListenSource.CACHE)
        .build()

    fun observeLists(): Flow<List<TaskList>> = callbackFlow {
        val registration = firestoreProvider.listsCollection()
            .orderBy("sortOrder", Query.Direction.ASCENDING)
            .addSnapshotListener(cacheOptions) { snapshot, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                trySend(snapshot?.documents?.mapNotNull { it.toSavedList() }.orEmpty())
            }
        awaitClose { registration.remove() }
    }

    suspend fun addList(list: TaskList): String = firestoreProvider.listsCollection().createLocalList(list)

    suspend fun updateList(list: TaskList) {
        firestoreProvider.listsCollection().document(list.id).set(list)
    }

    suspend fun setPinned(listId: String, pinned: Boolean) {
        firestoreProvider.listsCollection().document(listId)
            .update(mapOf("isPinned" to pinned, "pinned" to pinned))
    }

    suspend fun deleteList(listId: String) {
        firestoreProvider.listsCollection().document(listId).delete()
    }
}

/** Full Kotlin writes use pinned/default, while individual switches have used isPinned/isDefault. */
internal fun DocumentSnapshot.toSavedList(): TaskList? =
    toObject(TaskList::class.java)?.copy(
        id = id,
        isPinned = getBoolean("isPinned") ?: getBoolean("pinned") ?: false,
        isDefault = getBoolean("isDefault") ?: getBoolean("default") ?: false
    )

/** Select a new destination only after the write is visible, including when offline. */
internal suspend fun CollectionReference.createLocalList(list: TaskList): String {
    val doc = document()
    val pending = doc.set(list.copy(id = doc.id))
    val local = doc.get(Source.CACHE).await()
    if (pending.isComplete) pending.await()
    check(local.getString("name") == list.name)
    return doc.id
}
