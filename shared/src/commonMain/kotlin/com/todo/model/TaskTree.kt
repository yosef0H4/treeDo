package com.todo.model

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

data class TreeNodeRow(
    val item: TodoItem,
    val depth: Int,
    val isLeafTask: Boolean,
    val canExpand: Boolean,
    val hasChildren: Boolean = false,
)

object TaskTree {
    fun normalizedTitle(title: String): String = title.trim().lowercase()

    fun titleValidationError(title: String): String? {
        val trimmed = title.trim()
        return when {
            trimmed.isEmpty() -> "Name is required"
            trimmed == "." || trimmed == ".." -> "Name cannot be . or .."
            trimmed.any { it == '/' || it == '\\' } -> "Name cannot contain / or \\"
            trimmed.any(Char::isISOControl) -> "Name cannot contain control characters"
            else -> null
        }
    }

    fun isValidTitle(title: String): Boolean = titleValidationError(title) == null

    fun hasSiblingTitle(items: List<TodoItem>, parentId: String?, title: String, excludingId: String? = null): Boolean =
        items.any { item -> !item.deleted && item.parentId == parentId && item.id != excludingId && normalizedTitle(item.title) == normalizedTitle(title) }

    fun editorLocationPath(items: List<TodoItem>, focusedId: String?): String {
        if (focusedId == null) return "./"
        val nodes = pathToRoot(items, focusedId)
        val names = nodes.mapNotNull { node ->
            when (node.id) {
                MONTH_ROOT_ID -> "monthly"
                WEEK_ROOT_ID -> "weekly"
                DAY_ROOT_ID -> "daily"
                else -> node.title.takeIf { it.isNotBlank() }
            }
        }
        return "./${names.joinToString("/")}/"
    }

    fun resolveEditorPath(items: List<TodoItem>, rawPath: String): String? {
        val cleaned = rawPath.trim().removePrefix("./").trim('/')
        if (cleaned.isEmpty()) return null
        val segments = cleaned.split('/').filter(String::isNotBlank)
        val rootId = when (segments.first().lowercase()) {
            "monthly", "month" -> MONTH_ROOT_ID
            "weekly", "week" -> WEEK_ROOT_ID
            "daily", "day" -> DAY_ROOT_ID
            else -> return null
        }
        var current = items.firstOrNull { it.id == rootId && !it.deleted } ?: return null
        segments.drop(1).forEach { segment ->
            current = items.singleOrNull { !it.deleted && it.parentId == current.id && normalizedTitle(it.title) == normalizedTitle(segment) } ?: return null
            if (current.kind == NodeKind.TASK && segment != segments.last()) return null
        }
        return current.id.takeIf { current.kind != NodeKind.TASK }
    }
    /** Indexed, cycle-safe view of the task tree used by display, scoring, and mutations. */
    class ResolvedTaskTree internal constructor(items: List<TodoItem>) {
        val activeItems = items.filterNot { it.deleted }
        val byId = activeItems.associateBy { it.id }
        val childrenByParent = activeItems.groupBy { it.parentId }
            .mapValues { (_, children) -> children.sortedWith(timelineSort()) }
        private val requiredCache = mutableMapOf<Triple<String, Long, Boolean>, List<TodoItem>>()
        private val pathCache = mutableMapOf<Pair<String, Long>, RepresentativePath?>()

        fun children(id: String): List<TodoItem> = childrenByParent[id].orEmpty()

        /**
         * Rotation slots are the only siblings with an explicit user order. All other tree
         * traversal stays on the deadline-driven timeline.
         */
        fun rotationChildren(rotator: TodoItem): List<TodoItem> =
            childrenByParent[rotator.id].orEmpty().sortedWith(rotationSlotSort())

        fun selectedChild(rotator: TodoItem): TodoItem? {
            val children = rotationChildren(rotator)
            return children.firstOrNull { it.id == rotator.rotationCurrentChildId } ?: children.firstOrNull()
        }

        fun isRotationAvailable(rotator: TodoItem, now: Long): Boolean =
            (rotator.rotationAvailableAt ?: Long.MIN_VALUE) <= now

