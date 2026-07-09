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
import kotlin.time.Clock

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
        val profile = repo.getProfile()
        val settings = repo.getSettings()
        if (pending.isEmpty() && profile.updatedAt == 0L && settings.updatedAt == 0L) return
        val now = Clock.System.now().toEpochMilliseconds()
        client.post("$baseUrl/sync/push") {
            contentType(ContentType.Application.Json)
            setBody(SyncPushRequest(pending, profile, settings))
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
        response.profile?.let { remoteProfile ->
            val localProfile = repo.getProfile()
            if (remoteProfile.updatedAt > localProfile.updatedAt) {
                repo.setProfile(remoteProfile)
            }
        }
        response.settings?.let { remoteSettings ->
            val localSettings = repo.getSettings()
            if (remoteSettings.updatedAt > localSettings.updatedAt) {
                repo.setSettings(remoteSettings)
            }
        }
        repo.setSyncCursor(response.serverTime)
    }
}
