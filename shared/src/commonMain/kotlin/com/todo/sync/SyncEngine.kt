package com.todo.sync

import com.todo.model.SyncPullResponse
import com.todo.model.SyncPushRequest
import com.todo.model.TodoItem
import com.todo.repository.TodoRepository
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.datetime.Clock

class SyncEngine(
    private val repo: TodoRepository,
    private val client: HttpClient,
    private val baseUrl: String,
) : Syncer {
    override suspend fun sync() {
        push()
        pull()
    }

    private suspend fun push() {
        val pending = repo.pendingSync()
        if (pending.isEmpty()) return
        val now = Clock.System.now().toEpochMilliseconds()
        client.post("$baseUrl/sync/push") {
            contentType(ContentType.Application.Json)
            setBody(SyncPushRequest(pending))
        }
        pending.forEach { repo.markSynced(it.id, now) }
    }

    private suspend fun pull() {
        val since = repo.getSyncCursor() ?: 0L
        val response: SyncPullResponse = client.get("$baseUrl/sync/pull") {
            parameter("since", since)
        }.body()
        for (remote in response.items) {
            val local = repo.getById(remote.id)
            // Last-write-wins: keep whichever has the larger updatedAt
            if (local == null || remote.updatedAt > local.updatedAt) {
                repo.upsert(remote.copy(syncedAt = response.serverTime))
            }
        }
        repo.setSyncCursor(response.serverTime)
    }
}
