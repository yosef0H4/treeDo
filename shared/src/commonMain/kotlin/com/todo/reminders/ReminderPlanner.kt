package com.todo.reminders

import com.todo.model.NodeKind
import com.todo.model.TodoItem

enum class ReminderKind { ADVANCE, DEADLINE }

data class ReminderEvent(
    val key: String,
    val taskId: String,
    val dueAt: Long,
    val triggerAt: Long,
    val kind: ReminderKind,
    val minutesBefore: Int? = null,
)

/** Pure planning keeps each platform scheduler aligned without making reminders server-backed. */
object ReminderPlanner {
    fun events(items: List<TodoItem>, now: Long): List<ReminderEvent> = items
        .asSequence()
        .filter { !it.deleted && it.kind == NodeKind.TASK && it.nextDueAt != null }
        .flatMap { item ->
            val dueAt = item.nextDueAt ?: return@flatMap emptySequence()
            val advance = item.effectiveReminderOffsetsMinutes.asSequence().mapNotNull { minutes ->
                val triggerAt = dueAt - minutes * 60_000L
                // Equality is due now, not stale. Use a strict past comparison for time.
                if (triggerAt < now) null else ReminderEvent(
                    key = "${item.id}:$dueAt:before:$minutes",
                    taskId = item.id,
                    dueAt = dueAt,
                    triggerAt = triggerAt,
                    kind = ReminderKind.ADVANCE,
                    minutesBefore = minutes,
                )
            }
            val deadline = sequenceOf(ReminderEvent(
                key = "${item.id}:$dueAt:deadline",
                taskId = item.id,
                dueAt = dueAt,
                triggerAt = dueAt,
                kind = ReminderKind.DEADLINE,
            )).filter { it.triggerAt >= now }
            advance + deadline
        }
        .sortedBy { it.triggerAt }
        .toList()
}

interface ReminderScheduler {
    suspend fun reconcile(items: List<TodoItem>, now: Long)
    suspend fun requestPermissionsOnLaunch()
}

object NoOpReminderScheduler : ReminderScheduler {
    override suspend fun reconcile(items: List<TodoItem>, now: Long) = Unit
    override suspend fun requestPermissionsOnLaunch() = Unit
}
