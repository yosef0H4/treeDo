package com.todo.server

import kotlin.test.Test
import kotlin.test.assertEquals

class SyncTest {
    @Test
    fun modelCarriesRecurringFields() {
        val item = TodoItem(
            id = "1",
            parentId = "day-root",
            title = "Task",
            kind = NodeKind.TASK,
            explicitScheduledTimeMinutes = 420,
            effectiveScheduledTimeMinutes = 420,
            nextDueAt = 1000,
            explicitRarity = TaskRarity.RARE,
            effectiveRarity = TaskRarity.RARE,
            createdAt = 1,
            updatedAt = 1,
        )
        assertEquals(420, item.effectiveScheduledTimeMinutes)
        assertEquals(1000L, item.nextDueAt)
    }
}
