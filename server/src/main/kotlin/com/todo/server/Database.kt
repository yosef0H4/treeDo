package com.todo.server

import org.jetbrains.exposed.v1.core.dao.id.IdTable
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

object TodoTable : IdTable<String>("todo_item") {
    override val id = varchar("id", 36).entityId()
    override val primaryKey = PrimaryKey(id)
    val title = varchar("title", 500)
    val scheduledTimeMinutes = integer("scheduled_time_minutes")
    val nextDueAt = long("next_due_at")
    val deleted = bool("deleted").default(false)
    val createdAt = long("created_at")
    val updatedAt = long("updated_at")
    val syncedAt = long("synced_at").nullable()
}

fun initDatabase(url: String = "jdbc:h2:mem:todo;DB_CLOSE_DELAY=-1") {
    Database.connect(url, driver = "org.h2.Driver")
    transaction {
        SchemaUtils.drop(TodoTable)
        SchemaUtils.create(TodoTable)
    }
}
