package com.todo.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.random.Random

/**
 * The rank's presence in the room. A tint in the rank's accent color is layered *over* the
 * existing ocean background (which is left untouched) and, at higher ranks, a sparse drift of
 * rising embers. Both the tint strength and the ember density scale with [intensity] (0f at the
 * lowest rank, 1f at the highest), so Bronze barely changes the screen and Grand Master
 * unmistakably owns it — "the higher you rank, the less subtle it gets."
 *
 * With [animated] false (performance mode) only the static tint is painted — one draw, no frame
 * loop, no particles — so the ambient effect costs nothing per frame. Even the lowest rank gets
 * a faint tint floor so the rank is always present in the room; embers only appear from the
 * middle tiers up (the density curve is ~0 at low intensity).
 */
@Composable
fun RailRankAmbience(
    accent: Color,
    intensity: Float,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
) {
    val t = intensity.coerceIn(0f, 1f)
    val tintAlpha = 0.05f + t * 0.20f

    if (!animated) {
        Canvas(modifier.fillMaxSize()) { drawRankTint(accent, tintAlpha) }
        return
    }

    val field = remember { EmberField() }
    var frame by remember { mutableIntStateOf(0) }
    // One continuous frame loop while the rank warrants embers, mirroring the ocean's own
    // infinite animation. `frame` is read only in the draw phase below, so stepping never
    // triggers recomposition or layout.
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { }
            field.step()
            frame++
        }
    }

    Canvas(modifier.fillMaxSize()) {
        frame // draw-phase read so each step invalidates only the draw
        drawRankTint(accent, tintAlpha)
        // Density grows with the square of intensity: lower ranks get almost none, the top
        // ranks get a steady rise. Capped so the field can never runaway-allocate.
        if (field.embers.size < MAX_EMBERS && Random.nextFloat() < t * t * 0.30f) {
            field.spawn(size.width, size.height)
        }
        for (e in field.embers) {
            drawCircle(accent.copy(alpha = e.life * 0.55f), radius = e.radius * e.life, center = Offset(e.x, e.y))
        }
    }
}

private const val MAX_EMBERS = 90

private fun DrawScope.drawRankTint(accent: Color, alpha: Float) {
    // Strongest low and center-bottom (where the thumb and task list live), feathering up.
    drawRect(
        Brush.radialGradient(
            colors = listOf(accent.copy(alpha = alpha), Color.Transparent),
            center = Offset(size.width / 2f, size.height * 1.02f),
            radius = size.height * 1.05f,
        ),
    )
    // A fainter high glow so the whole frame reads tinted, not just the bottom edge.
    drawRect(
        Brush.radialGradient(
            colors = listOf(accent.copy(alpha = alpha * 0.45f), Color.Transparent),
            center = Offset(size.width / 2f, size.height * 0.30f),
            radius = size.width * 0.75f,
        ),
    )
}

private class Ember(
    var x: Float,
    var y: Float,
    val vx: Float,
    val vy: Float,
    var life: Float,
    val decay: Float,
    val radius: Float,
)

private class EmberField {
    val embers = ArrayList<Ember>()

    fun spawn(w: Float, h: Float) {
        embers += Ember(
            x = Random.nextFloat() * w,
            y = h + 4f,
            vx = (Random.nextFloat() - 0.5f) * 0.4f,
            vy = -(0.3f + Random.nextFloat() * 0.7f),
            life = 1f,
            decay = 0.0025f + Random.nextFloat() * 0.003f,
            radius = 0.8f + Random.nextFloat() * 1.5f,
        )
    }

    fun step() {
        val it = embers.iterator()
        while (it.hasNext()) {
            val e = it.next()
            e.x += e.vx
            e.y += e.vy
            e.life -= e.decay
            if (e.life <= 0f) it.remove()
        }
    }
}
