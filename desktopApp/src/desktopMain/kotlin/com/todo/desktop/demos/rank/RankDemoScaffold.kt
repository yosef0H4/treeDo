package com.todo.desktop.demos.rank

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.todo.desktop.demos.DemoData
import com.todo.desktop.demos.defaultColor
import com.todo.desktop.demos.frauncesFamily
import com.todo.desktop.demos.interFamily
import com.todo.desktop.demos.monoFamily

/** Colors mirrored from the shared RailColors token set — kept local so demos stay self-contained. */
object RankRail {
    val bg = Color(0xFF0D1421)
    val rail = Color(0xFF223049)
    val node = Color(0xFF15202F)
    val text = Color(0xFFE8EBF2)
    val dim = Color(0xFF8B94A8)
    val faint = Color(0xFF5A6377)
}

/**
 * A soft, edgeless darkening drawn *behind* one element so it stays legible over a busy /
 * animated background — without looking like a card. The fill is strongest across the middle of
 * the element and feathers out to fully transparent at the top and bottom edges, so there is no
 * visible rectangle: the background simply reads as darker wherever an element sits, and shows
 * through at full strength in the gaps between elements.
 *
 * Reusable and position-independent — apply it to any element (rank module, a task row, an
 * editor node, anything added later) on either the main or editor screen. It's intentionally
 * semi-transparent (default ~0.5), so the background stays visible through it.
 *
 * Place it BEFORE padding in the modifier chain so the backing extends a little past the text
 * into the element's padding, giving the content some breathing room:
 *   Modifier.fillMaxWidth().elementScrim().padding(...)
 */
fun Modifier.elementScrim(maxAlpha: Float = 0.30f, color: Color = RankRail.bg): Modifier =
    drawBehind {
        drawRect(
            Brush.verticalGradient(
                0f to color.copy(alpha = 0f),
                0.22f to color.copy(alpha = maxAlpha),
                0.78f to color.copy(alpha = maxAlpha),
                1f to color.copy(alpha = 0f),
            ),
        )
    }

/**
 * Shared scaffold for the rank-module demos: real top bar row, the demo's own
 * module content, then a few real-looking task rows below for context — so
 * each concept can be judged next to actual content, not in isolation.
 */
@Composable
fun RankDemoScaffold(
    background: @Composable BoxScope.() -> Unit = {},
    module: @Composable (serif: FontFamily, sans: FontFamily, mono: FontFamily) -> Unit,
) {
    val serif = frauncesFamily()
    val sans = interFamily()
    val mono = monoFamily()
    Box(Modifier.fillMaxSize().background(RankRail.bg)) {
        background()
        // Each element carries its own soft backing via Modifier.elementScrim() — so contrast
        // follows the content wherever it lands (top or bottom), and any element added later gets
        // the same treatment just by tagging it. The background stays visible through it.
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().elementScrim()) {
                TopBarRow(serif, sans)
            }
            Box(Modifier.fillMaxWidth().elementScrim()) {
                Column { module(serif, sans, mono) }
            }
            Spacer(Modifier.padding(top = 8.dp))
            DemoData.main.take(3).forEach { task ->
                val rc = task.rarity.defaultColor()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().elementScrim().padding(horizontal = 24.dp, vertical = 16.dp),
                ) {
                    Text(task.emoji, fontSize = 20.sp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(task.title, color = RankRail.text, fontFamily = serif, fontSize = 19.sp)
                        Text(task.timeLabel, color = RankRail.faint, fontFamily = mono, fontSize = 12.sp)
                    }
                    if (task.points > 0) Text("+${task.points}", color = rc, fontFamily = sans, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun TopBarRow(serif: FontFamily, sans: FontFamily) {
    val rank = DemoData.rank
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 22.dp),
    ) {
        Text(rank.name, color = RankRail.dim, fontFamily = serif, fontSize = 18.sp)
        Spacer(Modifier.width(10.dp))
        Text("· ${(rank.progress * 100).toInt()}%", color = RankRail.faint, fontFamily = sans, fontSize = 13.sp)
        Spacer(Modifier.weight(1f))
        Icon(Icons.Outlined.Sync, "Sync", tint = RankRail.faint, modifier = Modifier.padding(end = 16.dp))
        Icon(Icons.Outlined.Settings, "Settings", tint = RankRail.faint)
    }
}
