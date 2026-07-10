package com.todo.desktop.demos.background

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.todo.desktop.demos.Rarity
import com.todo.desktop.demos.defaultColor
import com.todo.desktop.demos.rank.RankRail
import com.todo.desktop.demos.rank.ArcModuleContent
import com.todo.desktop.demos.rank.RankDemoScaffold
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Design 21 — OCEAN (animated). The chosen OCEAN still, brought to life with calm, slow motion:
 *
 *  - a single monotonic phase drives every wave line, so they drift sideways together like a
 *    slow current (one seamless 0..2π loop — sine is periodic, so it never visibly restarts);
 *  - each line also bobs vertically on a slower rhythm offset per row, for gentle parallax swell;
 *  - the two corner glows "breathe" — their opacity eases up and down out of phase with each
 *    other — and also slowly wander along wide, lazy loops, so the light shifts across the
 *    surface like sun filtering through moving water.
 *
 * Everything is intentionally slow and low-amplitude — the goal is relaxing ambience, not a
 * visible animation competing with the foreground content.
 */
@Composable
fun OceanAnimatedDemo() {
    RankDemoScaffold(background = { OceanAnimatedBackground() }) { serif, _, mono ->
        ArcModuleContent(serif, mono)
    }
}

@Composable
fun OceanAnimatedBackground(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "ocean")

    // Horizontal current: one full 0..2π sweep over 18s, looping seamlessly.
    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Restart),
        label = "wavePhase",
    )
    // Vertical swell: a slower, independent sweep so the bob doesn't line up with the drift.
    val swellPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(27000, easing = LinearEasing), RepeatMode.Restart),
        label = "swellPhase",
    )
    // Two breathing glows, out of phase with each other.
    val glowA by transition.animateFloat(
        initialValue = 0.11f,
        targetValue = 0.20f,
        animationSpec = infiniteRepeatable(tween(6500, easing = LinearEasing), RepeatMode.Reverse),
        label = "glowA",
    )
    val glowB by transition.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.08f,
        animationSpec = infiniteRepeatable(tween(8200, easing = LinearEasing), RepeatMode.Reverse),
        label = "glowB",
    )
    // Positional drift: each glow traces a wide, lazy loop at its own slow pace, so the light
    // moves across the surface instead of pulsing in a fixed corner.
    val driftA by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(24000, easing = LinearEasing), RepeatMode.Restart),
        label = "driftA",
    )
    val driftB by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(33000, easing = LinearEasing), RepeatMode.Restart),
        label = "driftB",
    )

    Canvas(modifier.fillMaxSize()) {
        val blue = Rarity.RARE.defaultColor()
        val purple = Rarity.EPIC.defaultColor()

        // Anchor near the corners, then offset along an ellipse so the loop reads as organic.
        val centerA = Offset(
            size.width * 0.85f + sin(driftA) * size.width * 0.12f,
            size.height * 0.06f + cos(driftA * 0.8f) * size.height * 0.06f,
        )
        val centerB = Offset(
            size.width * 0.10f + cos(driftB) * size.width * 0.14f,
            size.height * 0.88f + sin(driftB * 0.7f) * size.height * 0.06f,
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(blue.copy(alpha = glowA), blue.copy(alpha = 0f)),
                center = centerA,
                radius = size.width * 0.95f,
            ),
            radius = size.width * 0.95f,
            center = centerA,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(purple.copy(alpha = glowB), purple.copy(alpha = 0f)),
                center = centerB,
                radius = size.width * 1.2f,
            ),
            radius = size.width * 1.2f,
            center = centerB,
        )

        val lineSpacing = 58f
        val amplitude = 12f
        val swellAmplitude = 7f
        var baseY = -amplitude
        var lineIndex = 0
        while (baseY < size.height + amplitude) {
            val path = Path()
            // Static per-row offset + the shared animated current phase.
            val phase = lineIndex * 0.85f + wavePhase
            // Gentle vertical bob, offset per row so rows swell out of sync.
            val bob = swellAmplitude * sin(swellPhase + lineIndex * 0.5f)
            var x = 0f
            var first = true
            while (x <= size.width) {
                val y = baseY + bob + amplitude * sin(x / 130f + phase)
                if (first) {
                    path.moveTo(x, y)
                    first = false
                } else {
                    path.lineTo(x, y)
                }
                x += 8f
            }
            val t = (baseY / size.height).coerceIn(0f, 1f)
            val tint = lerp(blue, purple, t)
            drawPath(path, color = tint.copy(alpha = 0.30f), style = Stroke(width = 1.2f))
            baseY += lineSpacing
            lineIndex++
        }
    }
}
