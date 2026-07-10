package com.todo.desktop.demos.background

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import com.todo.desktop.demos.Rarity
import com.todo.desktop.demos.defaultColor
import com.todo.desktop.demos.rank.RankRail
import kotlin.random.Random

/**
 * Design 16 — GALAXY. Starfield + Contour, composed together: scattered stars of varying
 * brightness plus a few faint stars with a soft glow halo, crossed by concentric orbit rings
 * fading out from a corner — reads as a night sky with a galaxy's spiral structure, not two
 * effects stacked on top of each other.
 */
@Composable
fun GalaxyBackground(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val origin = Offset(size.width, 0f)
        val rings = 8
        repeat(rings) { i ->
            val radius = 70f + i * 95f
            val alpha = 0.16f - i * 0.017f
            if (alpha <= 0f) return@repeat
            val topLeft = Offset(origin.x - radius, origin.y - radius)
            drawArc(
                color = RankRail.rail.copy(alpha = alpha.coerceAtLeast(0.02f)),
                startAngle = 90f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = topLeft,
                size = Size(radius * 2, radius * 2),
                style = Stroke(width = 1.4f),
            )
        }

        val rng = Random(7)
        repeat(90) {
            val x = rng.nextFloat() * size.width
            val y = rng.nextFloat() * size.height
            val radius = 0.6f + rng.nextFloat() * 1.5f
            val alpha = 0.12f + rng.nextFloat() * 0.22f
            drawCircle(color = RankRail.text.copy(alpha = alpha), radius = radius, center = Offset(x, y))
        }

        // A handful of "bright" stars with a soft glow halo — the galaxy's core stars.
        val brightRng = Random(99)
        repeat(6) {
            val x = brightRng.nextFloat() * size.width
            val y = brightRng.nextFloat() * size.height
            val center = Offset(x, y)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Rarity.RARE.defaultColor().copy(alpha = 0.20f), Rarity.RARE.defaultColor().copy(alpha = 0f)),
                    center = center,
                    radius = 26f,
                ),
                radius = 26f,
                center = center,
            )
            drawCircle(color = RankRail.text.copy(alpha = 0.75f), radius = 1.8f, center = center)
        }
    }
}
