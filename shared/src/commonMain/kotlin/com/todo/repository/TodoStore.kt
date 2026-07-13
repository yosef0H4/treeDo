package com.todo.repository

import com.todo.model.AppSettings
import com.todo.model.RankingProfile
import com.todo.model.TodoItem
import kotlinx.coroutines.flow.Flow

interface TodoStore {
    fun observeItems(): Flow<List<TodoItem>>
    suspend fun getById(id: String): TodoItem?
    suspend fun replaceAll(items: List<TodoItem>)
    suspend fun upsert(item: TodoItem)
    suspend fun softDeleteSubtree(id: String, now: Long)
    suspend fun getAllItems(): List<TodoItem>
    suspend fun pendingSync(): List<TodoItem>
    suspend fun markSynced(id: String, at: Long)
    suspend fun getSyncCursor(): Long?
    suspend fun setSyncCursor(ts: Long)
    suspend fun getProfile(): RankingProfile
    suspend fun setProfile(profile: RankingProfile)
    suspend fun getSettings(): AppSettings
    suspend fun setSettings(settings: AppSettings)
    suspend fun getLastQuickAddParentId(): String?
    suspend fun setLastQuickAddParentId(id: String)
    suspend fun ensureDayRoot()
}
