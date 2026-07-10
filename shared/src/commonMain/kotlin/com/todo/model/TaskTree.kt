package com.todo.model

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

data class TreeNodeRow(
    val item: TodoItem,
    val depth: Int,
    val isLeafTask: Boolean,
    val canExpand: Boolean,
)

object TaskTree {
    fun ensureDayRoot(items: List<TodoItem>, now: Long = Clock.System.now().toEpochMilliseconds()): List<TodoItem> {
        if (items.any { it.id == DAY_ROOT_ID }) return items
        val root = TodoItem(
            id = DAY_ROOT_ID,
            parentId = null,
            title = DAY_ROOT_TITLE,
            icon = DAY_ROOT_ICON,
            kind = NodeKind.FOLDER,
            explicitScheduledTimeMinutes = 7 * 60,
            effectiveScheduledTimeMinutes = 7 * 60,
            nextDueAt = null,
            explicitRarity = TaskRarity.RARE,
            effectiveRarity = TaskRarity.RARE,
            isExpanded = true,
            createdAt = now,
            updatedAt = now,
        )
        val reparented = items.map {
            if (it.id == DAY_ROOT_ID) it else it.copy(parentId = it.parentId ?: DAY_ROOT_ID)
        }
        return recompute(listOf(root) + reparented, now)
    }

    fun recompute(items: List<TodoItem>, now: Long = Clock.System.now().toEpochMilliseconds()): List<TodoItem> {
        val active = items.filter { !it.deleted }
        val byId = active.associateBy { it.id }
        val children = active.groupBy { it.parentId }
        val result = mutableListOf<TodoItem>()

        fun walk(item: TodoItem, inheritedTime: Int, inheritedRarity: TaskRarity) {
            val effectiveTime = item.explicitScheduledTimeMinutes ?: inheritedTime
            val effectiveRarity = item.explicitRarity ?: inheritedRarity
            val childList = children[item.id].orEmpty().sortedWith(nodeSort())
            val nextDueAt = if (item.kind == NodeKind.TASK && childList.isEmpty()) {
                val currentDue = item.nextDueAt ?: RecurringTaskScheduler.nextDueAt(effectiveTime, now)
                if (currentDue <= now) {
                    var rolled = currentDue
                    while (rolled <= now) {
                        rolled = RecurringTaskScheduler.advanceToNextDay(effectiveTime, rolled)
                    }
                    rolled
                } else {
                    currentDue
                }
            } else {
                null
            }
            result += item.copy(
                effectiveScheduledTimeMinutes = effectiveTime,
                effectiveRarity = effectiveRarity,
                nextDueAt = nextDueAt,
            )
            childList.forEach { walk(it, effectiveTime, effectiveRarity) }
        }

        val root = byId[DAY_ROOT_ID] ?: return items
        walk(
            root.copy(
                explicitScheduledTimeMinutes = root.explicitScheduledTimeMinutes ?: 7 * 60,
                explicitRarity = root.explicitRarity ?: TaskRarity.RARE,
            ),
            root.explicitScheduledTimeMinutes ?: 7 * 60,
            root.explicitRarity ?: TaskRarity.RARE,
        )
        val deleted = items.filter { it.deleted }
        return result + deleted
    }

    fun visibleEditorRows(items: List<TodoItem>): List<TreeNodeRow> {
        val active = items.filter { !it.deleted }
        val byParent = active.groupBy { it.parentId }
        val rows = mutableListOf<TreeNodeRow>()

        fun walk(parentId: String?, depth: Int) {
            byParent[parentId].orEmpty().sortedWith(nodeSort()).forEach { item ->
                val children = byParent[item.id].orEmpty()
                val isLeafTask = item.kind == NodeKind.TASK && children.isEmpty()
                if (item.isExpanded) {
                    walk(item.id, depth + 1)
                }
                rows += TreeNodeRow(item = item, depth = depth, isLeafTask = isLeafTask, canExpand = children.isNotEmpty())
            }
        }

        walk(null, 0)
        return rows
    }

    fun actionableLeafTasks(items: List<TodoItem>): List<TodoItem> {
        val active = items.filter { !it.deleted }
        val childIds = active.groupBy { it.parentId }
        return active.filter { it.kind == NodeKind.TASK && childIds[it.id].isNullOrEmpty() && it.id != DAY_ROOT_ID }
            .sortedBy { it.nextDueAt ?: Long.MAX_VALUE }
    }

    fun hasActionableLeafDescendant(items: List<TodoItem>, rootId: String): Boolean {
        val active = items.filter { !it.deleted }
        val children = active.groupBy { it.parentId }

        fun containsLeaf(parentId: String): Boolean = children[parentId].orEmpty().any { child ->
            val childHasChildren = !children[child.id].isNullOrEmpty()
            (child.kind == NodeKind.TASK && !childHasChildren) || (childHasChildren && containsLeaf(child.id))
        }

        return containsLeaf(rootId)
    }

    fun subtreeIds(items: List<TodoItem>, rootId: String): Set<String> {
        val children = items.filter { !it.deleted }.groupBy { it.parentId }
        val ids = mutableSetOf<String>()

        fun walk(id: String) {
            ids += id
            children[id].orEmpty().forEach { walk(it.id) }
        }

        walk(rootId)
        return ids
    }

    fun pathToRoot(items: List<TodoItem>, id: String): List<TodoItem> {
        val byId = items.associateBy { it.id }
        val path = mutableListOf<TodoItem>()
        var current = byId[id]
        while (current != null) {
            path += current
            current = current.parentId?.let(byId::get)
        }
        return path.reversed()
    }

    fun nodeSort(): Comparator<TodoItem> = compareBy<TodoItem>({ it.effectiveScheduledTimeMinutes }, { it.title.lowercase() })
}
