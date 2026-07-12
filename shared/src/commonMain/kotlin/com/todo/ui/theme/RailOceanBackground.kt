package com.todo.ui.theme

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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.todo.model.TaskRarity
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Calm, slow ambient background: soft corner glows that breathe and drift, crossed by wavy
 * horizontal current lines that tint from blue to purple down the screen. Everything is
 * deliberately slow and low-amplitude — relaxing ambience, not a visible animation competing
 * with the foreground content.
 *
 * With [animated] false (performance mode) the same scene is painted once at a fixed
 * mid-cycle pose: no infinite transition exists, no state is read in the draw phase, so the
 * canvas only ever redraws on resize.
 */
@Composable
fun RailOceanBackground(modifier: Modifier = Modifier, animated: Boolean = true) {
    if (animated) {
        AnimatedOceanBackground(modifier)
    } else {
        Canvas(modifier.fillMaxSize()) {
            drawOcean(wavePhase = 0f, swellPhase = 0f, glowA = 0.15f, glowB = 0.11f, driftA = 0f, driftB = 0f)
        }
    }
}

@Composable
private fun AnimatedOceanBackground(modifier: Modifier) {
    val transition = rememberInfiniteTransition(label = "ocean")

    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Restart),
        label = "wavePhase",
    )
    val swellPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(27000, easing = LinearEasing), RepeatMode.Restart),
        label = "swellPhase",
    )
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

    // One path reused across every line and frame; rebuilding ~40 paths per frame was the
    // single biggest allocation churn in the app.
    val wavePath = remember { Path() }
    Canvas(modifier.fillMaxSize()) {
        drawOcean(wavePhase, swellPhase, glowA, glowB, driftA, driftB, wavePath)
    }
}

private fun DrawScope.drawOcean(
    wavePhase: Float,
    swellPhase: Float,
    glowA: Float,
    glowB: Float,
    driftA: Float,
    driftB: Float,
    wavePath: Path = Path(),
) {
    val blue = railRarityColor(TaskRarity.RARE)
    val purple = railRarityColor(TaskRarity.EPIC)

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
        wavePath.reset()
        val phase = lineIndex * 0.85f + wavePhase
        val bob = swellAmplitude * sin(swellPhase + lineIndex * 0.5f)
        var x = 0f
        var first = true
        while (x <= size.width) {
            val y = baseY + bob + amplitude * sin(x / 130f + phase)
            if (first) {
                wavePath.moveTo(x, y)
                first = false
            } else {
                wavePath.lineTo(x, y)
            }
            x += 8f
        }
        val t = (baseY / size.height).coerceIn(0f, 1f)
        val tint = lerp(blue, purple, t)
        drawPath(wavePath, color = tint.copy(alpha = 0.30f), style = Stroke(width = 1.2f))
        baseY += lineSpacing
        lineIndex++
    }
}
