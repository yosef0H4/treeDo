package com.todo.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.todo.db.TodoDatabase
import com.todo.db.TodoItem as DbTodoItem
import com.todo.model.AppSettings
import com.todo.model.DAY_ROOT_ID
import com.todo.model.DAY_ROOT_TITLE
import com.todo.model.DEFAULT_ICON
import com.todo.model.DEFAULT_RANK_TARGET_MMR
import com.todo.model.NodeKind
import com.todo.model.ROOT_IDS_IN_EDITOR_ORDER
import com.todo.model.Rank
import com.todo.model.RankingProfile
import com.todo.model.TaskRarity
import com.todo.model.TaskTree
import com.todo.model.TodoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlin.time.Clock

class TodoRepository(private val db: TodoDatabase) : TodoStore {
    companion object {
        private const val PROFILE_RANK_KEY = "profile_rank"
        private const val PROFILE_MMR_KEY = "profile_mmr"
        private const val PROFILE_UPDATED_AT_KEY = "profile_updated_at"
        private const val SETTINGS_RANK_TARGET_KEY = "settings_rank_target_mmr"
        private const val SETTINGS_PERFORMANCE_MODE_KEY = "settings_performance_mode"
        private const val SETTINGS_DEADLINE_RESULTS_KEY = "settings_deadline_result_notifications"
        private const val SETTINGS_SOUND_ENABLED_KEY = "settings_sound_enabled"
        private const val SETTINGS_SOUND_VOLUME_KEY = "settings_sound_volume"
        private const val SETTINGS_UPDATED_AT_KEY = "settings_updated_at"
        private const val LAST_QUICK_ADD_PARENT_KEY = "last_quick_add_parent"
    }

