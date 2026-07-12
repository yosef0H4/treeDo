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
import com.todo.model.Rank
import com.todo.model.RankingProfile
import com.todo.model.TaskRarity
import com.todo.model.TaskTree
import com.todo.model.TodoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlin.time.Clock

class TodoRepository(private val db: TodoDatabase) : TodoStore {
    companion object {
        private const val PROFILE_RANK_KEY = "profile_rank"
        private const val PROFILE_MMR_KEY = "profile_mmr"
        private const val PROFILE_UPDATED_AT_KEY = "profile_updated_at"
        private const val SETTINGS_RANK_TARGET_KEY = "settings_rank_target_mmr"
        private const val SETTINGS_UPDATED_AT_KEY = "settings_updated_at"
    }

    override fun observeItems(): Flow<List<TodoItem>> =
        db.todoQueries.selectActiveItems()
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows -> TaskTree.ensureRoots(rows.map { it.toDomain() }) }

    override suspend fun getById(id: String): TodoItem? = withContext(Dispatchers.Default) {
        db.todoQueries.selectById(id).executeAsOneOrNull()?.toDomain()
    }

    override suspend fun replaceAll(items: List<TodoItem>) = withContext(Dispatchers.Default) {
        db.transaction {
            items.forEach { upsertRaw(it) }
        }
    }

    override suspend fun upsert(item: TodoItem) = withContext(Dispatchers.Default) {
        val current = TaskTree.ensureRoots(getAllItems())
        val parent = item.parentId?.let { id -> current.firstOrNull { it.id == id && !it.deleted } }
        if (parent?.kind == NodeKind.TASK) return@withContext
        if (item.kind == NodeKind.TASK && current.any { it.parentId == item.id && !it.deleted }) return@withContext
        if (TaskTree.hasSiblingTitle(current, item.parentId, item.title, excludingId = item.id)) return@withContext
        val merged = current.filterNot { it.id == item.id } + item
        val recomputed = TaskTree.recompute(merged)
        recomputed.forEach { upsertRaw(it) }
    }

    override suspend fun softDeleteSubtree(id: String, now: Long) = withContext(Dispatchers.Default) {
        val current = TaskTree.ensureRoots(getAllItems())
        val ids = TaskTree.subtreeIds(current, id)
        current.forEach { item ->
            if (item.id in ids) {
                upsertRaw(item.copy(deleted = true, updatedAt = now))
            }
        }
        val parentId = current.firstOrNull { it.id == id }?.parentId
        val survivors = current.filter { it.id !in ids }.map { if (it.id == parentId) it.copy(updatedAt = now) else it }
        TaskTree.recompute(survivors).forEach { upsertRaw(it) }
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
        val updatedAt = db.todoQueries.getSyncMeta(SETTINGS_UPDATED_AT_KEY).executeAsOneOrNull()?.toLongOrNull() ?: 0L
        AppSettings(rankTargetMmr = rankTarget, updatedAt = updatedAt)
    }

    override suspend fun setSettings(settings: AppSettings): Unit = withContext(Dispatchers.Default) {
        db.todoQueries.upsertSyncMeta(SETTINGS_RANK_TARGET_KEY, settings.rankTargetMmr.toString())
        db.todoQueries.upsertSyncMeta(SETTINGS_UPDATED_AT_KEY, settings.updatedAt.toString())
    }

    override suspend fun ensureDayRoot() = withContext(Dispatchers.Default) {
        val now = Clock.System.now().toEpochMilliseconds()
        val items = db.todoQueries.selectAllIncludingDeleted().executeAsList().map { it.toDomain() }
        val ensured = TaskTree.ensureRoots(items, now)
        ensured.forEach { upsertRaw(it) }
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
