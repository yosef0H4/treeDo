package com.todo.model

private const val TASK_POINT_POOL = 2000.0
const val DEFAULT_RANK_TARGET_MMR = 12_000

data class TaskPointValue(
    val itemId: String,
    val basePoints: Int,
)

data class RankProgress(
    val rank: Rank,
    val rankMmr: Int,
    val mmrRemaining: Int,
    val progress: Float,
)

object RankingSystem {
    enum class OutcomeType {
        SUCCESS,
        MANUAL_SKIP,
        TIMEOUT_FAIL,
    }

    fun basePointsByTask(items: List<TodoItem>): Map<String, Int> {
        val active = items.filter { !it.deleted }
        val leafTasks = TaskTree.actionableLeafTasks(active)
        val result = leafTasks.associate { it.id to 0 }.toMutableMap()
        if (active.none { it.id == DAY_ROOT_ID }) return result

        // Only actionable leaf tasks participate in the dynamic pool. A task with
        // children is a task folder, not a scoring entity; folders are also
        // organizational only. Effective rarity is already inherited by each leaf.
        val totalWeight = leafTasks.sumOf { it.effectiveRarity.weight }
        leafTasks.forEach { task ->
            result[task.id] = if (totalWeight <= 0 || task.effectiveRarity.weight == 0) {
                0
            } else {
                ((TASK_POINT_POOL * task.effectiveRarity.weight) / totalWeight).toInt()
            }
        }
        return result
    }

    fun applyOutcome(profile: RankingProfile, basePoints: Int, outcomeType: OutcomeType, rankTargetMmr: Int = DEFAULT_RANK_TARGET_MMR): RankingProfile {
        val signedDelta = when (outcomeType) {
            OutcomeType.SUCCESS -> basePoints * profile.rank.positiveMultiplier
            OutcomeType.TIMEOUT_FAIL -> -(basePoints * profile.rank.negativeMultiplier)
            OutcomeType.MANUAL_SKIP -> -((basePoints * profile.rank.negativeMultiplier) / 2)
        }
        return normalize(profile.rank, profile.rankMmr + signedDelta, profile.updatedAt + 1, rankTargetMmr)
    }

    fun normalize(rank: Rank, mmr: Int, updatedAt: Long, rankTargetMmr: Int = DEFAULT_RANK_TARGET_MMR): RankingProfile {
        var currentRank = rank
        var currentMmr = mmr

        while (currentMmr >= rankTargetMmr && currentRank != Rank.GRAND_MASTER) {
            currentMmr -= rankTargetMmr
            currentRank = Rank.entries[currentRank.ordinal + 1]
        }
        while (currentMmr < 0 && currentRank != Rank.BRONZE) {
            currentRank = Rank.entries[currentRank.ordinal - 1]
            currentMmr += rankTargetMmr
        }

        currentMmr = when (currentRank) {
            Rank.BRONZE -> currentMmr.coerceAtLeast(0)
            Rank.GRAND_MASTER -> currentMmr.coerceAtMost(rankTargetMmr)
            else -> currentMmr.coerceIn(0, rankTargetMmr)
        }

        return RankingProfile(rank = currentRank, rankMmr = currentMmr, updatedAt = updatedAt)
    }

    fun progress(profile: RankingProfile, rankTargetMmr: Int = DEFAULT_RANK_TARGET_MMR): RankProgress = RankProgress(
        rank = profile.rank,
        rankMmr = profile.rankMmr,
        mmrRemaining = (rankTargetMmr - profile.rankMmr).coerceAtLeast(0),
        progress = profile.rankMmr / rankTargetMmr.toFloat(),
    )

    fun rarityLabel(rarity: TaskRarity): String = when (rarity) {
        TaskRarity.COMMON -> "Common"
        TaskRarity.UNCOMMON -> "Uncommon"
        TaskRarity.RARE -> "Rare"
        TaskRarity.EPIC -> "Epic"
        TaskRarity.LEGEND -> "Legend"
        TaskRarity.MYTHIC -> "Mythic"
    }
}
