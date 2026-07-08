package com.todo.server

import kotlinx.serialization.Serializable

@Serializable
data class TodoItem(
    val id: String,
    val title: String,
    val scheduledTimeMinutes: Int,
    val nextDueAt: Long,
    val deleted: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val syncedAt: Long? = null,
)

@Serializable
data class SyncPushRequest(val items: List<TodoItem>)

@Serializable
data class SyncPullResponse(val items: List<TodoItem>, val serverTime: Long)
