package com.todo.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CompletionEffectStateTest {
    @Test
    fun particleCountScalesWithPointsAndClamps() {
        assertEquals(3, completionParticleCount(0), "COMMON/zero-point tasks still throw a small handful")
        assertEquals(3, completionParticleCount(-5))
        assertEquals(4, completionParticleCount(1), "low positive points floor at 4")
        assertTrue(completionParticleCount(200) > completionParticleCount(20), "more points throw more sparks")
        assertEquals(30, completionParticleCount(10_000), "count is capped")
    }

    @Test
    fun arrivedFractionRisesMonotonicallyToOne() {
        val state = CompletionEffectState()
        state.launch(Offset.Zero, Offset(0f, -100f), Color.White, density = 1f, particleCount = 10)

        // Frame the loop by hand: assign a start, then step time forward.
        state.bursts.forEach { it.startNanos = 0L }

        var last = 0f
        for (ms in 0..COMPLETION_EFFECT_DURATION_MILLIS step 30) {
            state.updateArrivals(ms * 1_000_000L)
            assertTrue(state.arrivedFraction >= last, "fraction must not go backwards")
            last = state.arrivedFraction
        }
        state.updateArrivals(COMPLETION_EFFECT_DURATION_MILLIS * 1_000_000L)
        assertEquals(1f, state.arrivedFraction, "all sparks have landed by burst end")
    }

    @Test
    fun overlappingBurstsShareOneSession() {
        val state = CompletionEffectState()
        state.launch(Offset.Zero, Offset(0f, -100f), Color.White, density = 1f, particleCount = 4)
        state.bursts.forEach { it.startNanos = 0L }
        // Land the first burst fully.
        state.updateArrivals(COMPLETION_EFFECT_DURATION_MILLIS * 1_000_000L)
        assertEquals(1f, state.arrivedFraction)

        // A second completion mid-air re-opens the session and drops the fraction below 1.
        state.launch(Offset.Zero, Offset(0f, -100f), Color.White, density = 1f, particleCount = 6)
        assertTrue(state.arrivedFraction < 1f, "new in-flight sparks lower the released share")

        state.bursts.forEach { if (it.startNanos == Long.MIN_VALUE) it.startNanos = 0L }
        state.updateArrivals(COMPLETION_EFFECT_DURATION_MILLIS * 1_000_000L)
        assertEquals(1f, state.arrivedFraction, "session completes once every spark lands")
    }

    @Test
    fun retireResetsToIdle() {
        val state = CompletionEffectState()
        state.launch(Offset.Zero, Offset(0f, -100f), Color.White, density = 1f, particleCount = 5)
        state.bursts.forEach { it.startNanos = 0L }
        state.updateArrivals(500 * 1_000_000L)
        state.retireFinished(2_000 * 1_000_000L)
        assertTrue(state.bursts.isEmpty())
        assertEquals(1f, state.arrivedFraction, "idle rests at fully-released")
    }
}