        /** Rarity contributed by a node when its branch participates in the daily pool. */
        fun scoringRarity(node: TodoItem, now: Long): TaskRarity = scoringRarity(node, now, emptySet())

        private fun scoringRarity(node: TodoItem, now: Long, visiting: Set<String>): TaskRarity = when {
            node.id in visiting -> node.effectiveRarity
            node.kind != NodeKind.ROTATING_FOLDER -> node.effectiveRarity
            else -> selectedChild(node)?.let { selected ->
                val selectedKids = children(selected.id)
                when {
                    selected.kind == NodeKind.ROTATING_FOLDER -> scoringRarity(selected, now, visiting + node.id)
                    selected.kind == NodeKind.FOLDER -> requiredLeavesCached(selected, now, true)
                        .firstOrNull()?.effectiveRarity ?: selected.effectiveRarity
                    selected.kind == NodeKind.TASK_FOLDER -> selected.effectiveRarity
                    else -> selected.effectiveRarity
                }
            } ?: node.effectiveRarity
        }

        /** Leaves which actually belong to this node's current unit. */
        fun requiredLeaves(node: TodoItem, now: Long = Clock.System.now().toEpochMilliseconds()): List<TodoItem> =
            requiredLeavesCached(node, now, selectedFromRotation = false)

        private fun requiredLeavesCached(node: TodoItem, now: Long, selectedFromRotation: Boolean): List<TodoItem> =
            requiredCache.getOrPut(Triple(node.id, now, selectedFromRotation)) {
                requiredLeaves(node, now, mutableSetOf(), selectedFromRotation)
            }

        private fun requiredLeaves(
            node: TodoItem,
            now: Long,
            visiting: MutableSet<String>,
            selectedFromRotation: Boolean,
        ): List<TodoItem> {
            if (!visiting.add(node.id)) return emptyList()
            if (node.kind == NodeKind.TASK) {
                visiting.remove(node.id)
                return if (node.id == DAY_ROOT_ID) emptyList() else listOf(node)
            }
            val kids = children(node.id)
            val result = when {
                kids.isEmpty() -> if (node.kind == NodeKind.TASK && node.id != DAY_ROOT_ID) listOf(node) else emptyList()
                node.kind == NodeKind.ROTATING_FOLDER -> {
                    if (!isRotationAvailable(node, now)) emptyList()
                    else selectedChild(node)?.let { requiredLeaves(it, now, visiting, true) }.orEmpty()
                }
                // A plain folder chosen as one rotation slot means its first ordered actionable leaf.
                node.kind == NodeKind.FOLDER && selectedFromRotation -> kids.asSequence()
                    .map { requiredLeaves(it, now, visiting, true) }
                    .firstOrNull { it.isNotEmpty() }
                    ?.take(1).orEmpty()
                else -> kids.flatMap { requiredLeaves(it, now, visiting, false) }
            }
            visiting.remove(node.id)
            return result.distinctBy { it.id }
        }

        fun isResolved(node: TodoItem, now: Long = Clock.System.now().toEpochMilliseconds()): Boolean {
            if (node.kind == NodeKind.ROTATING_FOLDER &&
                node.lastRotationCompletedAt != null &&
                node.rotationAvailableAt != null &&
                now < node.rotationAvailableAt
            ) return true
            if (node.kind == NodeKind.ROTATING_FOLDER) {
                val selected = selectedChild(node) ?: return false
                if (selected.kind == NodeKind.ROTATING_FOLDER && isResolved(selected, now)) return true
            }
            val leaves = requiredLeaves(node, now)
            if (leaves.isEmpty()) return false
            return if (node.kind == NodeKind.ROTATING_FOLDER) {
                val cycleStart = node.rotationCycleStartedAt ?: node.createdAt
                leaves.all { leaf -> leaf.lastOutcomeAt?.let { it >= cycleStart } == true }
            } else {
                val zone = TimeZone.currentSystemDefault()
                val today = Instant.fromEpochMilliseconds(now).toLocalDateTime(zone).date
                leaves.all { leaf ->
                    val nextDate = leaf.nextDueAt?.let { Instant.fromEpochMilliseconds(it).toLocalDateTime(zone).date }
                    leaf.lastOutcomeAt != null && nextDate != null && nextDate > today
                }
            }
        }

