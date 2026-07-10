package com.todo.desktop.demos.background

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import com.todo.desktop.demos.rank.RankRail
import kotlin.math.sin
import kotlin.random.Random

/**
 * Design 20 — DRIFT. Starfield + Topography + a sparse grid, layered for depth: faint wavy
 * current lines in the back, a light dot grid mid-layer, and scattered stars/particles up
 * front with a couple of larger "close" motes — like looking through layers of deep water at
 * night, each layer moving at a slightly different rhythm.
 */
@Composable
fun DriftBackground(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        // Back layer: slow wavy currents.
        val lineSpacing = 70f
        val amplitude = 10f
        var baseY = -amplitude
        var lineIndex = 0
        while (baseY < size.height + amplitude) {
            val path = Path()
            val phase = lineIndex * 1.1f
            var x = 0f
            var first = true
            while (x <= size.width) {
                val y = baseY + amplitude * sin(x / 140f + phase)
                if (first) {
                    path.moveTo(x, y)
                    first = false
                } else {
                    path.lineTo(x, y)
                }
                x += 10f
            }
            drawPath(path, color = RankRail.rail.copy(alpha = 0.28f), style = Stroke(width = 1.1f))
            baseY += lineSpacing
            lineIndex++
        }

        // Mid layer: sparse dot grid, offset from the lines so it doesn't look tiled with them.
        val step = 46f
        var y = step * 0.7f
        while (y < size.height) {
            var x = step * 0.4f
            while (x < size.width) {
                drawCircle(color = RankRail.text.copy(alpha = 0.10f), radius = 1.0f, center = Offset(x, y))
                x += step
            }
            y += step
        }

        // Front layer: scattered particles, mostly small with a few larger "close" motes.
        val rng = Random(55)
        repeat(60) {
            val px = rng.nextFloat() * size.width
            val py = rng.nextFloat() * size.height
            val big = rng.nextFloat() > 0.88f
            val radius = if (big) 2.2f + rng.nextFloat() * 1.4f else 0.6f + rng.nextFloat() * 1.0f
            val alpha = if (big) 0.30f + rng.nextFloat() * 0.15f else 0.10f + rng.nextFloat() * 0.16f
            drawCircle(color = RankRail.text.copy(alpha = alpha), radius = radius, center = Offset(px, py))
        }
    }
}
