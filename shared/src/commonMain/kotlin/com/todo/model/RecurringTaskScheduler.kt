package com.todo.model

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

enum class DeadlineUrgency {
    CALM,
    READY,
    CAUTION,
    WARNING,
    DANGER,
}

object RecurringTaskScheduler {
    /**
     * Communicates deadline pressure without introducing clock-time UI. The thresholds are
     * intentionally broad enough that a task becomes more visually urgent as its deadline
     * approaches: green at 24 hours, yellow at 12, orange at 6, and red in the final hour.
     */
    fun deadlineUrgency(dueAtMillis: Long, nowMillis: Long = Clock.System.now().toEpochMilliseconds()): DeadlineUrgency {
        val remainingMillis = dueAtMillis - nowMillis
        return when {
            remainingMillis <= 60 * 60 * 1_000L -> DeadlineUrgency.DANGER
            remainingMillis <= 6 * 60 * 60 * 1_000L -> DeadlineUrgency.WARNING
            remainingMillis <= 12 * 60 * 60 * 1_000L -> DeadlineUrgency.CAUTION
            remainingMillis <= 24 * 60 * 60 * 1_000L -> DeadlineUrgency.READY
            else -> DeadlineUrgency.CALM
        }
    }

    fun nextDueAt(cadence: RootCadence, scheduledDay: Int?, scheduledTimeMinutes: Int, nowMillis: Long = Clock.System.now().toEpochMilliseconds(), timeZone: TimeZone = TimeZone.currentSystemDefault()): Long {
        val now = Instant.fromEpochMilliseconds(nowMillis)
        val localNow = now.toLocalDateTime(timeZone)
        fun at(date: LocalDate) = date.atTime(localTimeFromMinutes(scheduledTimeMinutes)).toInstant(timeZone).toEpochMilliseconds()
        return when (cadence) {
            RootCadence.DAILY -> nextDueAt(scheduledTimeMinutes, nowMillis, timeZone)
            RootCadence.WEEKLY -> {
                val target = DayOfWeek.entries[(scheduledDay ?: 1).coerceIn(1, 7) - 1]
                var date = localNow.date
                while (date.dayOfWeek != target || at(date) <= nowMillis) date = date.plus(1, DateTimeUnit.DAY)
                at(date)
            }
            RootCadence.MONTHLY -> {
                val target = (scheduledDay ?: 1).coerceIn(1, 31)
                var date = dateInMonth(localNow.date.year, localNow.date.month, target)
                if (at(date) <= nowMillis) {
                    val next = localNow.date.plus(1, DateTimeUnit.MONTH)
                    date = dateInMonth(next.year, next.month, target)
                }
                at(date)
            }
        }
    }

    fun advance(cadence: RootCadence, scheduledDay: Int?, scheduledTimeMinutes: Int, fromDueAtMillis: Long, timeZone: TimeZone = TimeZone.currentSystemDefault()): Long {
        val date = Instant.fromEpochMilliseconds(fromDueAtMillis).toLocalDateTime(timeZone).date
        return when (cadence) {
            RootCadence.DAILY -> advanceToNextDay(scheduledTimeMinutes, fromDueAtMillis, timeZone)
            RootCadence.WEEKLY -> date.plus(7, DateTimeUnit.DAY).atTime(localTimeFromMinutes(scheduledTimeMinutes)).toInstant(timeZone).toEpochMilliseconds()
            RootCadence.MONTHLY -> {
                val next = date.plus(1, DateTimeUnit.MONTH)
                dateInMonth(next.year, next.month, (scheduledDay ?: date.day).coerceIn(1, 31))
                    .atTime(localTimeFromMinutes(scheduledTimeMinutes)).toInstant(timeZone).toEpochMilliseconds()
            }
        }
    }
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
        val dueAt = item.nextDueAt ?: return item
        if (item.deleted || dueAt > nowMillis) return item
        var nextDueAt = dueAt
        while (nextDueAt <= nowMillis) {
            nextDueAt = advanceToNextDay(item.effectiveScheduledTimeMinutes, nextDueAt, timeZone)
        }
        return item.copy(nextDueAt = nextDueAt, updatedAt = nowMillis)
    }

    private fun dateInMonth(year: Int, month: Month, targetDay: Int): LocalDate {
        var date = LocalDate(year, month, 1)
        val nextMonth = date.plus(1, DateTimeUnit.MONTH)
        val last = nextMonth.plus(-1, DateTimeUnit.DAY).day
        return LocalDate(year, month, targetDay.coerceAtMost(last))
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
        val minuteText = minute.toString().padStart(2, '0')
        return "$hour12:$minuteText $suffix"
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
