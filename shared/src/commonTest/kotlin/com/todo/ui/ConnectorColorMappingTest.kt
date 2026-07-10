package com.todo.ui

import com.todo.model.NodeKind
import com.todo.model.TaskRarity
import com.todo.model.TodoItem
import com.todo.viewmodel.EditorTaskUi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ConnectorColorMappingTest {
    @Test
    fun connectorSegmentsUseTheRarityOfTheirParent() {
        // Rows are bottom-up: leaf, nested folder, then the day root.
        val rows = listOf(
            editorRow("leaf", parentId = "folder", depth = 2, rarity = TaskRarity.MYTHIC),
            editorRow("folder", parentId = "day", depth = 1, rarity = TaskRarity.UNCOMMON),
            editorRow("day", parentId = null, depth = 0, rarity = TaskRarity.RARE),
        )

        val connectors = buildConnectorMap(rows, activeEdgeChildIds = emptySet())

        assertEquals(TaskRarity.UNCOMMON.name, connectors.getValue(0).getValue(1).parentRarityToken)
        assertEquals(TaskRarity.RARE.name, connectors.getValue(1).getValue(0).parentRarityToken)
        assertEquals(1, parentIndexForConnector(rows, 0))
        assertEquals(2, parentIndexForConnector(rows, 1))
    }

    @Test
    fun activePathHighlightsTheWholeTrunkFromCurrentLeafToTheRoot() {
        // Workout > (Pushups > [Relax, Do pushups (current)]), Pullups. Bottom-up rows, with the
        // inactive Relax sitting above the current Do-pushups so its trunk stub is genuinely dim.
        val rows = listOf(
            editorRow("relax", parentId = "pushups", depth = 3, rarity = TaskRarity.COMMON, leaf = true),
            editorRow("do-pushups", parentId = "pushups", depth = 3, rarity = TaskRarity.EPIC, leaf = true),
            editorRow("pushups", parentId = "workout", depth = 2, rarity = TaskRarity.RARE, path = setOf("pushups", "do-pushups")),
            editorRow("pullups", parentId = "workout", depth = 2, rarity = TaskRarity.LEGEND, leaf = true),
            editorRow("workout", parentId = "day", depth = 1, rarity = TaskRarity.RARE, path = setOf("workout", "pushups", "do-pushups")),
            editorRow("day", parentId = null, depth = 0, rarity = TaskRarity.RARE),
        )
        val edges = activeEdgeChildIds(rows, dayRootPathIds = setOf("day", "workout", "pushups", "do-pushups"))
        assertEquals(setOf("workout", "pushups", "do-pushups"), edges)

        val connectors = buildConnectorMap(rows, edges)

        // Every trunk segment along day→workout→pushups→do-pushups is active, including the
        // pass-through segment sitting in inactive Pullups' row (index 3, lane 1).
        assertEquals(ConnectorSegmentShape.CenterToBottom, connectors.getValue(1).getValue(2).activeShape, "do-pushups trunk")
        assertEquals(ConnectorSegmentShape.CenterToBottom, connectors.getValue(2).getValue(1).activeShape, "pushups trunk into workout lane")
        assertEquals(ConnectorSegmentShape.Full, connectors.getValue(3).getValue(1).activeShape, "pass-through segment in pullups' row")
        assertEquals(ConnectorSegmentShape.CenterToBottom, connectors.getValue(4).getValue(0).activeShape, "workout trunk into day lane")
        // The stub above the current leaf (Relax's row, index 0) is not on the path, so it stays dim.
        assertNull(connectors.getValue(0).getValue(2).activeShape, "relax trunk stub above the current leaf")
    }

    @Test
    fun activeHighlightStartsAtTheCurrentLeafWithoutOvershootingUpward() {
        // Day > [task, task2, task3 > fasd]. The current leaf is fasd, so Day's active child is
        // task3 — which is NOT the topmost child of Day. Its structural trunk piece is Full (the
        // shared trunk passes through), but the active overlay must be CenterToBottom so the
        // highlight begins at task3's own center and never rises into task/task2's region.
        val rows = listOf(
            editorRow("task", parentId = "day", depth = 1, rarity = TaskRarity.UNCOMMON, leaf = true),
            editorRow("task2", parentId = "day", depth = 1, rarity = TaskRarity.RARE, leaf = true),
            editorRow("fasd", parentId = "task3", depth = 2, rarity = TaskRarity.EPIC, leaf = true),
            editorRow("task3", parentId = "day", depth = 1, rarity = TaskRarity.RARE, path = setOf("task3", "fasd")),
            editorRow("day", parentId = null, depth = 0, rarity = TaskRarity.RARE),
        )
        val edges = activeEdgeChildIds(rows, dayRootPathIds = setOf("day", "task3", "fasd"))

        val connectors = buildConnectorMap(rows, edges)

        // task3's lane-0 piece: structurally Full, but only highlighted from its own center down.
        assertEquals(ConnectorSegmentShape.Full, connectors.getValue(3).getValue(0).shape)
        assertEquals(ConnectorSegmentShape.CenterToBottom, connectors.getValue(3).getValue(0).activeShape)
        // The rows above task3 in lane 0 (fasd, task2, task) carry no active overlay at all.
        assertNull(connectors.getValue(2).getValue(0).activeShape, "fasd row, lane 0")
        assertNull(connectors.getValue(1).getValue(0).activeShape, "task2 row, lane 0")
        assertNull(connectors.getValue(0).getValue(0).activeShape, "task row, lane 0")
    }
}

private fun editorRow(
    id: String,
    parentId: String?,
    depth: Int,
    rarity: TaskRarity,
    leaf: Boolean = false,
    path: Set<String> = emptySet(),
): EditorTaskUi {
    val item = TodoItem(
        id = id,
        parentId = parentId,
        title = id,
        icon = "📌",
        kind = if (leaf) NodeKind.TASK else if (depth == 0) NodeKind.FOLDER else NodeKind.TASK,
        explicitScheduledTimeMinutes = 60,
        effectiveScheduledTimeMinutes = 60,
        nextDueAt = null,
        explicitRarity = rarity,
        effectiveRarity = rarity,
        createdAt = 1,
        updatedAt = 1,
    )
    return EditorTaskUi(
        item = item,
        depth = depth,
        isLeafTask = leaf,
        canExpand = !leaf,
        showEmptyTaskFolderWarning = false,
        basePoints = 0,
        rarityLabel = rarity.name,
        rarityToken = rarity.name,
        activePathIds = path,
    )
}
