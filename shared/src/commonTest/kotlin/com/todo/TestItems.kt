package com.todo

import com.todo.model.DAY_ROOT_ID
import com.todo.model.NodeKind
import com.todo.model.TaskRarity
import com.todo.model.TodoItem

internal fun testTask(
    id: String,
    title: String = id,
    parentId: String = DAY_ROOT_ID,
    time: Int = 60,
    dueAt: Long = 1_000,
    rarity: TaskRarity = TaskRarity.RARE,
    updatedAt: Long = 1,
): TodoItem = TodoItem(
    id = id,
    parentId = parentId,
    title = title,
    icon = "📌",
    kind = NodeKind.TASK,
    explicitScheduledTimeMinutes = time,
    effectiveScheduledTimeMinutes = time,
    nextDueAt = dueAt,
    explicitRarity = rarity,
    effectiveRarity = rarity,
    createdAt = 1,
    updatedAt = updatedAt,
)
