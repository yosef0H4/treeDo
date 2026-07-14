package com.todo

import com.todo.model.NodeKind
import com.todo.model.TaskRarity
import com.todo.model.TaskTree
import com.todo.model.TodoItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TaskTreeTest {
    @Test
    fun dailyRootDefaultsToNinePmWhileOtherCadencesKeepSevenAm() {
        val roots = TaskTree.ensureRoots(emptyList(), now = 1).associateBy { it.id }

        assertEquals(21 * 60, roots.getValue(com.todo.model.DAY_ROOT_ID).effectiveScheduledTimeMinutes)
        assertEquals(7 * 60, roots.getValue(com.todo.model.WEEK_ROOT_ID).effectiveScheduledTimeMinutes)
        assertEquals(7 * 60, roots.getValue(com.todo.model.MONTH_ROOT_ID).effectiveScheduledTimeMinutes)
    }

    @Test
    fun siblingTitlesAreCaseInsensitiveButPathsRemainScopedToTheirParent() {
        val month = testNode("month-work", parentId = com.todo.model.MONTH_ROOT_ID, title = "Workout")
        val day = testNode("day-work", parentId = com.todo.model.DAY_ROOT_ID, title = "Workout")
        val items = TaskTree.ensureRoots(listOf(month, day), now = 1)

        assertTrue(TaskTree.hasSiblingTitle(items, com.todo.model.DAY_ROOT_ID, " workout "))
        assertFalse(TaskTree.hasSiblingTitle(items, com.todo.model.WEEK_ROOT_ID, "Workout"))
        assertEquals("day-work", TaskTree.resolveEditorPath(items, "./daily/workout/"))
        assertEquals("month-work", TaskTree.resolveEditorPath(items, "./monthly/WORKOUT/"))
        assertEquals(null, TaskTree.resolveEditorPath(items, "./weekly/workout/"))
        assertEquals("./daily/Workout/", TaskTree.editorLocationPath(items, "day-work"))
        assertEquals("./", TaskTree.editorLocationPath(items, null))
    }

    @Test
    fun dayIsConcreteRepeatingTaskFolderAndVanishedInheritsThroughContainers() {
        val folder = testNode("folder").copy(explicitVanished = true)
        val taskFolder = testTask("unit", parentId = "folder").copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null)
        val leaf = testTask("leaf", parentId = "unit").copy(explicitVanished = null)
        val repeatedLeaf = testTask("repeat", parentId = "unit").copy(explicitVanished = false)
        val items = TaskTree.ensureDayRoot(listOf(folder, taskFolder, leaf, repeatedLeaf), now = 1)

        val root = items.first { it.id == com.todo.model.DAY_ROOT_ID }
        assertEquals(NodeKind.TASK_FOLDER, root.kind)
        assertEquals(false, root.explicitVanished)
        assertTrue(items.first { it.id == "leaf" }.effectiveVanished)
        assertFalse(items.first { it.id == "repeat" }.effectiveVanished)
        assertTrue(TaskTree.actionableLeafTasks(items).map { it.id }.containsAll(listOf("leaf", "repeat")))
        assertFalse(TaskTree.actionableLeafTasks(items).any { it.id == "unit" })
    }

    @Test
    fun rotatingFolderExposesOnlySelectedImmediateChild() {
        val items = TaskTree.ensureDayRoot(listOf(
            rotating("rotation", "second"),
            testTask("first", parentId = "rotation", dueAt = 100).copy(sortPosition = 0),
            testTask("second", parentId = "rotation", dueAt = 5_000).copy(sortPosition = 1),
        ), now = 1)

        assertEquals(listOf("second"), TaskTree.resolve(items).representativeLeaves(1).map { it.id })
        assertEquals(setOf("rotation", "second"), TaskTree.currentRepresentativePath(items, "rotation")?.pathIds)
    }

    @Test
    fun selectedPlainFolderUsesEarliestTimelineLeafInsteadOfPersistedPosition() {
        val items = TaskTree.ensureDayRoot(listOf(
            rotating("rotation", "slot"),
            testNode("slot", parentId = "rotation"),
            testTask("later", parentId = "slot", time = 60, dueAt = 1).copy(sortPosition = 1),
            testTask("first", parentId = "slot", time = 120, dueAt = 9_000).copy(sortPosition = 0),
        ), now = 1)

        assertEquals(listOf("later"), TaskTree.resolve(items).requiredLeaves(items.first { it.id == "rotation" }, 1).map { it.id })
        assertEquals(listOf("later"), TaskTree.resolve(items).representativeLeaves(1).map { it.id })
    }

    @Test
    fun rotationFallbackUsesSlotPositionWhileOrdinaryRowsIgnoreIt() {
        val items = TaskTree.ensureDayRoot(listOf(
            rotating("rotation", null),
            testTask("later-slot", parentId = "rotation", dueAt = 1).copy(sortPosition = 1),
            testTask("first-slot", parentId = "rotation", dueAt = 9_000).copy(sortPosition = 0),
            testTask("later-normal", time = 60, dueAt = 1).copy(sortPosition = 0),
            testTask("first-normal", time = 120, dueAt = 9_000).copy(sortPosition = 1),
        ), now = 1)
        val tree = TaskTree.resolve(items)

        assertEquals("first-slot", tree.selectedChild(tree.byId.getValue("rotation"))?.id)
        assertEquals(
            listOf("later-normal", "first-normal"),
            TaskTree.visibleEditorRows(items)
                .filter { it.item.parentId == com.todo.model.DAY_ROOT_ID && it.item.kind == NodeKind.TASK }
                .map { it.item.id },
        )
    }

    @Test
    fun selectedTaskFolderRequiresWholeUnitButSurfacesMostUrgentLeaf() {
        val items = TaskTree.ensureDayRoot(listOf(
            rotating("rotation", "workout").copy(rotationCycleStartedAt = 10),
            testTask("workout", parentId = "rotation").copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null),
            testTask("legs", parentId = "workout", dueAt = 500).copy(lastOutcomeAt = 11),
            testTask("arms", parentId = "workout", dueAt = 100),
        ), now = 1)
        val tree = TaskTree.resolve(items)
        val rotation = tree.byId.getValue("rotation")

        assertEquals(setOf("legs", "arms"), tree.requiredLeaves(rotation, 1).map { it.id }.toSet())
        assertEquals("arms", tree.representativePath(rotation, 1)?.leaf?.id)
        assertFalse(tree.isResolved(rotation, 1))
        val completed = items.map { if (it.id == "arms") it.copy(lastOutcomeAt = 12) else it }
        assertTrue(TaskTree.resolve(completed).isResolved(completed.first { it.id == "rotation" }, 1))
    }

    @Test
    fun nestedRotatorsProjectOnlyNestedSelection() {
        val items = TaskTree.ensureDayRoot(listOf(
            rotating("outer", "inner"), rotating("inner", "b", parentId = "outer"),
            testTask("a", parentId = "inner").copy(sortPosition = 0),
            testTask("b", parentId = "inner").copy(sortPosition = 1),
            testTask("inactive", parentId = "outer"),
        ), now = 1)

        assertEquals(listOf("b"), TaskTree.resolve(items).representativeLeaves(1).map { it.id })
    }

    @Test
    fun completedUnavailableNestedRotatorCompletesOuterUnit() {
        val items = TaskTree.ensureDayRoot(listOf(
            rotating("outer", "inner").copy(rotationCycleStartedAt = 10),
            rotating("inner", "b", parentId = "outer").copy(
                rotationAvailableAt = 1_000,
                lastRotationCompletedAt = 20,
            ),
            testTask("a", parentId = "inner"),
            testTask("b", parentId = "inner"),
        ), now = 1)
        val tree = TaskTree.resolve(items)

        assertTrue(tree.isResolved(tree.byId.getValue("inner"), 100))
        assertTrue(tree.isResolved(tree.byId.getValue("outer"), 100))
    }

    @Test
    fun unavailableRotatorStillShowsTomorrowSelectionButHasNoRequiredLeaves() {
        val items = TaskTree.ensureDayRoot(listOf(
            rotating("rotation", "tomorrow").copy(rotationAvailableAt = 1_000, lastRotationCompletedAt = 50),
            testTask("tomorrow", parentId = "rotation", dueAt = 1_000),
        ), now = 1)
        val tree = TaskTree.resolve(items)
        val rotation = tree.byId.getValue("rotation")

        assertEquals(emptyList(), tree.requiredLeaves(rotation, 100))
        assertEquals(listOf("tomorrow"), tree.representativeLeaves(100).map { it.id })
        assertTrue(tree.isResolved(rotation, 100))
        assertFalse(tree.isResolved(rotation, 1_001))
    }

    @Test
    fun selectedEmptyBranchDoesNotSilentlyAdvanceToPopulatedSibling() {
        val items = TaskTree.ensureDayRoot(listOf(
            rotating("rotation", "empty"),
            testNode("empty", parentId = "rotation").copy(sortPosition = 0),
            testTask("populated", parentId = "rotation").copy(sortPosition = 1),
        ), now = 1)
        val tree = TaskTree.resolve(items)
        val rotation = tree.byId.getValue("rotation")

        assertTrue(tree.requiredLeaves(rotation, 1).isEmpty())
        assertTrue(tree.representativeLeaves(1).isEmpty())
        assertFalse(tree.isResolved(rotation, 1))
    }

    @Test
    fun taskFolderCompletionRequiresEveryLeafOutcomeAfterCycleStart() {
        val items = TaskTree.ensureDayRoot(listOf(
            rotating("rotation", "workout").copy(rotationCycleStartedAt = 100),
            testTask("workout", parentId = "rotation").copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null),
            testTask("old", parentId = "workout").copy(lastOutcomeAt = 99),
            testTask("new", parentId = "workout").copy(lastOutcomeAt = 101),
        ), now = 1)
        val tree = TaskTree.resolve(items)

        assertFalse(tree.isResolved(tree.byId.getValue("rotation"), 1))
        val resolved = items.map { if (it.id == "old") it.copy(lastOutcomeAt = 102) else it }
        assertTrue(TaskTree.resolve(resolved).isResolved(resolved.first { it.id == "rotation" }, 1))
    }

    @Test
    fun malformedParentCycleIsGuarded() {
        val a = testNode("a", parentId = "b")
        val b = testNode("b", parentId = "a")
        val tree = TaskTree.resolve(listOf(a, b))

        assertTrue(tree.requiredLeaves(a, 1).isEmpty())
        assertEquals(null, tree.representativePath(a, 1))
    }

    @Test
    fun deepTreeResolvesWithoutRepeatedRepositoryTraversal() {
        val depth = 200
        val nodes = buildList {
            add(rotating("rotation", "folder-0"))
            repeat(depth) { index ->
                add(testNode("folder-$index", parentId = if (index == 0) "rotation" else "folder-${index - 1}").copy(sortPosition = 0))
            }
            add(testTask("leaf", parentId = "folder-${depth - 1}"))
        }
        val items = TaskTree.ensureDayRoot(nodes, now = 1)
        val tree = TaskTree.resolve(items)

        assertEquals("leaf", tree.representativeLeaves(1).single().id)
        assertEquals(depth + 2, tree.representativePath(tree.byId.getValue("rotation"), 1)?.pathIds?.size)
    }
    @Test
    fun editorRowsStayBottomUpWhileSiblingsSortByTime() {
        val items = TaskTree.ensureDayRoot(
            listOf(
                testTask("late", title = "Late", time = 8 * 60, dueAt = 1_000),
                testTask("early", title = "Early", time = 6 * 60, dueAt = 1_000),
                testNode("parent", title = "Parent", time = 7 * 60, isExpanded = true),
                testTask("child", title = "Child", parentId = "parent", time = 7 * 60 + 30, dueAt = 1_000),
            ),
            now = 1,
        )

        val titles = TaskTree.visibleEditorRows(items).map { it.item.title }

        assertEquals(listOf("Monthly", "Weekly", "Early", "Child", "Parent", "Late", "Daily"), titles)
    }

    @Test
    fun mainListOnlyShowsLeafTasks() {
        val items = TaskTree.ensureDayRoot(
            listOf(
                testNode("parent", title = "Parent", time = 7 * 60, isExpanded = true),
                testTask("child", title = "Child", parentId = "parent", time = 7 * 60 + 30, dueAt = 1_000),
                testTask("solo", title = "Solo", time = 6 * 60, dueAt = 1_000),
            ),
            now = 1,
        )

        val titles = TaskTree.actionableLeafTasks(items).map { it.title }

        assertEquals(listOf("Solo", "Child"), titles)
    }

    @Test
    fun dayRootCanBeCollapsed() {
        val items = TaskTree.ensureDayRoot(emptyList(), now = 1).map {
            if (it.isDayRoot) it.copy(isExpanded = false) else it
        }

        val rows = TaskTree.visibleEditorRows(items)

        assertEquals(listOf("Monthly", "Weekly", "Daily"), rows.map { it.item.title })
        assertFalse(rows.last().item.isExpanded)
    }

    @Test
    fun focusedEditorRowsRebaseTreeAndExposeCollapsedRootWithoutMutatingIt() {
        val items = TaskTree.ensureDayRoot(
            listOf(
                testNode("outside", title = "Outside", isExpanded = true),
                testTask("outside-leaf", title = "Outside leaf", parentId = "outside"),
                testNode("world", title = "World", isExpanded = false),
                testTask("inside", title = "Inside", parentId = "world"),
                testNode("collapsed", title = "Collapsed", parentId = "world", isExpanded = false),
                testTask("hidden", title = "Hidden", parentId = "collapsed"),
            ),
            now = 1,
        )

        val rows = TaskTree.visibleEditorRows(items, "world")

        assertEquals(listOf("Collapsed", "Inside", "World"), rows.map { it.item.title })
        assertEquals(listOf(1, 1, 0), rows.map { it.depth })
        assertFalse(items.first { it.id == "world" }.isExpanded)
        assertEquals("world", TaskTree.validFocusedEditorRootId(items, "world"))
    }

    @Test
    fun invalidFocusedEditorRootsFallBackToBaseTree() {
        val items = TaskTree.ensureDayRoot(listOf(
            testNode("folder", title = "Folder", isExpanded = true),
            testTask("leaf", title = "Leaf", parentId = "folder"),
        ), now = 1)
        val base = TaskTree.visibleEditorRows(items).map { it.item.id }

        listOf(null, "missing", "leaf").forEach { rootId ->
            assertEquals(base, TaskTree.visibleEditorRows(items, rootId).map { it.item.id })
            assertEquals(null, TaskTree.validFocusedEditorRootId(items, rootId))
        }
    }

    @Test
    fun emptyContainersAreImmediatelyOpenableForAddingTheirFirstChild() {
        val items = TaskTree.ensureDayRoot(
            listOf(
                testNode("empty-folder"),
                testTask("empty-task-folder").copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null),
                rotating("empty-rotation", null),
            ),
            now = 1,
        )
        listOf("empty-folder", "empty-task-folder", "empty-rotation").forEach { id ->
            assertEquals(id, TaskTree.validFocusedEditorRootId(items, id))
            val world = TaskTree.visibleEditorRows(items, id)
            assertEquals(listOf(id), world.map { it.item.id })
            assertTrue(world.single().canExpand)
            assertFalse(world.single().hasChildren)
        }
    }

    @Test
    fun taskFolderReportsWhetherItContainsAnActionableTask() {
        val emptyBranch = TaskTree.ensureDayRoot(
            listOf(
                testTask("parent", title = "Parent", rarity = TaskRarity.RARE),
                testNode("folder", title = "Folder", parentId = "parent", rarity = TaskRarity.RARE),
            ),
            now = 1,
        )
        assertFalse(TaskTree.hasActionableLeafDescendant(emptyBranch, "parent"))

        val populatedBranch = TaskTree.ensureDayRoot(
            emptyBranch + testTask("leaf", title = "Leaf", parentId = "folder", rarity = TaskRarity.RARE),
            now = 1,
        )
        assertTrue(TaskTree.hasActionableLeafDescendant(populatedBranch, "parent"))
    }

    @Test
    fun representativeLeavesUnaffectedWhenThereAreNoTaskFolders() {
        val items = TaskTree.ensureDayRoot(
            listOf(
                testTask("solo", title = "Solo", dueAt = 2_000),
                testTask("other", title = "Other", dueAt = 1_000),
            ),
            now = 1,
        )

        val titles = TaskTree.currentRepresentativeLeaves(items).map { it.title }

        assertEquals(listOf("Other", "Solo"), titles)
    }

    @Test
    fun taskFolderOnlyExposesNearestDueChild() {
        val items = TaskTree.ensureDayRoot(
            listOf(
                testTask("workout", title = "Workout", dueAt = 1_000).copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null),
                testTask("pushups", title = "Pushups", parentId = "workout", time = 60, dueAt = 5_000),
                testTask("pullups", title = "Pullups", parentId = "workout", time = 30, dueAt = 3_000),
            ),
            now = 1,
        )

        val leaves = TaskTree.currentRepresentativeLeaves(items)

        assertEquals(listOf("Pullups"), leaves.map { it.title })
    }

    @Test
    fun tiedDeadlinesBreakByHigherRarity() {
        val items = TaskTree.ensureDayRoot(
            listOf(
                testTask("workout", title = "Workout", dueAt = 1_000).copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null),
                testTask("pushups", title = "Pushups", parentId = "workout", dueAt = 5_000, rarity = TaskRarity.COMMON),
                testTask("pullups", title = "Pullups", parentId = "workout", dueAt = 5_000, rarity = TaskRarity.MYTHIC),
            ),
            now = 1,
        )

        val leaves = TaskTree.currentRepresentativeLeaves(items)

        assertEquals(listOf("Pullups"), leaves.map { it.title })
    }

    @Test
    fun nestedTaskFoldersBubbleUpASingleLeaf() {
        val items = TaskTree.ensureDayRoot(
            listOf(
                testTask("workout", title = "Workout", dueAt = 1_000).copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null),
                testTask("pushups", title = "Pushups", parentId = "workout", dueAt = 5_000).copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null),
                testTask("doPushups", title = "Do 5 pushups", parentId = "pushups", dueAt = 2_000),
                testTask("relax", title = "Relax", parentId = "pushups", dueAt = 4_000),
            ),
            now = 1,
        )

        val leaves = TaskTree.currentRepresentativeLeaves(items)

        assertEquals(listOf("Do 5 pushups"), leaves.map { it.title })
    }

    @Test
    fun plainFolderKeepsIndependentTaskFoldersSeparate() {
        val items = TaskTree.ensureDayRoot(
            listOf(
                testNode("chores", title = "Chores"),
                testTask("workout", title = "Workout", parentId = "chores", dueAt = 1_000).copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null),
                testTask("pushups", title = "Pushups", parentId = "workout", dueAt = 5_000),
                testTask("pullups", title = "Pullups", parentId = "workout", dueAt = 3_000),
                testTask("cleaning", title = "Cleaning", parentId = "chores", dueAt = 2_000).copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null),
                testTask("dishes", title = "Dishes", parentId = "cleaning", dueAt = 500),
                testTask("laundry", title = "Laundry", parentId = "cleaning", dueAt = 4_000),
            ),
            now = 1,
        )

        val titles = TaskTree.currentRepresentativeLeaves(items).map { it.title }

        assertEquals(listOf("Dishes", "Pullups"), titles)
    }

    @Test
    fun hiddenSiblingIsNotOverdueEvenPastItsOwnDeadline() {
        val items = TaskTree.ensureDayRoot(
            listOf(
                testTask("workout", title = "Workout", dueAt = 1_000).copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null),
                testTask("pushups", title = "Pushups", parentId = "workout", dueAt = 100),
                testTask("pullups", title = "Pullups", parentId = "workout", dueAt = 5_000),
            ),
            now = 1,
        )

        val leaves = TaskTree.currentRepresentativeLeaves(items)

        assertEquals(listOf("Pushups"), leaves.map { it.title })
    }

    @Test
    fun representativePathIncludesFolderAndLeafChain() {
        val items = TaskTree.ensureDayRoot(
            listOf(
                testTask("workout", title = "Workout", dueAt = 1_000).copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null),
                testTask("pushups", title = "Pushups", parentId = "workout", dueAt = 5_000).copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null),
                testTask("doPushups", title = "Do 5 pushups", parentId = "pushups", dueAt = 2_000),
                testTask("relax", title = "Relax", parentId = "pushups", dueAt = 4_000),
            ),
            now = 1,
        )

        val path = TaskTree.currentRepresentativePath(items, "workout")

        assertEquals("Do 5 pushups", path?.leaf?.title)
        assertEquals(setOf("workout", "pushups", "doPushups"), path?.pathIds)
    }

    @Test
    fun representativePathIsNullForEmptyTaskFolder() {
        val withEmptyFolder = TaskTree.ensureDayRoot(
            listOf(
                testTask("solo-parent", title = "Solo parent", dueAt = 1_000).copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null),
                testNode("empty-folder", title = "Empty", parentId = "solo-parent"),
            ),
            now = 1,
        )

        assertEquals(null, TaskTree.currentRepresentativePath(withEmptyFolder, "solo-parent"))
    }
}

