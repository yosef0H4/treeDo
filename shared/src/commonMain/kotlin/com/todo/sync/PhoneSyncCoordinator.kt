package com.todo.sync

import com.todo.model.RecurringTaskScheduler
import com.todo.repository.TodoRepository
import com.todo.wear.WearDataPusher
import kotlin.time.Clock

class PhoneSyncCoordinator(
    private val syncEngine: Syncer,
    private val repo: TodoRepository,
    private val wearPusher: WearDataPusher,
) : Syncer {
    override suspend fun sync() = syncAll()

    suspend fun syncAll() {
        syncEngine.sync()
        pushToWatch()
    }

    suspend fun pushToWatch() {
        wearPusher.pushItems(repo.getAllItems())
    }

    suspend fun handleWatchSuccess(itemId: String) {
        advanceFromWatch(itemId)
    }

    suspend fun handleWatchFail(itemId: String) {
        advanceFromWatch(itemId)
    }

    private suspend fun advanceFromWatch(itemId: String) {
        val item = repo.getById(itemId) ?: return
        val now = Clock.System.now().toEpochMilliseconds()
        val normalized = RecurringTaskScheduler.rollForwardIfOverdue(item, now)
        repo.upsert(
            normalized.copy(
                nextDueAt = RecurringTaskScheduler.advanceToNextDay(
                    normalized.scheduledTimeMinutes,
                    normalized.nextDueAt,
                ),
                updatedAt = now,
            )
        )
        pushToWatch()
    }
}
