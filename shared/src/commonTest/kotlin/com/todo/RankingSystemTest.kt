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
import kotlin.test.assertTrue

class RankingSystemTest {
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
                testTask("parent", "Parent", time = 60, rarity = TaskRarity.RARE),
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
                testTask("parent", "Parent", time = 60, rarity = TaskRarity.RARE),
                testFolder("folder", "Folder", parentId = "parent", rarity = TaskRarity.RARE),
                testTask("leaf", "Leaf", parentId = "folder", time = 90, rarity = TaskRarity.RARE),
            ),
            now = 1,
        )

        val points = RankingSystem.basePointsByTask(items)

        assertEquals(mapOf("leaf" to 2000), points)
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
