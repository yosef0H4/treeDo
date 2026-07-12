package com.todo.server

import org.jetbrains.exposed.v1.core.dao.id.IdTable
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

object TodoTable : IdTable<String>("todo_item") {
    override val id = varchar("id", 36).entityId()
    override val primaryKey = PrimaryKey(id)
    val parentId = varchar("parent_id", 36).nullable()
    val title = varchar("title", 500)
    val kind = varchar("kind", 32)
    val explicitScheduledTimeMinutes = integer("explicit_scheduled_time_minutes").nullable()
    val effectiveScheduledTimeMinutes = integer("effective_scheduled_time_minutes")
    val explicitScheduledDay = integer("explicit_scheduled_day").nullable()
    val effectiveScheduledDay = integer("effective_scheduled_day").nullable()
    val nextDueAt = long("next_due_at").nullable()
    val explicitRarity = varchar("explicit_rarity", 32).nullable()
    val effectiveRarity = varchar("effective_rarity", 32).default("RARE")
    val explicitVanished = bool("explicit_vanished").nullable()
    val effectiveVanished = bool("effective_vanished").default(false)
    val sortPosition = long("sort_position").nullable()
    val rotationCurrentChildId = varchar("rotation_current_child_id", 36).nullable()
    val rotationCycleStartedAt = long("rotation_cycle_started_at").nullable()
    val rotationAvailableAt = long("rotation_available_at").nullable()
    val lastOutcomeAt = long("last_outcome_at").nullable()
    val lastRotationCompletedAt = long("last_rotation_completed_at").nullable()
    val isExpanded = bool("is_expanded").default(false)
    val deleted = bool("deleted").default(false)
    val createdAt = long("created_at")
    val updatedAt = long("updated_at")
    val syncedAt = long("synced_at").nullable()
}

object ProfileTable : IdTable<String>("ranking_profile") {
    override val id = varchar("id", 32).entityId()
    override val primaryKey = PrimaryKey(id)
    val rank = varchar("rank", 32)
    val rankMmr = integer("rank_mmr")
    val updatedAt = long("updated_at")
}

object SettingsTable : IdTable<String>("app_settings") {
    override val id = varchar("id", 32).entityId()
    override val primaryKey = PrimaryKey(id)
    val rankTargetMmr = integer("rank_target_mmr")
    val updatedAt = long("updated_at")
}

fun initDatabase(url: String = "jdbc:h2:mem:todo;DB_CLOSE_DELAY=-1") {
    Database.connect(url, driver = "org.h2.Driver")
    transaction {
        SchemaUtils.drop(TodoTable, ProfileTable, SettingsTable)
        SchemaUtils.create(TodoTable, ProfileTable, SettingsTable)
    }
}
