package com.todo.server

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Routing
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlin.time.Clock
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert

fun Routing.syncRoutes() {
    route("/sync") {
        post("/push") {
            val req = call.receive<SyncPushRequest>()
            val serverTime = Clock.System.now().toEpochMilliseconds()
            transaction {
                for (item in req.items) {
                    val existing = TodoTable.selectAll()
                        .where { TodoTable.id eq item.id }
                        .singleOrNull()
                    if (existing == null) {
                        TodoTable.insert {
                            it[id] = item.id
                            it[title] = item.title
                            it[notes] = item.notes
                            it[done] = item.done
                            it[deleted] = item.deleted
                            it[createdAt] = item.createdAt
                            it[updatedAt] = item.updatedAt
                            it[syncedAt] = serverTime
                        }
                    } else {
                        // LWW: only overwrite if incoming is newer
                        if (item.updatedAt > existing[TodoTable.updatedAt]) {
                            TodoTable.update({ TodoTable.id eq item.id }) {
                                it[title] = item.title
                                it[notes] = item.notes
                                it[done] = item.done
                                it[deleted] = item.deleted
                                it[updatedAt] = item.updatedAt
                                it[syncedAt] = serverTime
                            }
                        }
                    }
                }
            }
            call.respond(HttpStatusCode.OK)
        }

        get("/pull") {
            val since = call.request.queryParameters["since"]?.toLongOrNull() ?: 0L
            val serverTime = Clock.System.now().toEpochMilliseconds()
            val items = transaction {
                TodoTable.selectAll()
                    .where { TodoTable.updatedAt greater since }
                    .map {
                        TodoItem(
                            id = it[TodoTable.id].value,
                            title = it[TodoTable.title],
                            notes = it[TodoTable.notes],
                            done = it[TodoTable.done],
                            deleted = it[TodoTable.deleted],
                            createdAt = it[TodoTable.createdAt],
                            updatedAt = it[TodoTable.updatedAt],
                            syncedAt = it[TodoTable.syncedAt],
                        )
                    }
            }
            call.respond(SyncPullResponse(items, serverTime))
        }
    }

    get("/health") {
        call.respond(mapOf("status" to "ok"))
    }
}