private fun rotating(id: String, selected: String?, parentId: String = com.todo.model.DAY_ROOT_ID) = TodoItem(
    id = id, parentId = parentId, title = id, icon = "🔄", kind = NodeKind.ROTATING_FOLDER,
    explicitScheduledTimeMinutes = 60, effectiveScheduledTimeMinutes = 60, nextDueAt = null,
    explicitRarity = TaskRarity.RARE, effectiveRarity = TaskRarity.RARE,
    rotationCurrentChildId = selected, rotationCycleStartedAt = 1, createdAt = 1, updatedAt = 1,
)

private fun testNode(
    id: String,
    title: String = id,
    parentId: String = com.todo.model.DAY_ROOT_ID,
    time: Int? = 60,
    rarity: TaskRarity? = TaskRarity.RARE,
    isExpanded: Boolean = false,
): TodoItem = TodoItem(
    id = id,
    parentId = parentId,
    title = title,
    icon = "📁",
    kind = NodeKind.FOLDER,
    explicitScheduledTimeMinutes = time,
    effectiveScheduledTimeMinutes = time ?: 60,
    nextDueAt = null,
    explicitRarity = rarity,
    effectiveRarity = rarity ?: TaskRarity.RARE,
    isExpanded = isExpanded,
    createdAt = 1,
    updatedAt = 1,
)
