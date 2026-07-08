package com.todo

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.todo.db.TodoDatabase
import com.todo.model.SyncPullResponse
import com.todo.model.SyncPushRequest
import com.todo.model.TodoItem
import com.todo.repository.TodoRepository
import com.todo.sync.SyncEngine
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

private val json = Json { ignoreUnknownKeys = true }

class SyncEngineTest {

    private fun makeRepo(): TodoRepository {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        TodoDatabase.Schema.create(driver)
        return TodoRepository(TodoDatabase(driver))
    }

    @Test
    fun `push sends pending items and marks them synced`() = runTest {
        val repo = makeRepo()
        repo.upsert(TodoItem(id = "a", title = "Task A", createdAt = 1000L, updatedAt = 1000L))

        var capturedBody: String? = null
        val engine = MockEngine { request ->
            if (request.url.encodedPath == "/sync/push") {
                capturedBody = request.body.toString()
                respond("", HttpStatusCode.OK)
            } else {
                val pullResp = SyncPullResponse(emptyList(), 9999L)
                respond(
                    json.encodeToString(pullResp),
                    HttpStatusCode.OK,
                    headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            }
        }
        val client = HttpClient(engine) {
            install(ContentNegotiation) { json(json) }
        }
        val syncEngine = SyncEngine(repo, client, "http://localhost")
        syncEngine.sync()

        val pending = repo.pendingSync()
        assertEquals(0, pending.size) // all marked synced
    }

    @Test
    fun `pull applies remote items with LWW`() = runTest {
        val repo = makeRepo()
        // Local item at updatedAt=1000
        repo.upsert(TodoItem(id = "b", title = "Local", createdAt = 500L, updatedAt = 1000L))

        val remoteNewer = TodoItem(id = "b", title = "Remote newer", createdAt = 500L, updatedAt = 2000L)
        val pullResp = SyncPullResponse(listOf(remoteNewer), 3000L)

        val engine = MockEngine { request ->
            if (request.url.encodedPath == "/sync/push") {
                respond("", HttpStatusCode.OK)
            } else {
                respond(
                    json.encodeToString(pullResp),
                    HttpStatusCode.OK,
                    headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            }
        }
        val client = HttpClient(engine) { install(ContentNegotiation) { json(json) } }
        val syncEngine = SyncEngine(repo, client, "http://localhost")
        syncEngine.sync()

        val item = repo.getById("b")
        assertNotNull(item)
        assertEquals("Remote newer", item.title)
        assertEquals(3000L, repo.getSyncCursor())
    }

    @Test
    fun `pull keeps local when local is newer`() = runTest {
        val repo = makeRepo()
        repo.upsert(TodoItem(id = "c", title = "Local newer", createdAt = 500L, updatedAt = 5000L))

        val remoteOlder = TodoItem(id = "c", title = "Remote older", createdAt = 500L, updatedAt = 1000L)
        val pullResp = SyncPullResponse(listOf(remoteOlder), 6000L)

        val engine = MockEngine { request ->
            if (request.url.encodedPath == "/sync/push") {
                respond("", HttpStatusCode.OK)
            } else {
                respond(
                    json.encodeToString(pullResp),
                    HttpStatusCode.OK,
                    headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            }
        }
        val client = HttpClient(engine) { install(ContentNegotiation) { json(json) } }
        SyncEngine(repo, client, "http://localhost").sync()

        assertEquals("Local newer", repo.getById("c")?.title)
    }
}
