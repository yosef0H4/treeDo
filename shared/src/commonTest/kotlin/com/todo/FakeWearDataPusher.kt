package com.todo

import com.todo.model.TodoItem
import com.todo.wear.WearDataPusher

class FakeWearDataPusher : WearDataPusher {
    val pushes = mutableListOf<List<TodoItem>>()
    override suspend fun pushItems(items: List<TodoItem>) {
        pushes.add(items.toList())
    }
}
