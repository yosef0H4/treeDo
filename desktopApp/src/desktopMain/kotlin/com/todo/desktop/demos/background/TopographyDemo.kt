package com.todo.desktop.demos.background

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import com.todo.desktop.demos.rank.RankRail
import kotlin.math.sin

/** Design 15 — TOPOGRAPHY. Faint wavy horizontal contour lines with gentle vertical drift, echoing the rail-line motif. */
@Composable
fun TopographyBackground(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val lineSpacing = 64f
        val amplitude = 14f
        var baseY = -amplitude
        var lineIndex = 0
        while (baseY < size.height + amplitude) {
            val path = Path()
            val phase = lineIndex * 0.9f
            var x = 0f
            var first = true
            while (x <= size.width) {
                val y = baseY + amplitude * sin(x / 120f + phase)
                if (first) {
                    path.moveTo(x, y)
                    first = false
                } else {
                    path.lineTo(x, y)
                }
                x += 8f
            }
            drawPath(path, color = RankRail.rail.copy(alpha = 0.4f), style = Stroke(width = 1.3f))
            baseY += lineSpacing
            lineIndex++
        }
    }
}
