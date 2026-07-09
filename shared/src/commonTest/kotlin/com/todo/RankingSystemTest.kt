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
