package com.todo.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.todo.db.TodoDatabase
import com.todo.db.TodoItem as DbTodoItem
import com.todo.model.TodoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class TodoRepository(private val db: TodoDatabase) {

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

    private fun DbTodoItem.toDomain() = TodoItem(
        id = id,
        title = title,
        scheduledTimeMinutes = scheduledTimeMinutes.toInt(),
        nextDueAt = nextDueAt,
        deleted = deleted != 0L,
        createdAt = createdAt,
        updatedAt = updatedAt,
        syncedAt = syncedAt,
    )
}
