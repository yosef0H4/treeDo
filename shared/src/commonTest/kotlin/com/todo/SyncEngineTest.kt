package com.todo

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.todo.db.TodoDatabase
import com.todo.model.Rank
import com.todo.model.AppSettings
import com.todo.model.RankingProfile
import com.todo.model.SyncPullResponse
import com.todo.model.TaskRarity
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
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class SyncEngineTest {
    @Test
    fun pullReplacesLocalWithRemoteWhenRemoteNewer() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        TodoDatabase.Schema.create(driver)
        val repo = TodoRepository(TodoDatabase(driver))
        repo.upsert(TodoItem(id = "x", title = "Old", scheduledTimeMinutes = 60, nextDueAt = 1000, rarity = TaskRarity.COMMON, createdAt = 1, updatedAt = 1))
        val json = Json { ignoreUnknownKeys = true }
        val client = HttpClient(MockEngine) {
            install(ContentNegotiation) { json(json) }
            engine {
                addHandler { request ->
                    if (request.url.encodedPath.contains("/pull")) {
                        respond(
                            json.encodeToString(
                                SyncPullResponse.serializer(),
                                SyncPullResponse(
                                    items = listOf(TodoItem(id = "x", title = "New", scheduledTimeMinutes = 120, nextDueAt = 2000, rarity = TaskRarity.MYTHIC, createdAt = 1, updatedAt = 2)),
                                    profile = RankingProfile(rank = Rank.SILVER, rankMmr = 12, updatedAt = 3),
                                    settings = AppSettings(rankTargetMmr = 9000, updatedAt = 5),
                                    serverTime = 4,
                                ),
                            ),
                            HttpStatusCode.OK,
                            headers = io.ktor.http.headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                        )
                    } else {
                        respond("", HttpStatusCode.OK)
                    }
                }
            }
        }

        SyncEngine(repo, client, "http://test").sync()

        assertEquals("New", repo.getById("x")?.title)
        assertEquals(TaskRarity.MYTHIC, repo.getById("x")?.rarity)
        assertEquals(Rank.SILVER, repo.getProfile().rank)
        assertEquals(9000, repo.getSettings().rankTargetMmr)
    }
}
