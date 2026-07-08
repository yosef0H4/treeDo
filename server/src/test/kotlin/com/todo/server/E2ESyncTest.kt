package com.todo.server

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.todo.db.TodoDatabase
import com.todo.model.TodoItem as SharedTodoItem
import com.todo.repository.TodoRepository
import com.todo.sync.SyncEngine
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.netty.NettyApplicationEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class E2ESyncTest {

    private lateinit var server: EmbeddedServer<NettyApplicationEngine, NettyApplicationEngine.Configuration>
    private val port = 18080

    @BeforeTest
    fun startServer() {
        initDatabase("jdbc:h2:mem:e2e_${System.nanoTime()};DB_CLOSE_DELAY=-1")
        server = embeddedServer(Netty, port = port) { todoModule() }.start(wait = false)
        runBlocking { delay(200) } // let server bind
    }

    @AfterTest
    fun stopServer() {
        server.stop(100, 100)
    }

    private fun makeRepo(): TodoRepository {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        TodoDatabase.Schema.create(driver)
        return TodoRepository(TodoDatabase(driver))
    }

    private fun makeSyncEngine(repo: TodoRepository): SyncEngine {
        val client = HttpClient(CIO) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        }
        return SyncEngine(repo, client, "http://localhost:$port")
    }

    @Test
    fun `edit on client A appears on client B after sync`() = runBlocking {
        val repoA = makeRepo()
        val repoB = makeRepo()
        val syncA = makeSyncEngine(repoA)
        val syncB = makeSyncEngine(repoB)

        // Client A creates an item and syncs up
        val now = System.currentTimeMillis()
        repoA.upsert(SharedTodoItem(id = "e2e-1", title = "From A", createdAt = now, updatedAt = now))
        syncA.sync()

        // Client B has never seen it; after sync it should appear
        syncB.sync()

        val itemOnB = repoB.getById("e2e-1")
        assertNotNull(itemOnB)
        assertEquals("From A", itemOnB.title)
    }

    @Test
    fun `delete tombstone propagates from A to B`() = runBlocking {
        val repoA = makeRepo()
        val repoB = makeRepo()
        val syncA = makeSyncEngine(repoA)
        val syncB = makeSyncEngine(repoB)

        val now = System.currentTimeMillis()
        repoA.upsert(SharedTodoItem(id = "e2e-del", title = "Delete me", createdAt = now, updatedAt = now))
        syncA.sync()
        syncB.sync()

        // A deletes; B should see tombstone after re-sync
        repoA.softDelete("e2e-del", now + 100)
        syncA.sync()
        syncB.sync()

        val itemOnB = repoB.getById("e2e-del")
        assertNotNull(itemOnB)
        assertEquals(true, itemOnB.deleted)
    }
}
