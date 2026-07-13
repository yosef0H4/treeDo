package com.todo.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val SEED_STRIDE = 5
private const val FLIGHT_MILLIS = 650f
private const val MAX_DELAY_MILLIS = 700f
private const val SCATTER_PHASE = 0.22f
private const val START_UNSET = Long.MIN_VALUE
internal const val COMPLETION_EFFECT_DURATION_MILLIS = 1_350L
/**
 * When the earned score commits: just after the scatter pop, well BEFORE the first spark lands
 * (650ms). The ring withholds the committed delta while arrivedFraction is still 0 and releases
 * it spark-by-spark — committing later would race the arrivals and dump it all at once.
 */
internal const val COMPLETION_COMMIT_DELAY_MILLIS = 250L

/**
 * How many sparks a completed task throws, scaled by its point value like Minecraft XP orbs:
 * a zero-point (COMMON) task still shows a small handful, higher-point tasks throw more.
 */
internal fun completionParticleCount(basePoints: Int): Int =
    if (basePoints <= 0) 3 else (4 + basePoints / 20).coerceIn(4, 30)

/**
 * One task-completion burst: a handful of sparks in the task's rarity color that scatter from
 * the completed row, then arc into the rank ring and are absorbed. All per-particle motion is
 * a pure function of elapsed time and the immutable [seeds], so a frame only costs the draw.
 */
internal class ParticleBurst(
    val start: Offset,
    val end: Offset,
    val color: Color,
    val density: Float,
    val particleCount: Int,
) {
    var startNanos: Long = START_UNSET

    /** Number of this burst's sparks that have reached the ring — advanced by the frame loop. */
    var arrivedCount: Int = 0

    // Per particle: angle, speed factor, bezier jitter, launch delay fraction, size factor.
    val seeds: FloatArray = FloatArray(particleCount * SEED_STRIDE).also { s ->
        for (i in 0 until particleCount) {
            val base = i * SEED_STRIDE
            s[base] = Random.nextFloat() * (2f * PI.toFloat())
            s[base + 1] = 0.5f + Random.nextFloat() * 0.5f
            s[base + 2] = Random.nextFloat() * 2f - 1f
            s[base + 3] = Random.nextFloat()
            s[base + 4] = 0.6f + Random.nextFloat() * 0.4f
        }
    }

    val totalNanos: Long = COMPLETION_EFFECT_DURATION_MILLIS * 1_000_000L
}

internal class CompletionEffectState {
    val bursts = mutableStateListOf<ParticleBurst>()
    var frameNanos by mutableLongStateOf(0L)
    var overlayOriginInRoot: Offset = Offset.Zero

    /** Bumped once per spark as it reaches the ring — drives the ring's per-particle pulse. */
    var arrivalTick by mutableIntStateOf(0)
        private set

    /**
     * Share of the current in-flight session's sparks that have landed, 0f..1f. Rests at 1f
     * while idle. The ring reads this to release its earned progress spark-by-spark, so a big
     * point gain visibly ticks up like an XP bar instead of jumping all at once.
     */
    var arrivedFraction by mutableFloatStateOf(1f)
        private set

    // Sparks in flight across all live bursts (a session spans overlapping completions).
    private var sessionTotal = 0
    private var sessionArrived = 0

    fun launch(start: Offset, end: Offset, color: Color, density: Float, particleCount: Int) {
        if (bursts.isEmpty()) {
            sessionTotal = 0
            sessionArrived = 0
        }
        sessionTotal += particleCount
        arrivedFraction = if (sessionTotal == 0) 1f else sessionArrived.toFloat() / sessionTotal
        bursts.add(ParticleBurst(start, end, color, density, particleCount))
    }

    /** Count sparks that have just landed this frame and release the corresponding progress. */
    internal fun updateArrivals(now: Long) {
        var newlyArrived = 0
        bursts.forEach { burst ->
            if (burst.startNanos == START_UNSET) return@forEach
            val elapsedMs = (now - burst.startNanos) / 1_000_000f
            var landed = 0
            for (i in 0 until burst.particleCount) {
                val arrivalMs = burst.seeds[i * SEED_STRIDE + 3] * MAX_DELAY_MILLIS + FLIGHT_MILLIS
                if (elapsedMs >= arrivalMs) landed++
            }
            if (landed > burst.arrivedCount) {
                newlyArrived += landed - burst.arrivedCount
                burst.arrivedCount = landed
            }
        }
        if (newlyArrived > 0) {
            sessionArrived += newlyArrived
            arrivalTick += newlyArrived
            if (sessionTotal > 0) arrivedFraction = (sessionArrived.toFloat() / sessionTotal).coerceIn(0f, 1f)
        }
    }

