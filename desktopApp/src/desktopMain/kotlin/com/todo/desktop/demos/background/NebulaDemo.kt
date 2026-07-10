package com.todo.desktop.demos.background

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import com.todo.desktop.demos.Rarity
import com.todo.desktop.demos.defaultColor
import com.todo.desktop.demos.rank.RankRail
import kotlin.random.Random

/**
 * Design 18 — NEBULA. Aurora + Starfield, composed together: soft colored gas clouds with a
 * dense scatter of stars over and inside them, denser near the glow centers and thinning out
 * toward the edges, like real nebula photography rather than a flat starfield.
 */
@Composable
fun NebulaBackground(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val purple = Rarity.EPIC.defaultColor()
        val gold = Rarity.LEGEND.defaultColor()
        val cloudCenters = listOf(
            Offset(size.width * 0.78f, size.height * 0.08f) to purple,
            Offset(size.width * 0.15f, size.height * 0.30f) to gold,
        )

        cloudCenters.forEach { (center, color) ->
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = 0.30f), color.copy(alpha = 0f)),
                    center = center,
                    radius = size.width * 0.8f,
                ),
                radius = size.width * 0.8f,
                center = center,
            )
        }

        val rng = Random(21)
        repeat(110) {
            val x = rng.nextFloat() * size.width
            val y = rng.nextFloat() * size.height
            // Stars near a cloud center are brighter — density and brightness both fall off
            // with distance so the clouds read as the source of the light, not decoration.
            val nearest = cloudCenters.minOf { (c, _) -> (Offset(x, y) - c).getDistance() }
            val proximity = (1f - (nearest / (size.width * 0.9f))).coerceIn(0f, 1f)
            val radius = 0.5f + rng.nextFloat() * 1.3f + proximity * 0.6f
            val alpha = 0.10f + rng.nextFloat() * 0.18f + proximity * 0.18f
            drawCircle(color = RankRail.text.copy(alpha = alpha.coerceAtMost(0.55f)), radius = radius, center = Offset(x, y))
        }
    }
}
