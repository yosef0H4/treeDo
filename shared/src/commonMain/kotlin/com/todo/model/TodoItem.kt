package com.todo.model

import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

@Serializable
data class TodoItem(
    val id: String,
    val title: String,
    val notes: String = "",
    val done: Boolean = false,
    val deleted: Boolean = false,
    val createdAt: Long = Clock.System.now().toEpochMilliseconds(),
    val updatedAt: Long = Clock.System.now().toEpochMilliseconds(),
    val syncedAt: Long? = null,
)

@Serializable
data class SyncPushRequest(val items: List<TodoItem>)

@Serializable
data class SyncPullResponse(val items: List<TodoItem>, val serverTime: Long)
