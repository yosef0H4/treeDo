package com.todo.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.todo.db.TodoDatabase
import com.todo.db.TodoItem as DbTodoItem
import com.todo.model.Rank
import com.todo.model.AppSettings
import com.todo.model.RankingProfile
import com.todo.model.TaskRarity
import com.todo.model.TodoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class TodoRepository(private val db: TodoDatabase) {
    companion object {
        private const val PROFILE_RANK_KEY = "profile_rank"
        private const val PROFILE_MMR_KEY = "profile_mmr"
        private const val PROFILE_UPDATED_AT_KEY = "profile_updated_at"
        private const val SETTINGS_RANK_TARGET_KEY = "settings_rank_target_mmr"
        private const val SETTINGS_UPDATED_AT_KEY = "settings_updated_at"
    }

    fun observeAll(): Flow<List<TodoItem>> =
        db.todoQueries.selectAll()
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows -> rows.map { it.toDomain() } }

    fun observeEditorItems(): Flow<List<TodoItem>> =
        db.todoQueries.selectEditorItems()
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows -> rows.map { it.toDomain() } }

    suspend fun getById(id: String): TodoItem? = withContext(Dispatchers.Default) {
        db.todoQueries.selectById(id).executeAsOneOrNull()?.toDomain()
    }

    suspend fun upsert(item: TodoItem) = withContext(Dispatchers.Default) {
        db.todoQueries.upsert(
            id = item.id,
            title = item.title,
            scheduledTimeMinutes = item.scheduledTimeMinutes.toLong(),
            nextDueAt = item.nextDueAt,
            rarity = item.rarity.name,
            deleted = if (item.deleted) 1L else 0L,
            createdAt = item.createdAt,
            updatedAt = item.updatedAt,
            syncedAt = item.syncedAt,
        )
    }

    suspend fun softDelete(id: String, now: Long) = withContext(Dispatchers.Default) {
        db.todoQueries.deleteById(now, id)
    }

    suspend fun getAllItems(): List<TodoItem> = withContext(Dispatchers.Default) {
        db.todoQueries.selectAllIncludingDeleted().executeAsList().map { it.toDomain() }
    }

    suspend fun pendingSync(): List<TodoItem> = withContext(Dispatchers.Default) {
        db.todoQueries.pendingSync().executeAsList().map { it.toDomain() }
    }

    suspend fun markSynced(id: String, at: Long) = withContext(Dispatchers.Default) {
        db.todoQueries.markSynced(at, id)
    }

    suspend fun getSyncCursor(): Long? = withContext(Dispatchers.Default) {
        db.todoQueries.getSyncMeta("last_pulled_at").executeAsOneOrNull()?.toLongOrNull()
    }

    suspend fun setSyncCursor(ts: Long) = withContext(Dispatchers.Default) {
        db.todoQueries.upsertSyncMeta("last_pulled_at", ts.toString())
    }

    suspend fun getProfile(): RankingProfile = withContext(Dispatchers.Default) {
        val rank = db.todoQueries.getSyncMeta(PROFILE_RANK_KEY).executeAsOneOrNull()?.let {
            runCatching { Rank.valueOf(it) }.getOrNull()
        } ?: Rank.BRONZE
        val mmr = db.todoQueries.getSyncMeta(PROFILE_MMR_KEY).executeAsOneOrNull()?.toIntOrNull() ?: 0
        val updatedAt = db.todoQueries.getSyncMeta(PROFILE_UPDATED_AT_KEY).executeAsOneOrNull()?.toLongOrNull() ?: 0L
        RankingProfile(rank = rank, rankMmr = mmr, updatedAt = updatedAt)
    }

    suspend fun setProfile(profile: RankingProfile) = withContext(Dispatchers.Default) {
        db.todoQueries.upsertSyncMeta(PROFILE_RANK_KEY, profile.rank.name)
        db.todoQueries.upsertSyncMeta(PROFILE_MMR_KEY, profile.rankMmr.toString())
        db.todoQueries.upsertSyncMeta(PROFILE_UPDATED_AT_KEY, profile.updatedAt.toString())
    }

    suspend fun getSettings(): AppSettings = withContext(Dispatchers.Default) {
        val rankTarget = db.todoQueries.getSyncMeta(SETTINGS_RANK_TARGET_KEY).executeAsOneOrNull()?.toIntOrNull()
            ?: com.todo.model.DEFAULT_RANK_TARGET_MMR
        val updatedAt = db.todoQueries.getSyncMeta(SETTINGS_UPDATED_AT_KEY).executeAsOneOrNull()?.toLongOrNull() ?: 0L
        AppSettings(rankTargetMmr = rankTarget, updatedAt = updatedAt)
    }

    suspend fun setSettings(settings: AppSettings) = withContext(Dispatchers.Default) {
        db.todoQueries.upsertSyncMeta(SETTINGS_RANK_TARGET_KEY, settings.rankTargetMmr.toString())
        db.todoQueries.upsertSyncMeta(SETTINGS_UPDATED_AT_KEY, settings.updatedAt.toString())
    }

    private fun DbTodoItem.toDomain() = TodoItem(
        id = id,
        title = title,
        scheduledTimeMinutes = scheduledTimeMinutes.toInt(),
        nextDueAt = nextDueAt,
        rarity = runCatching { TaskRarity.valueOf(rarity) }.getOrDefault(TaskRarity.RARE),
        deleted = deleted != 0L,
        createdAt = createdAt,
        updatedAt = updatedAt,
        syncedAt = syncedAt,
    )
}
