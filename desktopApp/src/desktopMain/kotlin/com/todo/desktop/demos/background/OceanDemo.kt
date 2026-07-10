package com.todo.desktop.demos.background

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import com.todo.desktop.demos.Rarity
import com.todo.desktop.demos.defaultColor
import com.todo.desktop.demos.rank.RankRail
import kotlin.math.sin

/**
 * Design 17 — OCEAN. Aurora + Topography, composed together: soft radial glows tucked into the
 * corners with wavy horizontal lines drawn on top and tinted to match, like light refracting
 * through deep water — depth via the glow, motion via the lines, one coherent surface.
 */
@Composable
fun OceanBackground(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val blue = Rarity.RARE.defaultColor()
        val purple = Rarity.EPIC.defaultColor()

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(blue.copy(alpha = 0.16f), blue.copy(alpha = 0f)),
                center = Offset(size.width * 0.85f, size.height * 0.04f),
                radius = size.width * 0.95f,
            ),
            radius = size.width * 0.95f,
            center = Offset(size.width * 0.85f, size.height * 0.04f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(purple.copy(alpha = 0.12f), purple.copy(alpha = 0f)),
                center = Offset(size.width * 0.08f, size.height * 0.9f),
                radius = size.width * 1.2f,
            ),
            radius = size.width * 1.2f,
            center = Offset(size.width * 0.08f, size.height * 0.9f),
        )

        val lineSpacing = 58f
        val amplitude = 12f
        var baseY = -amplitude
        var lineIndex = 0
        while (baseY < size.height + amplitude) {
            val path = Path()
            val phase = lineIndex * 0.85f
            var x = 0f
            var first = true
            while (x <= size.width) {
                val y = baseY + amplitude * sin(x / 130f + phase)
                if (first) {
                    path.moveTo(x, y)
                    first = false
                } else {
                    path.lineTo(x, y)
                }
                x += 8f
            }
            // Tint drifts between the two accents down the screen so the lines read as one
            // current running through the glow rather than a flat grid laid over it.
            val t = (baseY / size.height).coerceIn(0f, 1f)
            val tint = androidx.compose.ui.graphics.lerp(blue, purple, t)
            drawPath(path, color = tint.copy(alpha = 0.30f), style = Stroke(width = 1.2f))
            baseY += lineSpacing
            lineIndex++
        }
    }
}
