package com.todo

import com.todo.model.DeadlineUrgency
import com.todo.model.RecurringTaskScheduler
import kotlin.test.Test
import kotlin.test.assertEquals

class DeadlineUrgencyTest {
    private val now = 1_000_000L

    @Test
    fun `deadline urgency escalates at the configured thresholds`() {
        assertEquals(DeadlineUrgency.CALM, RecurringTaskScheduler.deadlineUrgency(now + 24 * 60 * 60 * 1_000L + 1, now))
        assertEquals(DeadlineUrgency.READY, RecurringTaskScheduler.deadlineUrgency(now + 24 * 60 * 60 * 1_000L, now))
        assertEquals(DeadlineUrgency.CAUTION, RecurringTaskScheduler.deadlineUrgency(now + 12 * 60 * 60 * 1_000L, now))
        assertEquals(DeadlineUrgency.WARNING, RecurringTaskScheduler.deadlineUrgency(now + 6 * 60 * 60 * 1_000L, now))
        assertEquals(DeadlineUrgency.DANGER, RecurringTaskScheduler.deadlineUrgency(now + 60 * 60 * 1_000L, now))
        assertEquals(DeadlineUrgency.DANGER, RecurringTaskScheduler.deadlineUrgency(now, now))
    }
}
