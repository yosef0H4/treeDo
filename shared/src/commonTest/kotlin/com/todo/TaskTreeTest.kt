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