        fun representativePath(start: TodoItem, now: Long = Clock.System.now().toEpochMilliseconds()): RepresentativePath? {
            val key = start.id to now
            if (pathCache.containsKey(key)) return pathCache[key]
            fun resolve(node: TodoItem, path: List<TodoItem>, visiting: Set<String>, selected: Boolean): List<TodoItem>? {
                if (node.id in visiting) return null
                if (node.kind == NodeKind.TASK) return path + node
                val kids = children(node.id)
                if (kids.isEmpty()) return null
                val nextVisiting = visiting + node.id
                if (node.kind == NodeKind.ROTATING_FOLDER) {
                    val child = selectedChild(node) ?: return null
                    return resolve(child, path + node, nextVisiting, true)
                }
                if (node.kind == NodeKind.FOLDER && selected) {
                    return kids.asSequence().mapNotNull { resolve(it, path + node, nextVisiting, true) }.firstOrNull()
                }
                val paths = kids.mapNotNull { resolve(it, path + node, nextVisiting, false) }
                return paths.minWithOrNull(compareBy<List<TodoItem>> { it.last().nextDueAt ?: Long.MAX_VALUE }
                    .thenByDescending { it.last().effectiveRarity.weight })
            }
            val path = resolve(start, emptyList(), emptySet(), false) ?: return null
            return RepresentativePath(path.last(), path.map { it.id }.toSet()).also { pathCache[key] = it }
        }

        fun representativeLeaves(rootId: String? = null, now: Long = Clock.System.now().toEpochMilliseconds()): List<TodoItem> {
            fun collect(node: TodoItem): List<TodoItem> {
                if (node.kind == NodeKind.TASK) return listOf(node)
                val kids = children(node.id)
                return when {
                    kids.isEmpty() -> emptyList()
                    node.kind == NodeKind.ROTATING_FOLDER -> representativePath(node, now)?.let { listOf(it.leaf) }.orEmpty()
                    node.kind == NodeKind.FOLDER -> kids.flatMap(::collect)
                    else -> representativePath(node, now)?.let { listOf(it.leaf) }.orEmpty()
                }
            }
            val roots = (rootId?.let { listOfNotNull(byId[it]) } ?: ROOT_IDS_IN_EDITOR_ORDER.mapNotNull(byId::get))
            return sortedByUrgency(roots.flatMap { root -> children(root.id).flatMap(::collect) }.distinctBy { it.id })
        }

        fun representativeLeaves(now: Long): List<TodoItem> = representativeLeaves(rootId = null, now = now)

        /**
         * Leaves eligible for timeout handling. Normal task-folders retain their one timeline
         * representative, while a selected rotating task-folder exposes every required leaf in
         * its active workout so one refresh can resolve the entire overdue unit.
         */
        fun timeoutEligibleLeaves(rootId: String? = null, now: Long = Clock.System.now().toEpochMilliseconds()): List<TodoItem> {
            fun collect(node: TodoItem): List<TodoItem> {
                if (node.kind == NodeKind.TASK) return listOf(node)
                val kids = children(node.id)
                return when {
                    kids.isEmpty() -> emptyList()
                    node.kind == NodeKind.ROTATING_FOLDER -> requiredLeaves(node, now)
                    node.kind == NodeKind.FOLDER -> kids.flatMap(::collect)
                    else -> representativePath(node, now)?.let { listOf(it.leaf) }.orEmpty()
                }
            }
            val roots = (rootId?.let { listOfNotNull(byId[it]) } ?: ROOT_IDS_IN_EDITOR_ORDER.mapNotNull(byId::get))
            return sortedByUrgency(roots.flatMap(::collect).distinctBy { it.id })
        }

        fun timeoutEligibleLeaves(now: Long): List<TodoItem> = timeoutEligibleLeaves(rootId = null, now = now)

        fun rootIdFor(itemId: String): String? {
            var current = byId[itemId]
            while (current != null && current.id !in ROOT_IDS_IN_EDITOR_ORDER) current = current.parentId?.let(byId::get)
            return current?.id
        }

