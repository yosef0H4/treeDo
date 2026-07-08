package com.todo

import com.todo.wear.WatchCommandSender

class FakeWatchCommandSender : WatchCommandSender {
    val successes = mutableListOf<String>()
    val failures = mutableListOf<String>()

    override suspend fun sendSuccess(itemId: String) {
        successes.add(itemId)
    }

    override suspend fun sendFail(itemId: String) {
        failures.add(itemId)
    }
}
