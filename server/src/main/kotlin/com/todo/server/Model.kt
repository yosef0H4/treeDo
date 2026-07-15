package com.todo.server

import kotlinx.serialization.Serializable

@Serializable
enum class TaskRarity { COMMON, UNCOMMON, RARE, EPIC, LEGEND, MYTHIC }

@Serializable
enum class NodeKind { TASK, TASK_FOLDER, FOLDER, ROTATING_FOLDER }

@Serializable
enum class Rank { BRONZE, SILVER, GOLD, PLATINUM, DIAMOND, MASTER, GRAND_MASTER }

@Serializable
data class RankingProfile(
    val rank: Rank = Rank.BRONZE,
    val rankMmr: Int = 0,
    val updatedAt: Long = 0L,
)

@Serializable
data class AppSettings(
    val rankTargetMmr: Int = 12_000,
    val performanceMode: Boolean = false,
    val showDeadlineResultNotifications: Boolean = true,
    val updatedAt: Long = 0L,
)

@Serializable
data class TodoItem(
    val id: String,
    val parentId: String?,
    val title: String,
    val icon: String = "📌",
    val kind: NodeKind,
    val explicitScheduledTimeMinutes: Int?,
    val effectiveScheduledTimeMinutes: Int,
    val explicitScheduledDay: Int? = null,
    val effectiveScheduledDay: Int? = null,
    val nextDueAt: Long?,
    val explicitReminderOffsetsMinutes: List<Int>? = null,
    val effectiveReminderOffsetsMinutes: List<Int> = emptyList(),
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
    val createdAt: Long,
    val updatedAt: Long,
    val syncedAt: Long? = null,
)

@Serializable
data class SyncPushRequest(val items: List<TodoItem>, val profile: RankingProfile? = null, val settings: AppSettings? = null)

@Serializable
data class SyncPullResponse(val items: List<TodoItem>, val profile: RankingProfile? = null, val settings: AppSettings? = null, val serverTime: Long)
