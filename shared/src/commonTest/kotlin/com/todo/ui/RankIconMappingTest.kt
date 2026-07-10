package com.todo.ui

import com.todo.model.Rank
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class RankIconMappingTest {
    @Test
    fun everyRankHasAnIcon() {
        Rank.entries.forEach { rank ->
            assertNotNull(rankIcon(rank), "Missing icon for $rank")
        }
        assertEquals(Rank.entries.size, RANK_ICONS.size)
    }
}
