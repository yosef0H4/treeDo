package com.todo.sync

import com.todo.model.RecurringTaskScheduler
import com.todo.model.TodoItem
import com.todo.repository.TodoRepository
import com.todo.wear.WatchCommandSender
import kotlin.time.Clock

class WatchDataReceiver(private val repo: TodoRepository) {
    suspend fun applyItems(items: List<TodoItem>) {
        items.forEach { repo.upsert(it) }
    }
}

class WatchActionHandler(
    private val repo: TodoRepository,
    private val commandSender: WatchCommandSender,
) {
    suspend fun markSuccess(item: TodoItem) {
        advanceLocally(item)
        commandSender.sendSuccess(item.id)
    }

    suspend fun markFail(item: TodoItem) {
        advanceLocally(item)
        commandSender.sendFail(item.id)
    }

    private suspend fun advanceLocally(item: TodoItem) {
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
    }
}
