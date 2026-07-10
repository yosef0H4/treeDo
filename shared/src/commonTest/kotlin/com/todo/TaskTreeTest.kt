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

        assertEquals(listOf("Early", "Child", "Parent", "Late", "Day"), titles)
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

        assertEquals(listOf("Day"), rows.map { it.item.title })
        assertFalse(rows.single().item.isExpanded)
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
                testTask("workout", title = "Workout", dueAt = 1_000),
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
                testTask("workout", title = "Workout", dueAt = 1_000),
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
                testTask("workout", title = "Workout", dueAt = 1_000),
                testTask("pushups", title = "Pushups", parentId = "workout", dueAt = 5_000),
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
                testTask("workout", title = "Workout", parentId = "chores", dueAt = 1_000),
                testTask("pushups", title = "Pushups", parentId = "workout", dueAt = 5_000),
                testTask("pullups", title = "Pullups", parentId = "workout", dueAt = 3_000),
                testTask("cleaning", title = "Cleaning", parentId = "chores", dueAt = 2_000),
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
                testTask("workout", title = "Workout", dueAt = 1_000),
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
                testTask("workout", title = "Workout", dueAt = 1_000),
                testTask("pushups", title = "Pushups", parentId = "workout", dueAt = 5_000),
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
                testTask("solo-parent", title = "Solo parent", dueAt = 1_000),
                testNode("empty-folder", title = "Empty", parentId = "solo-parent"),
            ),
            now = 1,
        )

        assertEquals(null, TaskTree.currentRepresentativePath(withEmptyFolder, "solo-parent"))
    }
}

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
