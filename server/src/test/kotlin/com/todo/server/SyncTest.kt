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

    @Test
    fun modelCarriesRotationState() {
        val item = TodoItem(
            id = "rotation",
            parentId = "day-root",
            title = "Workout",
            kind = NodeKind.ROTATING_FOLDER,
            explicitScheduledTimeMinutes = null,
            effectiveScheduledTimeMinutes = 420,
            nextDueAt = 2_000,
            explicitRarity = null,
            effectiveRarity = TaskRarity.EPIC,
            sortPosition = 2,
            rotationCurrentChildId = "leg-day",
            rotationCycleStartedAt = 1_000,
            rotationAvailableAt = 2_000,
            lastOutcomeAt = 1_500,
            lastRotationCompletedAt = 1_600,
            createdAt = 1,
            updatedAt = 2,
        )

        assertEquals(NodeKind.ROTATING_FOLDER, item.kind)
        assertEquals(2L, item.sortPosition)
        assertEquals("leg-day", item.rotationCurrentChildId)
        assertEquals(1_000L, item.rotationCycleStartedAt)
        assertEquals(2_000L, item.rotationAvailableAt)
        assertEquals(1_500L, item.lastOutcomeAt)
        assertEquals(1_600L, item.lastRotationCompletedAt)
    }
}
