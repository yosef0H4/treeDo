package com.todo

import com.todo.model.Rank
import com.todo.model.DAY_ROOT_ID
import com.todo.model.NodeKind
import com.todo.model.RankingProfile
import com.todo.model.RankingSystem
import com.todo.model.RankingSystem.OutcomeType
import com.todo.model.TaskRarity
import com.todo.model.TodoItem
import com.todo.model.TaskTree
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RankingSystemTest {
    @Test
    fun inactiveRotationSlotsReceiveNoPoints() {
        val items = TaskTree.ensureDayRoot(listOf(
            testTask("rotation").copy(kind = NodeKind.ROTATING_FOLDER, nextDueAt = null, rotationCurrentChildId = "active"),
            testTask("active", parentId = "rotation", rarity = TaskRarity.EPIC),
            testTask("inactive", parentId = "rotation", rarity = TaskRarity.MYTHIC),
        ), now = 1)

        val points = RankingSystem.basePointsByTask(items, now = 1)

        assertEquals(2000, points["active"])
        assertFalse("inactive" in points)
    }

    @Test
    fun unavailableRotationReceivesNoPointsUntilAvailable() {
        val items = TaskTree.ensureDayRoot(listOf(
            testTask("rotation").copy(
                kind = NodeKind.ROTATING_FOLDER,
                nextDueAt = null,
                rotationCurrentChildId = "active",
                rotationAvailableAt = 1_000,
            ),
            testTask("active", parentId = "rotation", rarity = TaskRarity.EPIC),
        ), now = 1)

        assertFalse("active" in RankingSystem.basePointsByTask(items, now = 999))
        assertEquals(2000, RankingSystem.basePointsByTask(items, now = 1_000)["active"])
    }

    @Test
    fun selectedCommonRotationTaskRemainsZeroPointReminder() {
        val items = TaskTree.ensureDayRoot(listOf(
            testTask("rotation").copy(kind = NodeKind.ROTATING_FOLDER, nextDueAt = null, rotationCurrentChildId = "common"),
            testTask("common", parentId = "rotation", rarity = TaskRarity.COMMON),
            testTask("inactive-legend", parentId = "rotation", rarity = TaskRarity.LEGEND),
        ), now = 1)

        assertEquals(0, RankingSystem.basePointsByTask(items, now = 1)["common"])
        assertFalse("inactive-legend" in RankingSystem.basePointsByTask(items, now = 1))
    }
    @Test
    fun splitsPoolByRarityWeight() {
        val items = TaskTree.ensureDayRoot(
            listOf(
                testTask("a", "A", time = 60, dueAt = 1000, rarity = TaskRarity.RARE),
                testTask("b", "B", time = 120, dueAt = 1000, rarity = TaskRarity.RARE),
                testTask("c", "C", time = 180, dueAt = 1000, rarity = TaskRarity.COMMON),
            ),
            now = 1,
        )
        val points = RankingSystem.basePointsByTask(items)
        assertEquals(1000, points["a"])
        assertEquals(1000, points["b"])
        assertEquals(0, points["c"])
    }

    @Test
    fun taskFoldersAndFoldersDoNotReceivePoolPoints() {
        val items = TaskTree.ensureDayRoot(
            listOf(
                testTask("parent", "Parent", time = 60, rarity = TaskRarity.RARE).copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null),
                testFolder("empty-folder", "Empty folder", parentId = "parent", rarity = TaskRarity.RARE),
            ),
            now = 1,
        )

        val points = RankingSystem.basePointsByTask(items)

        assertTrue(points.isEmpty())
    }

    @Test
    fun onlyLeafTasksSharePoolWhenTaskFolderContainsTasks() {
        val items = TaskTree.ensureDayRoot(
            listOf(
                testTask("parent", "Parent", time = 60, rarity = TaskRarity.RARE).copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null),
                testFolder("folder", "Folder", parentId = "parent", rarity = TaskRarity.RARE),
                testTask("leaf", "Leaf", parentId = "folder", time = 90, rarity = TaskRarity.RARE),
            ),
            now = 1,
        )

        val points = RankingSystem.basePointsByTask(items)

        assertEquals(mapOf("leaf" to 2000), points)
    }

    @Test
    fun taskFolderSplitsItsShareAmongAllOfItsChildren() {
        // Day > task(uncommon), task2(rare), task3(epic task-folder) > [fasd(epic), fsad(epic)].
        // Top level splits 2000 by weight 1:2:3 → task 333, task2 666, task3 1000. task3's 1000
        // then splits evenly between its two epic children → fasd 500, fsad 500.
        val items = TaskTree.ensureDayRoot(
            listOf(
                testTask("task", "task", rarity = TaskRarity.UNCOMMON),
                testTask("task2", "task2", rarity = TaskRarity.RARE),
                testTask("task3", "task3", rarity = TaskRarity.EPIC).copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null),
                testTask("fasd", "fasd", parentId = "task3", rarity = TaskRarity.EPIC),
                testTask("fsad", "fsad", parentId = "task3", rarity = TaskRarity.EPIC),
            ),
            now = 1,
        )

        val points = RankingSystem.basePointsByTask(items)

        assertEquals(333, points["task"])
        assertEquals(666, points["task2"])
        assertEquals(500, points["fasd"])
        assertEquals(500, points["fsad"])
        // The folder itself is not a scoring entity; only its leaves carry points.
        assertEquals(null, points["task3"])
    }

    private fun testFolder(id: String, title: String, parentId: String, rarity: TaskRarity): TodoItem = TodoItem(
        id = id,
        parentId = parentId,
        title = title,
        icon = "📁",
        kind = NodeKind.FOLDER,
        explicitScheduledTimeMinutes = null,
        effectiveScheduledTimeMinutes = 60,
        nextDueAt = null,
        explicitRarity = rarity,
        effectiveRarity = rarity,
        isExpanded = true,
        createdAt = 1,
        updatedAt = 1,
    )

    @Test
    fun promotionCarriesOverflow() {
        val result = RankingSystem.applyOutcome(RankingProfile(rank = Rank.BRONZE, rankMmr = 11_000, updatedAt = 1), 2000, OutcomeType.SUCCESS)
        assertEquals(Rank.SILVER, result.rank)
        assertTrue(result.rankMmr > 0)
    }

    @Test
    fun manualSkipLosesHalfOfTimeoutLoss() {
        val timeout = RankingSystem.applyOutcome(RankingProfile(rank = Rank.GOLD, rankMmr = 6000, updatedAt = 1), 1000, OutcomeType.TIMEOUT_FAIL)
        val skip = RankingSystem.applyOutcome(RankingProfile(rank = Rank.GOLD, rankMmr = 6000, updatedAt = 1), 1000, OutcomeType.MANUAL_SKIP)
        assertEquals(4000, timeout.rankMmr)
        assertEquals(5000, skip.rankMmr)
    }

    @Test
    fun customRankTargetAffectsPromotion() {
        val result = RankingSystem.applyOutcome(RankingProfile(rank = Rank.BRONZE, rankMmr = 7000, updatedAt = 1), 1000, OutcomeType.SUCCESS, rankTargetMmr = 8000)
        assertEquals(Rank.SILVER, result.rank)
    }
}
