package com.todo.sync

import com.todo.model.RecurringTaskScheduler
import com.todo.model.RankingSystem
import com.todo.model.TaskTree
import com.todo.repository.TodoStore
import com.todo.wear.WearDataPusher
import kotlin.time.Clock

class PhoneSyncCoordinator(
    private val syncEngine: Syncer,
    private val repo: TodoStore,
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
        val allItems = TaskTree.ensureDayRoot(repo.getAllItems(), now)
        val current = allItems.firstOrNull { it.id == itemId } ?: return
        val basePoints = RankingSystem.basePointsByTask(allItems)[item.id] ?: 0
        val settings = repo.getSettings()
        repo.setProfile(RankingSystem.applyOutcome(repo.getProfile(), basePoints, outcomeType, settings.rankTargetMmr).copy(updatedAt = now))
        val updated = current.copy(
                nextDueAt = current.nextDueAt?.let {
                    RecurringTaskScheduler.advanceToNextDay(current.effectiveScheduledTimeMinutes, it)
                } ?: RecurringTaskScheduler.nextDueAt(current.effectiveScheduledTimeMinutes, now),
                lastOutcomeAt = now,
                updatedAt = now,
            )
        val withOutcome = allItems.map { if (it.id == updated.id) updated else it }
        repo.replaceAll(TaskTree.recompute(TaskTree.advanceResolvedRotators(withOutcome, updated.id, now), now))
        pushToWatch()
    }
}
