package com.todo.desktop.demos.background

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import com.todo.desktop.demos.rank.RankRail

/** Design 12 — CONTOUR. Faint concentric arcs emanating from the top-right corner, echoing the ARC module. */
@Composable
fun ContourBackground(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val origin = Offset(size.width, 0f)
        val rings = 8
        repeat(rings) { i ->
            val radius = 70f + i * 95f
            val alpha = 0.5f - i * 0.055f
            if (alpha <= 0f) return@repeat
            val topLeft = Offset(origin.x - radius, origin.y - radius)
            drawArc(
                color = RankRail.rail.copy(alpha = alpha.coerceAtLeast(0.05f)),
                startAngle = 90f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = topLeft,
                size = Size(radius * 2, radius * 2),
                style = Stroke(width = 1.6f),
            )
        }
    }
}
