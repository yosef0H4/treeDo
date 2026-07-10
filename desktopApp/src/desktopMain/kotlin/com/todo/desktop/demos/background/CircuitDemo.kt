package com.todo.desktop.demos.background

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import com.todo.desktop.demos.rank.RankRail
import kotlin.random.Random

/**
 * Design 19 — CIRCUIT. Grid + Contour, composed together: a sparse dot grid with a few of its
 * dots connected by short right-angle traces (schematic/PCB feel), plus faint orbit rings from
 * a corner running underneath — reads as a technical blueprint rather than plain graph paper.
 */
@Composable
fun CircuitBackground(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val origin = Offset(size.width, 0f)
        val rings = 6
        repeat(rings) { i ->
            val radius = 100f + i * 120f
            val alpha = 0.22f - i * 0.03f
            if (alpha <= 0f) return@repeat
            val topLeft = Offset(origin.x - radius, origin.y - radius)
            drawArc(
                color = RankRail.rail.copy(alpha = alpha.coerceAtLeast(0.015f)),
                startAngle = 90f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = topLeft,
                size = Size(radius * 2, radius * 2),
                style = Stroke(width = 1.2f),
            )
        }

        val step = 34f
        val cols = (size.width / step).toInt()
        val rows = (size.height / step).toInt()
        for (row in 0 until rows) {
            for (col in 0 until cols) {
                val x = step / 2 + col * step
                val y = step / 2 + row * step
                drawCircle(color = RankRail.text.copy(alpha = 0.16f), radius = 1.3f, center = Offset(x, y))
            }
        }

        // A handful of deterministic right-angle traces linking nearby grid dots.
        val rng = Random(13)
        repeat(26) {
            val col = rng.nextInt(0, (cols - 2).coerceAtLeast(1))
            val row = rng.nextInt(0, (rows - 2).coerceAtLeast(1))
            val startX = step / 2 + col * step
            val startY = step / 2 + row * step
            val horizontal = rng.nextBoolean()
            val endX = if (horizontal) startX + step * (1 + rng.nextInt(0, 2)) else startX
            val endY = if (!horizontal) startY + step * (1 + rng.nextInt(0, 2)) else startY
            val color = RankRail.rail.copy(alpha = 0.9f)
            if (horizontal) {
                drawLine(color, Offset(startX, startY), Offset(endX, startY), strokeWidth = 1.3f)
            } else {
                drawLine(color, Offset(startX, startY), Offset(startX, endY), strokeWidth = 1.3f)
            }
            drawCircle(color = RankRail.text.copy(alpha = 0.55f), radius = 2.0f, center = Offset(startX, startY))
            drawCircle(color = RankRail.text.copy(alpha = 0.55f), radius = 2.0f, center = Offset(endX, endY))
        }
    }
}
