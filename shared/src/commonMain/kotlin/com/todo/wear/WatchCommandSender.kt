package com.todo.wear

/**
 * Abstraction over MessageClient, used by the watch to send commands back to the phone.
 * Watch implements this with the real MessageClient. Tests use a fake.
 */
interface WatchCommandSender {
    suspend fun sendToggle(itemId: String)
}

object NoOpWatchCommandSender : WatchCommandSender {
    override suspend fun sendToggle(itemId: String) = Unit
}
