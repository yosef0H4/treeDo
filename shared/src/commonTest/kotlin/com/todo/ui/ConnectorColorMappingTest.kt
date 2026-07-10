package com.todo.ui

import com.todo.model.NodeKind
import com.todo.model.TaskRarity
import com.todo.model.TodoItem
import com.todo.viewmodel.EditorTaskUi
import kotlin.test.Test
import kotlin.test.assertEquals

class ConnectorColorMappingTest {
    @Test
    fun connectorSegmentsUseTheRarityOfTheirParent() {
        // Rows are bottom-up: leaf, nested folder, then the day root.
        val rows = listOf(
            editorRow("leaf", depth = 2, rarity = TaskRarity.MYTHIC),
            editorRow("folder", depth = 1, rarity = TaskRarity.UNCOMMON),
            editorRow("day", depth = 0, rarity = TaskRarity.RARE),
        )

        val connectors = buildConnectorMap(rows)

        assertEquals(TaskRarity.UNCOMMON.name, connectors.getValue(0).getValue(1).parentRarityToken)
        assertEquals(TaskRarity.RARE.name, connectors.getValue(1).getValue(0).parentRarityToken)
        assertEquals(1, parentIndexForConnector(rows, 0))
        assertEquals(2, parentIndexForConnector(rows, 1))
    }
}

private fun editorRow(id: String, depth: Int, rarity: TaskRarity): EditorTaskUi {
    val item = TodoItem(
        id = id,
        parentId = null,
        title = id,
        icon = "📌",
        kind = if (depth == 0 || depth == 1) NodeKind.FOLDER else NodeKind.TASK,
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
        isLeafTask = depth == 2,
        canExpand = depth < 2,
        showEmptyTaskFolderWarning = false,
        basePoints = 0,
        rarityLabel = rarity.name,
        rarityToken = rarity.name,
    )
}
