package com.todo.desktop.demos.background

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import com.todo.desktop.demos.rank.RankRail

/** Design 13 — GRID. A sparse faint dot grid, blueprint/graph-paper feel matching the mono/ledger aesthetic. */
@Composable
fun GridBackground(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val step = 34f
        val radius = 1.5f
        var y = step / 2
        while (y < size.height) {
            var x = step / 2
            while (x < size.width) {
                drawCircle(color = RankRail.text.copy(alpha = 0.20f), radius = radius, center = Offset(x, y))
                x += step
            }
            y += step
        }
    }
}
