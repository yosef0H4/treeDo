package com.todo.server

import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.routing.routing
import kotlinx.serialization.json.Json

fun main() {
    initDatabase("jdbc:h2:file:./todo-server;DB_CLOSE_DELAY=-1")
    embeddedServer(Netty, port = 8080, module = { todoModule() }).start(wait = true)
}

fun io.ktor.server.application.Application.todoModule() {
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }
    install(CallLogging)
    routing {
        syncRoutes()
    }
}
