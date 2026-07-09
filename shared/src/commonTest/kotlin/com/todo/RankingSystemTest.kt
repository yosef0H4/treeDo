package com.todo

import com.todo.model.Rank
import com.todo.model.RankingProfile
import com.todo.model.RankingSystem
import com.todo.model.RankingSystem.OutcomeType
import com.todo.model.TaskRarity
import com.todo.model.TodoItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RankingSystemTest {
    @Test
    fun splitsPoolByRarityWeight() {
        val items = listOf(
            TodoItem("a", "A", 60, 1000, TaskRarity.RARE, createdAt = 1, updatedAt = 1),
            TodoItem("b", "B", 120, 1000, TaskRarity.RARE, createdAt = 1, updatedAt = 1),
            TodoItem("c", "C", 180, 1000, TaskRarity.COMMON, createdAt = 1, updatedAt = 1),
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
