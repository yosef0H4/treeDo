package com.todo.sync

import com.todo.model.RecurringTaskScheduler
import com.todo.model.RankingSystem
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
        applyWatchOutcome(itemId, RankingSystem.OutcomeType.SUCCESS)
    }

    suspend fun handleWatchFail(itemId: String) {
        applyWatchOutcome(itemId, RankingSystem.OutcomeType.MANUAL_SKIP)
    }

    private suspend fun applyWatchOutcome(itemId: String, outcomeType: RankingSystem.OutcomeType) {
        val item = repo.getById(itemId) ?: return
        val now = Clock.System.now().toEpochMilliseconds()
        val basePoints = RankingSystem.basePointsByTask(repo.getAllItems())[item.id] ?: 0
        val settings = repo.getSettings()
        repo.setProfile(RankingSystem.applyOutcome(repo.getProfile(), basePoints, outcomeType, settings.rankTargetMmr).copy(updatedAt = now))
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
