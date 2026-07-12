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
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

fun Routing.syncRoutes() {
    route("/sync") {
        post("/push") {
            val req = call.receive<SyncPushRequest>()
            val serverTime = Clock.System.now().toEpochMilliseconds()
            transaction {
                for (item in req.items) {
                    val existing = TodoTable.selectAll().where { TodoTable.id eq item.id }.singleOrNull()
                    if (existing == null) {
                        TodoTable.insert {
                            it[id] = item.id
                            it[parentId] = item.parentId
                            it[title] = item.title
                            it[kind] = item.kind.name
                            it[explicitScheduledTimeMinutes] = item.explicitScheduledTimeMinutes
                            it[effectiveScheduledTimeMinutes] = item.effectiveScheduledTimeMinutes
                            it[explicitScheduledDay] = item.explicitScheduledDay
                            it[effectiveScheduledDay] = item.effectiveScheduledDay
                            it[nextDueAt] = item.nextDueAt
                            it[explicitRarity] = item.explicitRarity?.name
                            it[effectiveRarity] = item.effectiveRarity.name
                            it[explicitVanished] = item.explicitVanished
                            it[effectiveVanished] = item.effectiveVanished
                            it[sortPosition] = item.sortPosition
                            it[rotationCurrentChildId] = item.rotationCurrentChildId
                            it[rotationCycleStartedAt] = item.rotationCycleStartedAt
                            it[rotationAvailableAt] = item.rotationAvailableAt
                            it[lastOutcomeAt] = item.lastOutcomeAt
                            it[lastRotationCompletedAt] = item.lastRotationCompletedAt
                            it[isExpanded] = item.isExpanded
                            it[deleted] = item.deleted
                            it[createdAt] = item.createdAt
                            it[updatedAt] = item.updatedAt
                            it[syncedAt] = serverTime
                        }
                    } else if (item.updatedAt > existing[TodoTable.updatedAt]) {
                        TodoTable.update({ TodoTable.id eq item.id }) {
                            it[parentId] = item.parentId
                            it[title] = item.title
                            it[kind] = item.kind.name
                            it[explicitScheduledTimeMinutes] = item.explicitScheduledTimeMinutes
                            it[effectiveScheduledTimeMinutes] = item.effectiveScheduledTimeMinutes
                            it[explicitScheduledDay] = item.explicitScheduledDay
                            it[effectiveScheduledDay] = item.effectiveScheduledDay
                            it[nextDueAt] = item.nextDueAt
                            it[explicitRarity] = item.explicitRarity?.name
                            it[effectiveRarity] = item.effectiveRarity.name
                            it[explicitVanished] = item.explicitVanished
                            it[effectiveVanished] = item.effectiveVanished
                            it[sortPosition] = item.sortPosition
                            it[rotationCurrentChildId] = item.rotationCurrentChildId
                            it[rotationCycleStartedAt] = item.rotationCycleStartedAt
                            it[rotationAvailableAt] = item.rotationAvailableAt
                            it[lastOutcomeAt] = item.lastOutcomeAt
                            it[lastRotationCompletedAt] = item.lastRotationCompletedAt
                            it[isExpanded] = item.isExpanded
                            it[deleted] = item.deleted
                            it[updatedAt] = item.updatedAt
                            it[syncedAt] = serverTime
                        }
                    }
                }
                req.profile?.let { profile ->
                    val existing = ProfileTable.selectAll().where { ProfileTable.id eq "main" }.singleOrNull()
                    if (existing == null) {
                        ProfileTable.insert {
                            it[id] = "main"
                            it[rank] = profile.rank.name
                            it[rankMmr] = profile.rankMmr
                            it[updatedAt] = profile.updatedAt
                        }
                    } else if (profile.updatedAt > existing[ProfileTable.updatedAt]) {
                        ProfileTable.update({ ProfileTable.id eq "main" }) {
                            it[rank] = profile.rank.name
                            it[rankMmr] = profile.rankMmr
                            it[updatedAt] = profile.updatedAt
                        }
                    }
                }
                req.settings?.let { settings ->
                    val existing = SettingsTable.selectAll().where { SettingsTable.id eq "main" }.singleOrNull()
                    if (existing == null) {
                        SettingsTable.insert {
                            it[id] = "main"
                            it[rankTargetMmr] = settings.rankTargetMmr
                            it[updatedAt] = settings.updatedAt
                        }
                    } else if (settings.updatedAt > existing[SettingsTable.updatedAt]) {
                        SettingsTable.update({ SettingsTable.id eq "main" }) {
                            it[rankTargetMmr] = settings.rankTargetMmr
                            it[updatedAt] = settings.updatedAt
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
                val items = TodoTable.selectAll()
                    .where { TodoTable.updatedAt greater since }
                    .map {
                        TodoItem(
                            id = it[TodoTable.id].value,
                            parentId = it[TodoTable.parentId],
                            title = it[TodoTable.title],
                            kind = NodeKind.valueOf(it[TodoTable.kind]),
                            explicitScheduledTimeMinutes = it[TodoTable.explicitScheduledTimeMinutes],
                            effectiveScheduledTimeMinutes = it[TodoTable.effectiveScheduledTimeMinutes],
                            explicitScheduledDay = it[TodoTable.explicitScheduledDay],
                            effectiveScheduledDay = it[TodoTable.effectiveScheduledDay],
                            nextDueAt = it[TodoTable.nextDueAt],
                            explicitRarity = it[TodoTable.explicitRarity]?.let(TaskRarity::valueOf),
                            effectiveRarity = TaskRarity.valueOf(it[TodoTable.effectiveRarity]),
                            explicitVanished = it[TodoTable.explicitVanished],
                            effectiveVanished = it[TodoTable.effectiveVanished],
                            sortPosition = it[TodoTable.sortPosition],
                            rotationCurrentChildId = it[TodoTable.rotationCurrentChildId],
                            rotationCycleStartedAt = it[TodoTable.rotationCycleStartedAt],
                            rotationAvailableAt = it[TodoTable.rotationAvailableAt],
                            lastOutcomeAt = it[TodoTable.lastOutcomeAt],
                            lastRotationCompletedAt = it[TodoTable.lastRotationCompletedAt],
                            isExpanded = it[TodoTable.isExpanded],
                            deleted = it[TodoTable.deleted],
                            createdAt = it[TodoTable.createdAt],
                            updatedAt = it[TodoTable.updatedAt],
                            syncedAt = it[TodoTable.syncedAt],
                        )
                    }
                val profile = ProfileTable.selectAll().where { ProfileTable.id eq "main" }.singleOrNull()?.let {
                    RankingProfile(
                        rank = Rank.valueOf(it[ProfileTable.rank]),
                        rankMmr = it[ProfileTable.rankMmr],
                        updatedAt = it[ProfileTable.updatedAt],
                    )
                }
                val settings = SettingsTable.selectAll().where { SettingsTable.id eq "main" }.singleOrNull()?.let {
                    AppSettings(
                        rankTargetMmr = it[SettingsTable.rankTargetMmr],
                        updatedAt = it[SettingsTable.updatedAt],
                    )
                }
                Triple(items, profile, settings)
            }
            call.respond(SyncPullResponse(items.first, items.second, items.third, serverTime))
        }
    }

    get("/health") {
        call.respond(mapOf("status" to "ok"))
    }
}
