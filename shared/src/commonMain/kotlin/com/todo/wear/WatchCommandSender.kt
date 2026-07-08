package com.todo.wear

interface WatchCommandSender {
    suspend fun sendSuccess(itemId: String)
    suspend fun sendFail(itemId: String)
}

object NoOpWatchCommandSender : WatchCommandSender {
    override suspend fun sendSuccess(itemId: String) = Unit
    override suspend fun sendFail(itemId: String) = Unit
}