    internal fun retireFinished(now: Long) {
        bursts.removeAll { burst ->
            burst.startNanos != START_UNSET && now - burst.startNanos >= burst.totalNanos
        }
        if (bursts.isEmpty()) {
            sessionTotal = 0
            sessionArrived = 0
            arrivedFraction = 1f
        }
    }
}

/**
 * Full-screen, input-transparent layer that renders in-flight bursts. The frame loop only runs
 * while bursts exist, and [CompletionEffectState.frameNanos] is read exclusively in the draw
 * phase, so flights never cause recomposition or layout.
 */
@Composable
internal fun CompletionEffectOverlay(state: CompletionEffectState, modifier: Modifier = Modifier) {
    LaunchedEffect(state.bursts.isNotEmpty()) {
        while (state.bursts.isNotEmpty()) {
            withFrameNanos { now ->
                state.bursts.forEach { if (it.startNanos == START_UNSET) it.startNanos = now }
                state.updateArrivals(now)
                state.retireFinished(now)
                state.frameNanos = now
            }
        }
    }
    Box(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { state.overlayOriginInRoot = it.boundsInRoot().topLeft }
            .drawBehind {
            val now = state.frameNanos
            state.bursts.forEach { burst -> drawBurst(burst, now) }
        },
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBurst(burst: ParticleBurst, now: Long) {
    if (burst.startNanos == START_UNSET) return
    val elapsedMs = (now - burst.startNanos) / 1_000_000f
    val toEnd = burst.end - burst.start
    for (i in 0 until burst.particleCount) {
        val base = i * SEED_STRIDE
        val angle = burst.seeds[base]
        val speed = burst.seeds[base + 1]
        val jitter = burst.seeds[base + 2]
        val delay = burst.seeds[base + 3] * MAX_DELAY_MILLIS
        val sizeFactor = burst.seeds[base + 4]

        val t = ((elapsedMs - delay) / FLIGHT_MILLIS)
        if (t < 0f || t > 1f) continue

        val scatterDist = (18f + 26f * speed) * burst.density
        val apex = burst.start + Offset(cos(angle), sin(angle)) * scatterDist
        val position = if (t < SCATTER_PHASE) {
            // Quick decelerating pop outward from the row.
            val p = t / SCATTER_PHASE
            val eased = 1f - (1f - p) * (1f - p)
            burst.start + (apex - burst.start) * eased
        } else {
            // Quadratic bezier from the scatter apex into the ring, accelerating in.
            val q = (t - SCATTER_PHASE) / (1f - SCATTER_PHASE)
            val eased = q * q
            val perpendicular = Offset(-toEnd.y, toEnd.x) * (jitter * 0.18f)
            val control = (apex + burst.end) * 0.5f + perpendicular
            val u = 1f - eased
            apex * (u * u) + control * (2f * u * eased) + burst.end * (eased * eased)
        }

        val alpha = if (t > 0.85f) (1f - t) / 0.15f else 1f
        val radius = (1.5f + 1.6f * sizeFactor) * burst.density * (1f - 0.25f * t)
        drawCircle(burst.color.copy(alpha = alpha.coerceIn(0f, 1f)), radius = radius, center = position)
    }
}

/** Root-coordinate anchors and burst state shared between the task rows and the rank ring. */
internal class RailEffects {
    val completion = CompletionEffectState()

    /** Read only at launch time — plain fields, no recomposition involved. */
    var ringCenter: Offset? = null

    /** Capture before the swipe moves or disposes the row. */
    fun completionOrigin(rowCoordinates: LayoutCoordinates?): Offset? {
        val coords = rowCoordinates?.takeIf { it.isAttached } ?: return null
        val bounds = coords.boundsInRoot()
        return bounds.center
    }

    fun launchCompletion(startInRoot: Offset?, color: Color, density: Float, particleCount: Int) {
        val start = startInRoot ?: return
        // Ring scrolled away (or not yet placed): send the sparks off the top edge instead.
        val overlayOrigin = completion.overlayOriginInRoot
        val endInRoot = ringCenter ?: Offset(start.x, overlayOrigin.y - 40f * density)
        completion.launch(
            start = start - overlayOrigin,
            end = endInRoot - overlayOrigin,
            color = color,
            density = density,
            particleCount = particleCount,
        )
    }
}
