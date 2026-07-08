package com.todo

import com.todo.wear.WatchCommandSender

class FakeWatchCommandSender : WatchCommandSender {
    val sentToggles = mutableListOf<String>()
    override suspend fun sendToggle(itemId: String) {
        sentToggles.add(itemId)
    }
}
