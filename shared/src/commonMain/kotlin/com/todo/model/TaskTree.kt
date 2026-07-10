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

    private val URGENCY_COMPARATOR: Comparator<TodoItem> =
        compareBy<TodoItem> { it.nextDueAt ?: Long.MAX_VALUE }.thenByDescending { it.effectiveRarity.weight }

    fun sortedByUrgency(items: List<TodoItem>): List<TodoItem> = items.sortedWith(URGENCY_COMPARATOR)

    fun actionableLeafTasks(items: List<TodoItem>): List<TodoItem> {
        val active = items.filter { !it.deleted }
        val childIds = active.groupBy { it.parentId }
        return sortedByUrgency(
            active.filter { it.kind == NodeKind.TASK && childIds[it.id].isNullOrEmpty() && it.id != DAY_ROOT_ID },
        )
    }

    /**
     * Task-folders (a TASK with children) only ever expose the single most-urgent leaf beneath
     * them; plain FOLDERs pass every child's resolution through independently. Recomputed fresh
     * each call, never a persisted/rotating index.
     */
    fun currentRepresentativeLeaves(items: List<TodoItem>): List<TodoItem> {
        val active = items.filter { !it.deleted }
        val children = active.groupBy { it.parentId }

        lateinit var singleRepresentative: (TodoItem) -> TodoItem?

        // Walks a set of siblings, treating each independently (not as alternatives of one slot):
        // leaves pass through, task-folders collapse to their single representative, plain
        // folders recurse into their own children the same way.
        fun collectRepresentatives(nodes: List<TodoItem>): List<TodoItem> = nodes.flatMap { child ->
            val childKids = children[child.id].orEmpty()
            when {
                childKids.isEmpty() -> if (child.kind == NodeKind.TASK) listOf(child) else emptyList()
                child.kind == NodeKind.FOLDER -> collectRepresentatives(childKids)
                else -> listOfNotNull(singleRepresentative(child))
            }
        }

        // Resolves a task-folder (TASK with children) to the single most-urgent leaf beneath it.
        singleRepresentative = fun(item: TodoItem): TodoItem? {
            val kids = children[item.id].orEmpty()
            if (kids.isEmpty()) return if (item.kind == NodeKind.TASK) item else null
            return sortedByUrgency(collectRepresentatives(kids)).firstOrNull()
        }

        val root = active.firstOrNull { it.id == DAY_ROOT_ID } ?: return emptyList()
        return sortedByUrgency(collectRepresentatives(children[root.id].orEmpty()).distinctBy { it.id })
    }

    data class RepresentativePath(val leaf: TodoItem, val pathIds: Set<String>)

    /** Same resolution as [currentRepresentativeLeaves], but for one task-folder, keeping the ancestor chain. */
    fun currentRepresentativePath(items: List<TodoItem>, taskFolderId: String): RepresentativePath? {
        val active = items.filter { !it.deleted }
        val children = active.groupBy { it.parentId }
        val byId = active.associateBy { it.id }

        fun resolveWithPath(item: TodoItem): List<TodoItem>? {
            val kids = children[item.id].orEmpty()
            if (kids.isEmpty()) return if (item.kind == NodeKind.TASK) listOf(item) else null
            val childPaths = kids.mapNotNull { resolveWithPath(it) }
            val best = childPaths.minWithOrNull(compareBy<List<TodoItem>> { it.last().nextDueAt ?: Long.MAX_VALUE }
                .thenByDescending { it.last().effectiveRarity.weight }) ?: return null
            return listOf(item) + best
        }

        val start = byId[taskFolderId] ?: return null
        val path = resolveWithPath(start) ?: return null
        return RepresentativePath(leaf = path.last(), pathIds = path.map { it.id }.toSet())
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
