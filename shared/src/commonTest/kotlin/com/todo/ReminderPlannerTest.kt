package com.todo

import com.todo.model.NodeKind
import com.todo.model.TaskReminders
import com.todo.model.TaskRarity
import com.todo.model.TaskTree
import com.todo.model.TodoItem
import com.todo.reminders.ReminderKind
import com.todo.reminders.ReminderPlanner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReminderPlannerTest {
    @Test fun rootDefaultsAndInheritanceUseCadenceValues() {
        val tree = TaskTree.ensureRoots(emptyList(), now = 0)
        assertEquals(listOf(15), tree.first { it.id == "day-root" }.effectiveReminderOffsetsMinutes)
        assertEquals(listOf(1_440), tree.first { it.id == "week-root" }.effectiveReminderOffsetsMinutes)
        assertEquals(listOf(10_080), tree.first { it.id == "month-root" }.effectiveReminderOffsetsMinutes)
    }

    @Test fun plannerIncludesFutureAdvanceAndMandatoryDeadlineOnly() {
        val item = TodoItem(
            id = "task", parentId = "day-root", title = "Read", icon = "📌", kind = NodeKind.TASK,
            explicitScheduledTimeMinutes = null, effectiveScheduledTimeMinutes = 60, nextDueAt = 3_600_000,
            explicitRarity = null, effectiveRarity = TaskRarity.RARE,
            effectiveReminderOffsetsMinutes = listOf(30, 10),
        )
        val events = ReminderPlanner.events(listOf(item), now = 0)
        assertEquals(3, events.size)
        assertEquals(ReminderKind.ADVANCE, events.first().kind)
        assertEquals(ReminderKind.DEADLINE, events.last().kind)
    }

    @Test fun staleAdvanceAlertsAreDiscardedButDeadlineRemains() {
        val item = TodoItem(
            id = "task", parentId = "day-root", title = "Read", icon = "📌", kind = NodeKind.TASK,
            explicitScheduledTimeMinutes = null, effectiveScheduledTimeMinutes = 60, nextDueAt = 3_600_000,
            explicitRarity = null, effectiveRarity = TaskRarity.RARE,
            effectiveReminderOffsetsMinutes = listOf(60, 10),
        )
        val events = ReminderPlanner.events(listOf(item), now = 3_100_000)
        assertEquals(listOf(ReminderKind.DEADLINE), events.map { it.kind })
    }

    @Test fun reminderAtTheExactBoundaryIsStillDue() {
        val item = TodoItem(
            id = "task", parentId = "day-root", title = "Read", icon = "📌", kind = NodeKind.TASK,
            explicitScheduledTimeMinutes = null, effectiveScheduledTimeMinutes = 60, nextDueAt = 3_600_000,
            explicitRarity = null, effectiveRarity = TaskRarity.RARE,
            effectiveReminderOffsetsMinutes = listOf(10),
        )
        val events = ReminderPlanner.events(listOf(item), now = 3_000_000)
        assertEquals(listOf(ReminderKind.ADVANCE, ReminderKind.DEADLINE), events.map { it.kind })
    }

    @Test fun periodParsingNormalizesAndRejectsInvalidValues() {
        assertEquals(1_440, TaskReminders.parse("1d"))
        assertEquals(listOf(1_440, 60, 10), TaskReminders.normalize(listOf(10, 60, 1_440, 60)))
        assertTrue(TaskReminders.parse("0m") == null)
        assertTrue(TaskReminders.parse("tomorrow") == null)
    }
}
