package com.todo.wear

import com.todo.model.TodoItem

/**
 * Abstraction over the Wearable Data Layer's DataClient.
 * Phone implements this to push the current item list to the watch.
 * Desktop/test use a no-op or fake.
 */
interface WearDataPusher {
    suspend fun pushItems(items: List<TodoItem>)
}

object NoOpWearDataPusher : WearDataPusher {
    override suspend fun pushItems(items: List<TodoItem>) = Unit
}
