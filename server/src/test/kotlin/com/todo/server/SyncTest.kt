package com.todo.server

import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SyncTest {

    @BeforeTest
    fun setup() {
        initDatabase("jdbc:h2:mem:test_${System.nanoTime()};DB_CLOSE_DELAY=-1")
    }

    private fun appTest(block: suspend io.ktor.server.testing.ApplicationTestBuilder.() -> Unit) =
        testApplication {
            application { todoModule() }
            val client = createClient {
                install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            }
            block()
        }

    @Test
    fun `health endpoint returns ok`() = testApplication {
        application { todoModule() }
        val response = client.get("/health")
        assertEquals(HttpStatusCode.OK, response.status)
    }

    @Test
    fun `push then pull round trip`() = testApplication {
        application { todoModule() }
        val c = createClient { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }

        val item = TodoItem(id = "test-1", title = "Round trip", createdAt = 1000L, updatedAt = 1000L)
        val pushResp = c.post("/sync/push") {
            contentType(ContentType.Application.Json)
            setBody(SyncPushRequest(listOf(item)))
        }
        assertEquals(HttpStatusCode.OK, pushResp.status)

        val pullResp: SyncPullResponse = c.get("/sync/pull") {
            parameter("since", 0)
        }.body()
        assertEquals(1, pullResp.items.size)
        assertEquals("Round trip", pullResp.items[0].title)
        assertTrue(pullResp.serverTime > 0)
    }

    @Test
    fun `push LWW keeps newer on conflict`() = testApplication {
        application { todoModule() }
        val c = createClient { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }

        val v1 = TodoItem(id = "conflict", title = "Old", createdAt = 500L, updatedAt = 1000L)
        val v2 = TodoItem(id = "conflict", title = "New", createdAt = 500L, updatedAt = 2000L)
        c.post("/sync/push") {
            contentType(ContentType.Application.Json)
            setBody(SyncPushRequest(listOf(v1)))
        }
        c.post("/sync/push") {
            contentType(ContentType.Application.Json)
            setBody(SyncPushRequest(listOf(v2)))
        }

        val pull: SyncPullResponse = c.get("/sync/pull") { parameter("since", 0) }.body()
        assertEquals("New", pull.items.first { it.id == "conflict" }.title)
    }

    @Test
    fun `push older does not overwrite newer on server`() = testApplication {
        application { todoModule() }
        val c = createClient { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }

        val newer = TodoItem(id = "lww", title = "Newer", createdAt = 500L, updatedAt = 3000L)
        val older = TodoItem(id = "lww", title = "Older", createdAt = 500L, updatedAt = 1000L)
        c.post("/sync/push") {
            contentType(ContentType.Application.Json)
            setBody(SyncPushRequest(listOf(newer)))
        }
        c.post("/sync/push") {
            contentType(ContentType.Application.Json)
            setBody(SyncPushRequest(listOf(older)))
        }

        val pull: SyncPullResponse = c.get("/sync/pull") { parameter("since", 0) }.body()
        assertEquals("Newer", pull.items.first { it.id == "lww" }.title)
    }

    @Test
    fun `tombstone delete propagates via pull`() = testApplication {
        application { todoModule() }
        val c = createClient { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }

        val item = TodoItem(id = "del", title = "Delete me", createdAt = 100L, updatedAt = 100L)
        c.post("/sync/push") {
            contentType(ContentType.Application.Json)
            setBody(SyncPushRequest(listOf(item)))
        }
        val deleted = item.copy(deleted = true, updatedAt = 200L)
        c.post("/sync/push") {
            contentType(ContentType.Application.Json)
            setBody(SyncPushRequest(listOf(deleted)))
        }

        val pull: SyncPullResponse = c.get("/sync/pull") { parameter("since", 0) }.body()
        assertTrue(pull.items.first { it.id == "del" }.deleted)
    }
}
