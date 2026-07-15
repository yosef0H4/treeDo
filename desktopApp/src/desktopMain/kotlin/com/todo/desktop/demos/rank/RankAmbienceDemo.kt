package com.todo.desktop.demos.rank

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.todo.desktop.demos.DemoData
import com.todo.desktop.demos.defaultColor
import com.todo.desktop.demos.frauncesFamily
import com.todo.desktop.demos.interFamily
import com.todo.desktop.demos.monoFamily
import kotlin.random.Random
import kotlinx.coroutines.delay

/**
 * Variant 23 — how the ordinary main screen sits once you HOLD a given rank
 * (the settled state the rank-up ceremony lands in). The ambient tint and the
 * density of idle rising embers both scale with tier: Bronze is barely more
 * than the plain dark screen, Grand Master visibly owns the room.
 *
 * TODO_DEMO_RANK=0..6 pins a rank for deterministic screenshots; unset, it
 * cycles through all ranks every 4 seconds.
 */
@Composable
fun RankAmbienceDemo() {
    val serif = frauncesFamily()
    val sans = interFamily()
    val mono = monoFamily()

    val pinned = remember { System.getenv("TODO_DEMO_RANK")?.toIntOrNull()?.coerceIn(0, 6) }
    var rankIndex by remember { mutableIntStateOf(pinned ?: 0) }
    val rank = RankLadder[rankIndex]
    val tierT = rank.tier / 6f

    if (pinned == null) {
        LaunchedEffect(Unit) {
            while (true) {
                delay(4000)
                rankIndex = (rankIndex + 1) % RankLadder.size
            }
        }
    }

    val field = remember { ParticleField() }
    var frame by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { }
            field.step()
            frame++
        }
    }

    val strength = 0.07f + tierT * 0.16f
    Box(Modifier.fillMaxSize().background(RankRail.bg)) {
        Canvas(Modifier.fillMaxSize()) {
            frame
            if (Random.nextFloat() < (0.02f + tierT * tierT * 0.30f)) {
                field.spawnIdle(size.width, size.height)
            }
            drawRect(
                Brush.radialGradient(
                    colors = listOf(rank.color.copy(alpha = strength), Color.Transparent),
                    center = Offset(size.width / 2f, size.height * 1.05f),
                    radius = size.height * 1.1f,
                ),
            )
            for (e in field.embers) {
                drawCircle(rank.color.copy(alpha = e.life * 0.8f), radius = e.radius * e.life, center = Offset(e.x, e.y))
            }
        }
        Column(Modifier.fillMaxSize()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().elementScrim().padding(start = 24.dp, end = 16.dp, top = 22.dp, bottom = 12.dp),
            ) {
                Text(rank.label, color = rank.color, fontFamily = serif, fontSize = 18.sp)
                Spacer(Modifier.width(10.dp))
                Text("· 34%", color = RankRail.faint, fontFamily = sans, fontSize = 13.sp)
                Spacer(Modifier.weight(1f))
                Icon(Icons.Outlined.Sync, "Sync", tint = RankRail.faint, modifier = Modifier.padding(end = 16.dp))
                Icon(Icons.Outlined.Settings, "Settings", tint = RankRail.faint)
            }
            Spacer(Modifier.weight(1f))
            DemoData.main.forEach { task ->
                val rc = task.rarity.defaultColor()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().elementScrim().padding(horizontal = 24.dp, vertical = 14.dp),
                ) {
                    Text(task.emoji, fontSize = 20.sp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(task.title, color = RankRail.text, fontFamily = serif, fontSize = 19.sp)
                        Text(task.countdown, color = RankRail.faint, fontFamily = mono, fontSize = 12.sp)
                    }
                    if (task.points > 0) Text("+${task.points}", color = rc, fontFamily = sans, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}
