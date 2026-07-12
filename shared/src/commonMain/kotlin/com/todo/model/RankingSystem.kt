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

    fun basePointsByTask(items: List<TodoItem>, now: Long = kotlin.time.Clock.System.now().toEpochMilliseconds()): Map<String, Int> =
        basePointsByTask(TaskTree.resolve(items), now)

    fun basePointsByTask(snapshot: TaskTree.ResolvedTaskTree, now: Long = kotlin.time.Clock.System.now().toEpochMilliseconds()): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        val roots = ROOT_IDS_IN_EDITOR_ORDER.mapNotNull(snapshot.byId::get)
        if (roots.isEmpty()) return result

        fun hasLeaf(node: TodoItem): Boolean {
            return snapshot.requiredLeaves(node, now).isNotEmpty()
        }

        // The 2000-point daily pool is split hierarchically: each node hands its budget down to
        // its children in proportion to their (inherited) rarity weight, recursing until it
        // reaches leaf tasks. So a task folder has a fixed worth set by its OWN rarity, and
        // breaking it into sub-steps divides that worth among them rather than inflating the
        // total — one epic task folder is worth the same whether it holds one child or five.
        // Folders are transparent containers that subdivide the same way. Common (weight 0)
        // leaves receive 0, acting as reminders. Empty branches are skipped so their share isn't
        // lost. This value is fixed per leaf regardless of which sibling is currently surfaced;
        // "one at a time" is a display/timeout concept, handled by currentRepresentativeLeaves.
        fun distribute(node: TodoItem, budget: Double, selectedPlainFolder: Boolean = false) {
            if (node.kind == NodeKind.TASK && node.id != DAY_ROOT_ID) {
                result[node.id] = budget.toInt()
                return
            }
            val allKids = snapshot.children(node.id)
            val kids = when {
                node.kind == NodeKind.ROTATING_FOLDER && !snapshot.isRotationAvailable(node, now) -> emptyList()
                node.kind == NodeKind.ROTATING_FOLDER -> listOfNotNull(snapshot.selectedChild(node))
                node.kind == NodeKind.FOLDER && selectedPlainFolder -> allKids.firstOrNull { hasLeaf(it) }?.let(::listOf).orEmpty()
                else -> allKids
            }
            if (kids.isEmpty()) return
            val eligible = kids.filter { hasLeaf(it) }
            val totalWeight = eligible.sumOf { snapshot.scoringRarity(it, now).weight }
            eligible.forEach { child ->
                val childWeight = snapshot.scoringRarity(child, now).weight
                val share = if (totalWeight <= 0) 0.0 else budget * childWeight / totalWeight
                distribute(child, share, selectedPlainFolder = node.kind == NodeKind.ROTATING_FOLDER && child.kind == NodeKind.FOLDER)
            }
        }

        val eligibleRoots = roots.filter(::hasLeaf)
        val totalWeight = eligibleRoots.sumOf { it.effectiveRarity.weight }
        eligibleRoots.forEach { root ->
            val share = if (totalWeight <= 0) 0.0 else TASK_POINT_POOL * root.effectiveRarity.weight / totalWeight
            distribute(root, share)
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
