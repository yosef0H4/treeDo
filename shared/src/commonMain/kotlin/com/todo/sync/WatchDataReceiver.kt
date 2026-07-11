package com.todo.sync

import com.todo.model.RecurringTaskScheduler
import com.todo.model.RankingSystem
import com.todo.model.TaskTree
import com.todo.model.TodoItem
import com.todo.repository.TodoStore
import com.todo.wear.WatchCommandSender
import kotlin.time.Clock

class WatchDataReceiver(private val repo: TodoStore) {
    suspend fun applyItems(items: List<TodoItem>) {
        repo.replaceAll(TaskTree.ensureDayRoot(items))
    }
}

class WatchActionHandler(
    private val repo: TodoStore,
    private val commandSender: WatchCommandSender,
) {
    suspend fun markSuccess(item: TodoItem) {
        advanceLocally(item, RankingSystem.OutcomeType.SUCCESS)
        commandSender.sendSuccess(item.id)
    }

    suspend fun markSkip(item: TodoItem) {
        advanceLocally(item, RankingSystem.OutcomeType.MANUAL_SKIP)
        commandSender.sendFail(item.id)
    }

    private suspend fun advanceLocally(item: TodoItem, outcomeType: RankingSystem.OutcomeType) {
        val now = Clock.System.now().toEpochMilliseconds()
        val allItems = TaskTree.ensureDayRoot(repo.getAllItems(), now)
        val current = allItems.firstOrNull { it.id == item.id } ?: return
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
    }
}