        fun hasActionableLeafDescendant(rootId: String): Boolean =
            children(rootId).any { child -> child.kind == NodeKind.TASK || hasActionableLeafDescendant(child.id) }
    }

    fun resolve(items: List<TodoItem>): ResolvedTaskTree = ResolvedTaskTree(items)

    fun rootIdFor(items: List<TodoItem>, itemId: String): String? {
        val byId = items.filterNot { it.deleted }.associateBy { it.id }
        var current = byId[itemId]
        while (current != null && current.id !in ROOT_IDS_IN_EDITOR_ORDER) current = current.parentId?.let(byId::get)
        return current?.id
    }
    fun ensureRoots(items: List<TodoItem>, now: Long = Clock.System.now().toEpochMilliseconds()): List<TodoItem> {
        fun root(id: String, title: String, icon: String, day: Int?, vanished: Boolean, deadlineMinutes: Int) = TodoItem(
            id = id, parentId = null, title = title, icon = icon, kind = NodeKind.TASK_FOLDER,
            explicitScheduledTimeMinutes = deadlineMinutes, effectiveScheduledTimeMinutes = deadlineMinutes,
            explicitScheduledDay = day, effectiveScheduledDay = day, nextDueAt = null,
            explicitReminderOffsetsMinutes = TaskReminders.defaults(rootCadence(id)),
            effectiveReminderOffsetsMinutes = TaskReminders.defaults(rootCadence(id)),
            explicitRarity = TaskRarity.RARE, effectiveRarity = TaskRarity.RARE,
            explicitVanished = vanished, effectiveVanished = vanished, isExpanded = true, createdAt = now, updatedAt = now,
        )
        val defaults = listOf(
            root(MONTH_ROOT_ID, MONTH_ROOT_TITLE, MONTH_ROOT_ICON, 1, true, DEFAULT_RECURRING_DEADLINE_MINUTES),
            root(WEEK_ROOT_ID, WEEK_ROOT_TITLE, WEEK_ROOT_ICON, 1, true, DEFAULT_RECURRING_DEADLINE_MINUTES),
            root(DAY_ROOT_ID, DAY_ROOT_TITLE, DAY_ROOT_ICON, null, false, DEFAULT_DAILY_DEADLINE_MINUTES),
        )
        val existing = items.associateBy { it.id }
        val roots = defaults.map { default -> existing[default.id]?.copy(parentId = null, title = default.title) ?: default }
        val reparented = items.filterNot { it.id in ROOT_IDS_IN_EDITOR_ORDER }.map { item ->
            if (item.parentId == null) item.copy(parentId = DAY_ROOT_ID) else item
        }
        return recompute(roots + reparented, now)
    }

    fun ensureDayRoot(items: List<TodoItem>, now: Long = Clock.System.now().toEpochMilliseconds()): List<TodoItem> = ensureRoots(items, now)

