package com.todo.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.todo.model.Rank
import com.todo.sound.LocalSoundEffects
import com.todo.sound.SoundId
import com.todo.ui.theme.RailColors
import com.todo.ui.theme.railSerifFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Promotion ceremony shown once when the player reaches a new [rank]. Borrows the beat structure
 * of ranked-game promotion screens — a tinted flash, an ember burst, and the new rank name
 * stamping in with a spring overshoot — but stays matte and typography-led to match the app.
 * Higher ranks get a bigger burst and a shake, so the moment escalates with the tier.
 *
 * The overlay takes over the screen briefly; a tap dismisses it early, and it auto-dismisses via
 * [onDone] when the sequence finishes.
 *
 * With [animated] false (performance mode) there is no frame loop and no particles: the rank name
 * simply fades in, holds, and fades out.
 */
@Composable
internal fun RankUpCeremony(
    rank: Rank,
    accent: Color,
    intensity: Float,
    animated: Boolean,
    onDone: () -> Unit,
) {
    val serif = railSerifFamily()
    val t = intensity.coerceIn(0f, 1f)
    val label = rank.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
    val currentOnDone by rememberUpdatedState(onDone)

    val dim = remember { Animatable(0f) }
    val flash = remember { Animatable(0f) }
    val stamp = remember { Animatable(0f) }   // rank-name scale/alpha in
    val fade = remember { Animatable(1f) }    // whole-overlay fade out at the end
    val shake = remember { Animatable(0f) }

    val field = remember { CeremonyBurst() }
    var frame by remember { mutableIntStateOf(0) }
    val sfx = LocalSoundEffects.current
    val fanfare = if (t >= 0.5f) SoundId.RANK_UP_HIGH else SoundId.RANK_UP_LOW

    if (animated) {
        LaunchedEffect(Unit) {
            // 1 — a beat of anticipation as the room darkens.
            dim.animateTo(0.55f, tween(320))
            // 2 — impact: flash, burst, and the name stamps in.
            sfx.play(fanfare, gain = 0.7f + 0.3f * t)
            field.fire(count = 26 + (t * t * 150).toInt(), speed = 1f + t)
            flash.snapTo(0.12f + t * 0.20f)
            if (t >= 0.45f) {
                launch {
                    repeat(7) { i ->
                        shake.snapTo((if (i % 2 == 0) 1f else -1f) * (7f - i) * t * 1.6f)
                        delay(38)
                    }
                    shake.snapTo(0f)
                }
            }
            coroutineScope {
                launch { flash.animateTo(0f, tween(480)) }
                launch { stamp.animateTo(1f, spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMediumLow)) }
            }
            // 3 — hold, then fade the whole overlay out and clear.
            delay(1600)
            launch { dim.animateTo(0f, tween(500)) }
            fade.animateTo(0f, tween(500))
            currentOnDone()
        }
        LaunchedEffect(Unit) {
            while (true) {
                withFrameNanos { }
                field.step()
                frame++
            }
        }
    } else {
        // Performance mode: fade in, hold, fade out. No particles, no per-frame work.
        LaunchedEffect(Unit) {
            sfx.play(fanfare, gain = 0.7f + 0.3f * t)
            stamp.animateTo(1f, tween(280))
            delay(1400)
            fade.animateTo(0f, tween(400))
            currentOnDone()
        }
    }

    // Icon center in the overlay's own coordinates; written on placement, read in the draw
    // phase. Plain holders (not snapshot state): the frame loop redraws every frame anyway.
    var overlayOrigin by remember { mutableStateOf(Offset.Zero) }
    var iconCenter by remember { mutableStateOf<Offset?>(null) }

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { overlayOrigin = it.boundsInRoot().topLeft }
            .graphicsLayer { alpha = fade.value }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { currentOnDone() },
        contentAlignment = Alignment.Center,
    ) {
        if (animated) {
            Canvas(Modifier.fillMaxSize()) {
                frame
                if (dim.value > 0f) drawRect(Color.Black.copy(alpha = dim.value))
                // Burst origin = the rank icon's measured center, so the sparks always erupt
                // from the badge no matter how the column lays out. Falls back to mid-screen
                // for the first frames before the icon is placed.
                val origin = iconCenter ?: Offset(size.width / 2f, size.height / 2f)
                for (p in field.particles) {
                    drawCircle(accent.copy(alpha = p.life), radius = p.radius * p.life, center = Offset(origin.x + p.x, origin.y + p.y))
                }
                if (flash.value > 0f) drawRect(accent.copy(alpha = flash.value))
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.graphicsLayer { translationX = shake.value },
        ) {
            Text(
                "RANK UP",
                color = RailColors.faint,
                fontFamily = serif,
                fontSize = 13.sp,
                letterSpacing = 7.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { alpha = stamp.value },
            )
            Spacer(Modifier.height(14.dp))
            Icon(
                imageVector = rankIcon(rank),
                contentDescription = label,
                tint = accent,
                modifier = Modifier
                    .size(56.dp)
                    .onGloballyPositioned { iconCenter = it.boundsInRoot().center - overlayOrigin }
                    .graphicsLayer {
                        val s = 0.5f + 0.5f * stamp.value
                        scaleX = s; scaleY = s
                        alpha = stamp.value
                    },
            )
            Spacer(Modifier.height(12.dp))
            Text(
                label,
                color = accent,
                fontFamily = serif,
                fontWeight = FontWeight.Bold,
                fontSize = if (label.length > 8) 40.sp else 56.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    val s = 0.6f + 0.4f * stamp.value
                    scaleX = s; scaleY = s
                    alpha = stamp.value
                },
            )
        }
    }
}

private class CeremonyParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val decay: Float,
    val radius: Float,
)

/** Radial spark burst from the rank badge, all motion a pure function of the immutable seeds. */
private class CeremonyBurst {
    val particles = ArrayList<CeremonyParticle>()

    fun fire(count: Int, speed: Float) {
        repeat(count) {
            val a = Random.nextFloat() * 2f * PI.toFloat()
            val v = (1.5f + Random.nextFloat() * 5f) * speed
            particles += CeremonyParticle(
                x = 0f, y = 0f,
                vx = cos(a) * v, vy = sin(a) * v - 1.2f,
                life = 1f, decay = 0.008f + Random.nextFloat() * 0.012f,
                radius = 1.5f + Random.nextFloat() * 2.5f,
            )
        }
    }

    fun step() {
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.x += p.vx
            p.y += p.vy
            p.vx *= 0.99f
            p.vy = p.vy * 0.99f + 0.04f
            p.life -= p.decay
            if (p.life <= 0f) it.remove()
        }
    }
}
