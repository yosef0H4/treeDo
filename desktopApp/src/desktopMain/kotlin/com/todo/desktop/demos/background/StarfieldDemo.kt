package com.todo.desktop.demos.background

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import com.todo.desktop.demos.rank.RankRail
import kotlin.random.Random

/** Design 11 — STARFIELD. Sparse scattered dots, varying size/opacity, spacey and unobtrusive. */
@Composable
fun StarfieldBackground(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val rng = Random(42)
        repeat(70) {
            val x = rng.nextFloat() * size.width
            val y = rng.nextFloat() * size.height
            val radius = 0.6f + rng.nextFloat() * 1.6f
            val alpha = 0.10f + rng.nextFloat() * 0.22f
            drawCircle(color = RankRail.text.copy(alpha = alpha), radius = radius, center = Offset(x, y))
        }
    }
}
