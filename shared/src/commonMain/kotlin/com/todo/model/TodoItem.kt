package com.todo.model

import kotlin.time.Clock
import kotlinx.serialization.Serializable

const val DAY_ROOT_ID = "day-root"
const val WEEK_ROOT_ID = "week-root"
const val MONTH_ROOT_ID = "month-root"
const val DAY_ROOT_TITLE = "Daily"
const val WEEK_ROOT_TITLE = "Weekly"
const val MONTH_ROOT_TITLE = "Monthly"
const val DEFAULT_ICON = "📌"
const val DAY_ROOT_ICON = "☀️"
const val WEEK_ROOT_ICON = "🗓️"
const val MONTH_ROOT_ICON = "📅"
const val DEFAULT_DAILY_DEADLINE_MINUTES = 21 * 60
const val DEFAULT_RECURRING_DEADLINE_MINUTES = 21 * 60

@Serializable
enum class RootCadence { DAILY, WEEKLY, MONTHLY }

val ROOT_IDS_IN_EDITOR_ORDER = listOf(MONTH_ROOT_ID, WEEK_ROOT_ID, DAY_ROOT_ID)
fun rootCadence(rootId: String): RootCadence = when (rootId) {
    WEEK_ROOT_ID -> RootCadence.WEEKLY
    MONTH_ROOT_ID -> RootCadence.MONTHLY
    else -> RootCadence.DAILY
}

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
    /** Disables all non-essential visual work (animated background, particles, connector lines). */
    val performanceMode: Boolean = false,
    /** Keeps the penalty game-like even when the user does not want a system alert for it. */
    val showDeadlineResultNotifications: Boolean = true,
    val soundEnabled: Boolean = true,
    val soundVolume: Float = com.todo.sound.SoundEffects.DEFAULT_VOLUME,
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
    val explicitScheduledDay: Int? = null,
    val effectiveScheduledDay: Int? = null,
    val nextDueAt: Long?,
    /** Null inherits; an explicit empty list intentionally disables advance reminders. */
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
    val createdAt: Long = Clock.System.now().toEpochMilliseconds(),
    val updatedAt: Long = Clock.System.now().toEpochMilliseconds(),
    val syncedAt: Long? = null,
) {
    val isFixedRoot: Boolean get() = parentId == null && id in ROOT_IDS_IN_EDITOR_ORDER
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
