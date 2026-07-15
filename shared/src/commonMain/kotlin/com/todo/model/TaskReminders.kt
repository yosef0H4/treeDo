package com.todo.model

/** Reminder periods are stored in whole minutes to match the editor's deadline precision. */
object TaskReminders {
    const val DAILY_DEFAULT_MINUTES = 15
    const val WEEKLY_DEFAULT_MINUTES = 24 * 60
    const val MONTHLY_DEFAULT_MINUTES = 7 * 24 * 60
    const val MAX_MINUTES = 365 * 24 * 60

    fun defaults(cadence: RootCadence): List<Int> = when (cadence) {
        RootCadence.DAILY -> listOf(DAILY_DEFAULT_MINUTES)
        RootCadence.WEEKLY -> listOf(WEEKLY_DEFAULT_MINUTES)
        RootCadence.MONTHLY -> listOf(MONTHLY_DEFAULT_MINUTES)
    }

    fun normalize(values: List<Int>): List<Int> = values
        .filter { it in 1..MAX_MINUTES }
        .distinct()
        .sortedDescending()

    fun format(minutes: Int): String = when {
        minutes % (7 * 24 * 60) == 0 -> "${minutes / (7 * 24 * 60)}w"
        minutes % (24 * 60) == 0 -> "${minutes / (24 * 60)}d"
        minutes % 60 == 0 -> "${minutes / 60}h"
        else -> "${minutes}m"
    }

    fun parse(raw: String): Int? {
        val match = Regex("^(\\d+)\\s*([mhdw])$", RegexOption.IGNORE_CASE).matchEntire(raw.trim()) ?: return null
        val amount = match.groupValues[1].toLongOrNull() ?: return null
        val multiplier = when (match.groupValues[2].lowercase()) {
            "m" -> 1L
            "h" -> 60L
            "d" -> 24L * 60L
            else -> 7L * 24L * 60L
        }
        return (amount * multiplier).takeIf { it in 1L..MAX_MINUTES.toLong() }?.toInt()
    }
}
