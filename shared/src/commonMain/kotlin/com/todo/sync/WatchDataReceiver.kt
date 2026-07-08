package com.todo.sync

import com.todo.model.TodoItem
import com.todo.repository.TodoRepository
import com.todo.wear.WatchCommandSender
import kotlinx.datetime.Clock

/**
 * Applied on the watch when the phone pushes an updated item list via DataClient.
 * Pure Kotlin — fully testable without Android or GMS.
 */
class WatchDataReceiver(private val repo: TodoRepository) {
    suspend fun applyItems(items: List<TodoItem>) {
        items.forEach { repo.upsert(it) }
    }
}

/**
 * Handles user actions on the watch (toggle done).
 * Updates local DB immediately for snappy UI, then sends command to phone.
 */
class WatchActionHandler(
    private val repo: TodoRepository,
    private val commandSender: WatchCommandSender,
) {
    suspend fun toggleDone(item: TodoItem) {
        repo.upsert(
            item.copy(
                done = !item.done,
                updatedAt = Clock.System.now().toEpochMilliseconds(),
            )
        )
        commandSender.sendToggle(item.id)
    }
}