    fun recompute(items: List<TodoItem>, now: Long = Clock.System.now().toEpochMilliseconds()): List<TodoItem> {
        val active = items.filter { !it.deleted }
        val byId = active.associateBy { it.id }
        val children = active.groupBy { it.parentId }
        val result = mutableListOf<TodoItem>()

        fun walk(item: TodoItem, inheritedTime: Int, inheritedDay: Int?, inheritedRarity: TaskRarity, inheritedVanished: Boolean, inheritedReminders: List<Int>, cadence: RootCadence) {
            val effectiveTime = item.explicitScheduledTimeMinutes ?: inheritedTime
            val effectiveDay = item.explicitScheduledDay ?: inheritedDay
            val effectiveRarity = item.explicitRarity ?: inheritedRarity
            val effectiveVanished = item.explicitVanished ?: inheritedVanished
            val effectiveReminders = TaskReminders.normalize(item.explicitReminderOffsetsMinutes ?: inheritedReminders)
            val childList = children[item.id].orEmpty().sortedWith(timelineSort())
            val nextDueAt = if (item.kind == NodeKind.TASK) {
                val currentDue = item.nextDueAt ?: RecurringTaskScheduler.nextDueAt(cadence, effectiveDay, effectiveTime, now)
                if (currentDue <= now) {
                    var rolled = currentDue
                    while (rolled <= now) {
                        rolled = RecurringTaskScheduler.advance(cadence, effectiveDay, effectiveTime, rolled)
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
                effectiveScheduledDay = effectiveDay,
                effectiveRarity = effectiveRarity,
                effectiveVanished = effectiveVanished,
                effectiveReminderOffsetsMinutes = effectiveReminders,
                nextDueAt = nextDueAt,
            )
            childList.forEach { walk(it, effectiveTime, effectiveDay, effectiveRarity, effectiveVanished, effectiveReminders, cadence) }
        }
        ROOT_IDS_IN_EDITOR_ORDER.forEach { rootId ->
            val root = byId[rootId] ?: return@forEach
            val cadence = rootCadence(rootId)
            val defaultDay = when (cadence) { RootCadence.DAILY -> null; else -> 1 }
            val defaultVanished = cadence != RootCadence.DAILY
            val defaultDeadline = if (cadence == RootCadence.DAILY) DEFAULT_DAILY_DEADLINE_MINUTES else DEFAULT_RECURRING_DEADLINE_MINUTES
            val rootReminders = TaskReminders.normalize(root.explicitReminderOffsetsMinutes ?: TaskReminders.defaults(cadence))
            val fixed = root.copy(kind = NodeKind.TASK_FOLDER, parentId = null, explicitScheduledTimeMinutes = root.explicitScheduledTimeMinutes ?: defaultDeadline, explicitScheduledDay = root.explicitScheduledDay ?: defaultDay, explicitRarity = root.explicitRarity ?: TaskRarity.RARE, explicitVanished = root.explicitVanished ?: defaultVanished, explicitReminderOffsetsMinutes = rootReminders)
            walk(fixed, fixed.explicitScheduledTimeMinutes ?: defaultDeadline, fixed.explicitScheduledDay, fixed.explicitRarity ?: TaskRarity.RARE, fixed.explicitVanished ?: defaultVanished, rootReminders, cadence)
        }
        val deleted = items.filter { it.deleted }
        return result + deleted
    }

    /**
     * Rows for the editor, optionally rooted at a folder-like node. A focused root is
     * always traversed for this projection without changing its persisted expansion.
     */
    fun visibleEditorRows(items: List<TodoItem>, focusedRootId: String? = null): List<TreeNodeRow> =
        visibleEditorRows(resolve(items), focusedRootId)

    fun visibleEditorRows(tree: ResolvedTaskTree, focusedRootId: String? = null): List<TreeNodeRow> {
        val byParent = tree.childrenByParent
        val byId = tree.byId
        val rows = mutableListOf<TreeNodeRow>()

        fun walk(parentId: String?, depth: Int, forceExpanded: Boolean = false) {
            val parent = parentId?.let(byId::get)
            // childrenByParent is already timeline-sorted; only rotation slots and roots re-sort.
            val siblings = byParent[parentId].orEmpty().let { list ->
                when {
                    parent?.kind == NodeKind.ROTATING_FOLDER -> list.sortedWith(rotationSlotSort())
                    parentId == null -> list.sortedBy { ROOT_IDS_IN_EDITOR_ORDER.indexOf(it.id).takeIf { index -> index >= 0 } ?: Int.MAX_VALUE }
                    else -> list
                }
            }
            siblings.forEach { item ->
                val children = byParent[item.id].orEmpty()
                val isLeafTask = item.kind == NodeKind.TASK
                if (item.isExpanded || forceExpanded) {
                    walk(item.id, depth + 1)
                }
                rows += TreeNodeRow(
                    item = item,
                    depth = depth,
                    isLeafTask = isLeafTask,
                    // An empty container is still navigable: entering it is how users add its
                    // first child. Persisted expansion remains a separate tree concern.
                    canExpand = item.kind != NodeKind.TASK,
                    hasChildren = children.isNotEmpty(),
                )
            }
        }

        val focusedRoot = focusedRootId?.let(byId::get)?.takeIf { candidate ->
            candidate.kind != NodeKind.TASK
        }
        if (focusedRoot == null) {
            walk(null, 0)
        } else {
            // Render children first to retain the editor's bottom-up tree ordering, then root.
            walk(focusedRoot.id, 1)
            rows += TreeNodeRow(
                item = focusedRoot,
                depth = 0,
                isLeafTask = false,
                canExpand = true,
                hasChildren = byParent[focusedRoot.id].orEmpty().isNotEmpty(),
            )
        }
        return rows
    }

    fun validFocusedEditorRootId(items: List<TodoItem>, candidateId: String?): String? =
        candidateId?.takeIf { id ->
            val active = items.filterNot { it.deleted }
            active.firstOrNull { it.id == id }?.let { candidate ->
                candidate.kind != NodeKind.TASK
            } == true
        }

    private val URGENCY_COMPARATOR: Comparator<TodoItem> =
        compareBy<TodoItem> { it.nextDueAt ?: Long.MAX_VALUE }.thenByDescending { it.effectiveRarity.weight }

    fun sortedByUrgency(items: List<TodoItem>): List<TodoItem> = items.sortedWith(URGENCY_COMPARATOR)

    fun actionableLeafTasks(items: List<TodoItem>): List<TodoItem> {
        val active = items.filter { !it.deleted }
        val childIds = active.groupBy { it.parentId }
        return sortedByUrgency(
            active.filter { it.kind == NodeKind.TASK && it.id !in ROOT_IDS_IN_EDITOR_ORDER },
        )
    }

    /**
     * Task-folders only ever expose the single most-urgent leaf beneath
     * them; plain FOLDERs pass every child's resolution through independently. Recomputed fresh
     * each call, never a persisted/rotating index.
     */
    fun currentRepresentativeLeaves(items: List<TodoItem>): List<TodoItem> {
        if (items.any { it.kind == NodeKind.ROTATING_FOLDER }) return resolve(items).representativeLeaves()
        val active = items.filter { !it.deleted }
        val children = active.groupBy { it.parentId }

        lateinit var singleRepresentative: (TodoItem) -> TodoItem?

        // Walks a set of siblings, treating each independently (not as alternatives of one slot):
        // leaves pass through, task-folders collapse to their single representative, plain
        // folders recurse into their own children the same way.
        fun collectRepresentatives(nodes: List<TodoItem>): List<TodoItem> = nodes.flatMap { child ->
            val childKids = children[child.id].orEmpty()
            when {
                child.kind == NodeKind.TASK -> listOf(child)
                childKids.isEmpty() -> emptyList()
                child.kind == NodeKind.FOLDER -> collectRepresentatives(childKids)
                else -> listOfNotNull(singleRepresentative(child))
            }
        }

        // Resolves a task-folder to the single most-urgent leaf beneath it.
        singleRepresentative = fun(item: TodoItem): TodoItem? {
            if (item.kind == NodeKind.TASK) return item
            val kids = children[item.id].orEmpty()
            if (kids.isEmpty()) return null
            return sortedByUrgency(collectRepresentatives(kids)).firstOrNull()
        }

        return sortedByUrgency(ROOT_IDS_IN_EDITOR_ORDER.flatMap { rootId -> collectRepresentatives(children[rootId].orEmpty()) }.distinctBy { it.id })
    }

    data class RepresentativePath(val leaf: TodoItem, val pathIds: Set<String>)

    /** Same resolution as [currentRepresentativeLeaves], but for one task-folder, keeping the ancestor chain. */
    fun currentRepresentativePath(items: List<TodoItem>, taskFolderId: String): RepresentativePath? {
        if (items.any { it.kind == NodeKind.ROTATING_FOLDER }) {
            val snapshot = resolve(items)
            return snapshot.byId[taskFolderId]?.let(snapshot::representativePath)
        }
        val active = items.filter { !it.deleted }
        val children = active.groupBy { it.parentId }
        val byId = active.associateBy { it.id }

        fun resolveWithPath(item: TodoItem): List<TodoItem>? {
            if (item.kind == NodeKind.TASK) return listOf(item)
            val kids = children[item.id].orEmpty()
            if (kids.isEmpty()) return null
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
            child.kind == NodeKind.TASK || containsLeaf(child.id)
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

    /** Applies completed-unit cursor changes as one pure tree mutation for every client. */
    fun advanceResolvedRotators(items: List<TodoItem>, completedLeafId: String, now: Long): List<TodoItem> {
        var result = items
        val completedLeaf = result.firstOrNull { it.id == completedLeafId } ?: return result
        val ancestors = generateSequence(completedLeaf.parentId?.let { id -> result.firstOrNull { it.id == id } }) { node ->
            node.parentId?.let { id -> result.firstOrNull { it.id == id } }
        }.filter { it.kind == NodeKind.ROTATING_FOLDER }.toList()
        val completedIds = resolve(result).let { tree ->
            ancestors.filter { tree.isResolved(it, now) }.mapTo(mutableSetOf()) { it.id }
        }
        val rootId = rootIdFor(result, completedLeafId) ?: DAY_ROOT_ID
        val cadence = rootCadence(rootId)

        ancestors.filter { it.id in completedIds }.forEach { original ->
            val tree = resolve(result)
            val rotator = tree.byId[original.id] ?: return@forEach
            val children = tree.rotationChildren(rotator)
            if (children.isEmpty()) return@forEach
            val index = children.indexOfFirst { it.id == tree.selectedChild(rotator)?.id }.coerceAtLeast(0)
            val next = children[(index + 1) % children.size]
            val updated = rotator.copy(
                rotationCurrentChildId = next.id,
                rotationCycleStartedAt = now,
                rotationAvailableAt = now,
                lastRotationCompletedAt = now,
                updatedAt = now,
            )
            result = result.map { if (it.id == updated.id) updated else it }
            // `next`'s subtree is untouched by the rotator pointer update, so the pre-update
            // resolve is still valid for its required leaves — no second resolve needed.
            tree.requiredLeaves(next, now).forEach { leaf ->
                val due = RecurringTaskScheduler.advance(cadence, leaf.effectiveScheduledDay, leaf.effectiveScheduledTimeMinutes, now)
                result = result.map { if (it.id == leaf.id) leaf.copy(nextDueAt = due, updatedAt = now) else it }
            }
        }
        return result
    }

    /**
     * Resolves one leaf occurrence consistently for every client. Rotation resolution must see
     * the completed leaf before an effectively vanished task is removed.
     */
    fun resolveLeafOutcome(items: List<TodoItem>, leafId: String, now: Long): List<TodoItem> {
        val current = items.firstOrNull { it.id == leafId && !it.deleted } ?: return items
        val cadence = rootCadence(rootIdFor(items, leafId) ?: DAY_ROOT_ID)
        val nextDue = current.nextDueAt?.let {
            RecurringTaskScheduler.advance(cadence, current.effectiveScheduledDay, current.effectiveScheduledTimeMinutes, it)
        } ?: RecurringTaskScheduler.nextDueAt(cadence, current.effectiveScheduledDay, current.effectiveScheduledTimeMinutes, now)
        val withOutcome = items.map {
            if (it.id == leafId) current.copy(nextDueAt = nextDue, lastOutcomeAt = now, updatedAt = now) else it
        }
        val afterRotators = advanceResolvedRotators(withOutcome, leafId, now)
        return if (current.effectiveVanished) {
            afterRotators.map { if (it.id == leafId) it.copy(deleted = true, updatedAt = now) else it }
        } else {
            afterRotators
        }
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

    private val TIMELINE_SORT: Comparator<TodoItem> = compareBy(
        { it.effectiveScheduledTimeMinutes },
        { it.title.lowercase() },
        { it.id },
    )

    private val ROTATION_SLOT_SORT: Comparator<TodoItem> = compareBy(
        { it.sortPosition ?: Long.MAX_VALUE },
        { it.effectiveScheduledTimeMinutes },
        { it.title.lowercase() },
        { it.id },
    )

    private fun timelineSort(): Comparator<TodoItem> = TIMELINE_SORT

    private fun rotationSlotSort(): Comparator<TodoItem> = ROTATION_SLOT_SORT
}
