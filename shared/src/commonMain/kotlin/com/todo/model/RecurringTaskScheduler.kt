package com.todo.model

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

object RecurringTaskScheduler {
    fun nextDueAt(
        scheduledTimeMinutes: Int,
        nowMillis: Long = Clock.System.now().toEpochMilliseconds(),
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
    ): Long {
        val now = Instant.fromEpochMilliseconds(nowMillis)
        val localNow = now.toLocalDateTime(timeZone)
        val dueToday = localNow.date.atTime(localTimeFromMinutes(scheduledTimeMinutes)).toInstant(timeZone)
        return if (dueToday <= now) {
            localNow.date.plus(1, DateTimeUnit.DAY).atTime(localTimeFromMinutes(scheduledTimeMinutes)).toInstant(timeZone)
                .toEpochMilliseconds()
        } else {
            dueToday.toEpochMilliseconds()
        }
    }

    fun advanceToNextDay(
        scheduledTimeMinutes: Int,
        fromDueAtMillis: Long,
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
    ): Long {
        val dueDate = Instant.fromEpochMilliseconds(fromDueAtMillis).toLocalDateTime(timeZone).date
        return dueDate.plus(1, DateTimeUnit.DAY).atTime(localTimeFromMinutes(scheduledTimeMinutes)).toInstant(timeZone)
            .toEpochMilliseconds()
    }

    fun rollForwardIfOverdue(
        item: TodoItem,
        nowMillis: Long = Clock.System.now().toEpochMilliseconds(),
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
    ): TodoItem {
        if (item.deleted || item.nextDueAt > nowMillis) return item
        var nextDueAt = item.nextDueAt
        while (nextDueAt <= nowMillis) {
            nextDueAt = advanceToNextDay(item.scheduledTimeMinutes, nextDueAt, timeZone)
        }
        return item.copy(nextDueAt = nextDueAt, updatedAt = nowMillis)
    }

    fun minutesFromHourMinute(hour: Int, minute: Int): Int = hour * 60 + minute

    fun localTimeFromMinutes(totalMinutes: Int): LocalTime =
        LocalTime(hour = (totalMinutes / 60) % 24, minute = totalMinutes % 60)

    fun formatEditorTime(totalMinutes: Int): String {
        val hour24 = (totalMinutes / 60) % 24
        val minute = totalMinutes % 60
        val suffix = if (hour24 < 12) "AM" else "PM"
        val hour12 = when (val h = hour24 % 12) {
            0 -> 12
            else -> h
        }
        return "%d:%02d %s".format(hour12, minute, suffix)
    }

    fun formatCountdown(
        dueAtMillis: Long,
        nowMillis: Long = Clock.System.now().toEpochMilliseconds(),
    ): String {
        val diffMillis = dueAtMillis - nowMillis
        if (diffMillis <= 0) return "due now"
        val minutes = diffMillis / 60_000
        val hours = diffMillis / 3_600_000
        val days = diffMillis / 86_400_000
        return when {
            minutes < 60 -> "${minutes.coerceAtLeast(1)}m left"
            hours < 24 -> "${hours}h left"
            hours < 48 -> "Tomorrow"
            else -> "${days}d left"
        }
    }
}