    override fun observeItems(): Flow<List<TodoItem>> =
        db.todoQueries.selectActiveItems()
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows ->
                val items = rows.map { it.toDomain() }
                // Every write path already persists post-recompute state; only pay for the full
                // ensureRoots walk when the structural invariants are actually violated.
                if (hasRootInvariants(items)) items else TaskTree.ensureRoots(items)
            }

    private fun hasRootInvariants(items: List<TodoItem>): Boolean {
        val rootIds = ROOT_IDS_IN_EDITOR_ORDER
        var rootsFound = 0
        for (item in items) {
            if (item.id in rootIds) {
                if (item.parentId != null) return false
                rootsFound++
            } else if (item.parentId == null) {
                return false
            }
        }
        return rootsFound == rootIds.size
    }

    override suspend fun getById(id: String): TodoItem? = withContext(Dispatchers.Default) {
        db.todoQueries.selectById(id).executeAsOneOrNull()?.toDomain()
    }

    override suspend fun replaceAll(items: List<TodoItem>) = withContext(Dispatchers.Default) {
        writeChanged(getAllItems(), items)
    }

    override suspend fun upsert(item: TodoItem) = withContext(Dispatchers.Default) {
        if (!TaskTree.isValidTitle(item.title)) return@withContext
        val stored = getAllItems()
        val current = TaskTree.ensureRoots(stored)
        val parent = item.parentId?.let { id -> current.firstOrNull { it.id == id && !it.deleted } }
        if (parent?.kind == NodeKind.TASK) return@withContext
        if (item.kind == NodeKind.TASK && current.any { it.parentId == item.id && !it.deleted }) return@withContext
        if (TaskTree.hasSiblingTitle(current, item.parentId, item.title, excludingId = item.id)) return@withContext
        val merged = current.filterNot { it.id == item.id } + item
        writeChanged(stored, TaskTree.recompute(merged))
    }

    override suspend fun softDeleteSubtree(id: String, now: Long) = withContext(Dispatchers.Default) {
        val stored = getAllItems()
        val current = TaskTree.ensureRoots(stored)
        val ids = TaskTree.subtreeIds(current, id)
        val removed = current.filter { it.id in ids }.map { it.copy(deleted = true, updatedAt = now) }
        val parentId = current.firstOrNull { it.id == id }?.parentId
        val survivors = current.filter { it.id !in ids }.map { if (it.id == parentId) it.copy(updatedAt = now) else it }
        writeChanged(stored, TaskTree.recompute(survivors) + removed)
    }

    /** Writes only rows that differ from what is already stored, in one transaction. */
    private fun writeChanged(stored: List<TodoItem>, desired: List<TodoItem>) {
        val storedById = stored.associateBy { it.id }
        val changed = desired.filter { storedById[it.id] != it }
        if (changed.isEmpty()) return
        db.transaction {
            changed.forEach { upsertRaw(it) }
        }
    }

    override suspend fun getAllItems(): List<TodoItem> = withContext(Dispatchers.Default) {
        db.todoQueries.selectAllIncludingDeleted().executeAsList().map { it.toDomain() }
    }

    override suspend fun pendingSync(): List<TodoItem> = withContext(Dispatchers.Default) {
        db.todoQueries.pendingSync().executeAsList().map { it.toDomain() }
    }

    override suspend fun markSynced(id: String, at: Long): Unit = withContext(Dispatchers.Default) {
        db.todoQueries.markSynced(at, id)
    }

    override suspend fun getSyncCursor(): Long? = withContext(Dispatchers.Default) {
        db.todoQueries.getSyncMeta("last_pulled_at").executeAsOneOrNull()?.toLongOrNull()
    }

    override suspend fun setSyncCursor(ts: Long): Unit = withContext(Dispatchers.Default) {
        db.todoQueries.upsertSyncMeta("last_pulled_at", ts.toString())
    }

    override suspend fun getProfile(): RankingProfile = withContext(Dispatchers.Default) {
        val rank = db.todoQueries.getSyncMeta(PROFILE_RANK_KEY).executeAsOneOrNull()?.let {
            runCatching { Rank.valueOf(it) }.getOrNull()
        } ?: Rank.BRONZE
        val mmr = db.todoQueries.getSyncMeta(PROFILE_MMR_KEY).executeAsOneOrNull()?.toIntOrNull() ?: 0
        val updatedAt = db.todoQueries.getSyncMeta(PROFILE_UPDATED_AT_KEY).executeAsOneOrNull()?.toLongOrNull() ?: 0L
        RankingProfile(rank = rank, rankMmr = mmr, updatedAt = updatedAt)
    }

    override suspend fun setProfile(profile: RankingProfile): Unit = withContext(Dispatchers.Default) {
        db.todoQueries.upsertSyncMeta(PROFILE_RANK_KEY, profile.rank.name)
        db.todoQueries.upsertSyncMeta(PROFILE_MMR_KEY, profile.rankMmr.toString())
        db.todoQueries.upsertSyncMeta(PROFILE_UPDATED_AT_KEY, profile.updatedAt.toString())
    }

    override suspend fun getSettings(): AppSettings = withContext(Dispatchers.Default) {
        val rankTarget = db.todoQueries.getSyncMeta(SETTINGS_RANK_TARGET_KEY).executeAsOneOrNull()?.toIntOrNull()
            ?: DEFAULT_RANK_TARGET_MMR
        val performanceMode = db.todoQueries.getSyncMeta(SETTINGS_PERFORMANCE_MODE_KEY).executeAsOneOrNull()?.toBooleanStrictOrNull() ?: false
        val showDeadlineResults = db.todoQueries.getSyncMeta(SETTINGS_DEADLINE_RESULTS_KEY).executeAsOneOrNull()?.toBooleanStrictOrNull() ?: true
        val soundEnabled = db.todoQueries.getSyncMeta(SETTINGS_SOUND_ENABLED_KEY).executeAsOneOrNull()?.toBooleanStrictOrNull() ?: true
        val soundVolume = db.todoQueries.getSyncMeta(SETTINGS_SOUND_VOLUME_KEY).executeAsOneOrNull()?.toFloatOrNull() ?: com.todo.sound.SoundEffects.DEFAULT_VOLUME
        val updatedAt = db.todoQueries.getSyncMeta(SETTINGS_UPDATED_AT_KEY).executeAsOneOrNull()?.toLongOrNull() ?: 0L
        AppSettings(rankTargetMmr = rankTarget, performanceMode = performanceMode, showDeadlineResultNotifications = showDeadlineResults, soundEnabled = soundEnabled, soundVolume = soundVolume, updatedAt = updatedAt)
    }

    override suspend fun setSettings(settings: AppSettings): Unit = withContext(Dispatchers.Default) {
        db.todoQueries.upsertSyncMeta(SETTINGS_RANK_TARGET_KEY, settings.rankTargetMmr.toString())
        db.todoQueries.upsertSyncMeta(SETTINGS_PERFORMANCE_MODE_KEY, settings.performanceMode.toString())
        db.todoQueries.upsertSyncMeta(SETTINGS_DEADLINE_RESULTS_KEY, settings.showDeadlineResultNotifications.toString())
        db.todoQueries.upsertSyncMeta(SETTINGS_SOUND_ENABLED_KEY, settings.soundEnabled.toString())
        db.todoQueries.upsertSyncMeta(SETTINGS_SOUND_VOLUME_KEY, settings.soundVolume.toString())
        db.todoQueries.upsertSyncMeta(SETTINGS_UPDATED_AT_KEY, settings.updatedAt.toString())
    }

    override suspend fun getLastQuickAddParentId(): String? = withContext(Dispatchers.Default) {
        db.todoQueries.getSyncMeta(LAST_QUICK_ADD_PARENT_KEY).executeAsOneOrNull()
    }

    override suspend fun setLastQuickAddParentId(id: String): Unit = withContext(Dispatchers.Default) {
        db.todoQueries.upsertSyncMeta(LAST_QUICK_ADD_PARENT_KEY, id)
    }

    override suspend fun ensureDayRoot() = withContext(Dispatchers.Default) {
        val now = Clock.System.now().toEpochMilliseconds()
        val items = db.todoQueries.selectAllIncludingDeleted().executeAsList().map { it.toDomain() }
        writeChanged(items, TaskTree.ensureRoots(items, now))
    }

    private fun upsertRaw(item: TodoItem) {
        db.todoQueries.upsert(
            id = item.id,
            parentId = item.parentId,
            title = item.title,
            icon = item.icon,
            kind = item.kind.name,
            explicitScheduledTimeMinutes = item.explicitScheduledTimeMinutes?.toLong(),
            effectiveScheduledTimeMinutes = item.effectiveScheduledTimeMinutes.toLong(),
            explicitScheduledDay = item.explicitScheduledDay?.toLong(),
            effectiveScheduledDay = item.effectiveScheduledDay?.toLong(),
            nextDueAt = item.nextDueAt,
            explicitReminderOffsetsMinutes = item.explicitReminderOffsetsMinutes?.let(Json::encodeToString),
            effectiveReminderOffsetsMinutes = Json.encodeToString(item.effectiveReminderOffsetsMinutes),
            explicitRarity = item.explicitRarity?.name,
            effectiveRarity = item.effectiveRarity.name,
            explicitVanished = item.explicitVanished?.let { if (it) 1L else 0L },
            effectiveVanished = if (item.effectiveVanished) 1L else 0L,
            sortPosition = item.sortPosition,
            rotationCurrentChildId = item.rotationCurrentChildId,
            rotationCycleStartedAt = item.rotationCycleStartedAt,
            rotationAvailableAt = item.rotationAvailableAt,
            lastOutcomeAt = item.lastOutcomeAt,
            lastRotationCompletedAt = item.lastRotationCompletedAt,
            isExpanded = if (item.isExpanded) 1L else 0L,
            deleted = if (item.deleted) 1L else 0L,
            createdAt = item.createdAt,
            updatedAt = item.updatedAt,
            syncedAt = item.syncedAt,
        )
    }

    private fun DbTodoItem.toDomain() = TodoItem(
        id = id,
        parentId = parentId,
        title = title,
        icon = icon.ifBlank { DEFAULT_ICON },
        kind = runCatching { NodeKind.valueOf(kind) }.getOrDefault(NodeKind.TASK),
        explicitScheduledTimeMinutes = explicitScheduledTimeMinutes?.toInt(),
        effectiveScheduledTimeMinutes = effectiveScheduledTimeMinutes.toInt(),
        explicitScheduledDay = explicitScheduledDay?.toInt(),
        effectiveScheduledDay = effectiveScheduledDay?.toInt(),
        nextDueAt = nextDueAt,
        explicitReminderOffsetsMinutes = explicitReminderOffsetsMinutes?.let { runCatching { Json.decodeFromString<List<Int>>(it) }.getOrNull() },
        effectiveReminderOffsetsMinutes = runCatching { Json.decodeFromString<List<Int>>(effectiveReminderOffsetsMinutes) }.getOrDefault(emptyList()),
        explicitRarity = explicitRarity?.let { runCatching { TaskRarity.valueOf(it) }.getOrNull() },
        effectiveRarity = runCatching { TaskRarity.valueOf(effectiveRarity) }.getOrDefault(TaskRarity.RARE),
        explicitVanished = explicitVanished?.let { it != 0L },
        effectiveVanished = effectiveVanished != 0L,
        sortPosition = sortPosition,
        rotationCurrentChildId = rotationCurrentChildId,
        rotationCycleStartedAt = rotationCycleStartedAt,
        rotationAvailableAt = rotationAvailableAt,
        lastOutcomeAt = lastOutcomeAt,
        lastRotationCompletedAt = lastRotationCompletedAt,
        isExpanded = isExpanded != 0L,
        deleted = deleted != 0L,
        createdAt = createdAt,
        updatedAt = updatedAt,
        syncedAt = syncedAt,
    )
}
