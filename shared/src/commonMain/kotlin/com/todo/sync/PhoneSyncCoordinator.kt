package com.todo.sync

import com.todo.model.TodoItem
import com.todo.repository.TodoRepository
import com.todo.wear.WearDataPusher
import kotlinx.datetime.Clock

/**
 * Coordinates server sync (Ktor) and watch push (Data Layer) on the phone.
 * Pure Kotlin — fully testable without Android or GMS.
 */
class PhoneSyncCoordinator(
    private val syncEngine: Syncer,
    private val repo: TodoRepository,
    private val wearPusher: WearDataPusher,
) : Syncer {
    /** Full sync: pull/push server, then push current list to watch. Called by ViewModel. */
    override suspend fun sync() = syncAll()

    suspend fun syncAll() {
        syncEngine.sync()
        pushToWatch()
    }

    /** Push current local state to watch without talking to server. */
    suspend fun pushToWatch() {
        wearPusher.pushItems(repo.getAllItems())
    }

    /**
     * Called when the watch sends a toggle command via MessageClient.
     * Applies the toggle locally and immediately pushes the updated list back to the watch.
     */
    suspend fun handleWatchToggle(itemId: String) {
        val item = repo.getById(itemId) ?: return
        repo.upsert(
            item.copy(
                done = !item.done,
                updatedAt = Clock.System.now().toEpochMilliseconds(),
            )
        )
        pushToWatch()
    }
}
