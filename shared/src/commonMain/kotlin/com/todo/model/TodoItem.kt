package com.todo.model

import kotlin.time.Clock
import kotlinx.serialization.Serializable

const val DAY_ROOT_ID = "day-root"
const val DAY_ROOT_TITLE = "Day"
const val DEFAULT_ICON = "📌"
const val DAY_ROOT_ICON = "☀️"

@Serializable
enum class TaskRarity(val weight: Int) {
    COMMON(0),
    UNCOMMON(1),
    RARE(2),
    EPIC(3),
    LEGEND(4),
    MYTHIC(5),
}

@Serializable
enum class NodeKind {
    TASK,
    TASK_FOLDER,
    FOLDER,
    ROTATING_FOLDER,
}

@Serializable
enum class Rank(val negativeMultiplier: Int, val positiveMultiplier: Int) {
    BRONZE(0, 6),
    SILVER(1, 5),
    GOLD(2, 4),
    PLATINUM(3, 3),
    DIAMOND(4, 2),
    MASTER(5, 1),
    GRAND_MASTER(6, 0),
}

@Serializable
data class RankingProfile(
    val rank: Rank = Rank.BRONZE,
    val rankMmr: Int = 0,
    val updatedAt: Long = Clock.System.now().toEpochMilliseconds(),
)

@Serializable
data class AppSettings(
    val rankTargetMmr: Int = 12_000,
    val updatedAt: Long = 0L,
)

@Serializable
data class TodoItem(
    val id: String,
    val parentId: String?,
    val title: String,
    val icon: String,
    val kind: NodeKind,
    val explicitScheduledTimeMinutes: Int?,
    val effectiveScheduledTimeMinutes: Int,
    val nextDueAt: Long?,
    val explicitRarity: TaskRarity?,
    val effectiveRarity: TaskRarity,
    val explicitVanished: Boolean? = null,
    val effectiveVanished: Boolean = false,
    val sortPosition: Long? = null,
    val rotationCurrentChildId: String? = null,
    val rotationCycleStartedAt: Long? = null,
    val rotationAvailableAt: Long? = null,
    val lastOutcomeAt: Long? = null,
    val lastRotationCompletedAt: Long? = null,
    val isExpanded: Boolean = false,
    val deleted: Boolean = false,
    val createdAt: Long = Clock.System.now().toEpochMilliseconds(),
    val updatedAt: Long = Clock.System.now().toEpochMilliseconds(),
    val syncedAt: Long? = null,
) {
    val isDayRoot: Boolean get() = id == DAY_ROOT_ID
}

@Serializable
data class SyncPushRequest(
    val items: List<TodoItem>,
    val profile: RankingProfile? = null,
    val settings: AppSettings? = null,
)

@Serializable
data class SyncPullResponse(
    val items: List<TodoItem>,
    val profile: RankingProfile? = null,
    val settings: AppSettings? = null,
    val serverTime: Long,
)
