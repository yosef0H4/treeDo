package com.todo.server

import kotlin.test.Test
import kotlin.test.assertEquals

class SyncTest {
    @Test
    fun modelCarriesRecurringFields() {
        val item = TodoItem(id = "1", title = "Task", scheduledTimeMinutes = 420, nextDueAt = 1000, createdAt = 1, updatedAt = 1)
        assertEquals(420, item.scheduledTimeMinutes)
        assertEquals(1000L, item.nextDueAt)
    }
}
