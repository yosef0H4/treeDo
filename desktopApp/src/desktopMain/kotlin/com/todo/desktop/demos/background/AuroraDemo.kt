package com.todo.desktop.demos.background

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import com.todo.desktop.demos.Rarity
import com.todo.desktop.demos.defaultColor

/** Design 14 — AURORA. Soft large-radius radial glows in muted accent hues, tucked into the corners. */
@Composable
fun AuroraBackground(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val blue = Rarity.RARE.defaultColor()
        val purple = Rarity.EPIC.defaultColor()

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(blue.copy(alpha = 0.14f), blue.copy(alpha = 0f)),
                center = Offset(size.width * 0.85f, size.height * 0.05f),
                radius = size.width * 0.9f,
            ),
            radius = size.width * 0.9f,
            center = Offset(size.width * 0.85f, size.height * 0.05f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(purple.copy(alpha = 0.10f), purple.copy(alpha = 0f)),
                center = Offset(size.width * 0.1f, size.height * 0.95f),
                radius = size.width * 1.1f,
            ),
            radius = size.width * 1.1f,
            center = Offset(size.width * 0.1f, size.height * 0.95f),
        )
    }
}
