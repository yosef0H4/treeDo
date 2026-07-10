package com.todo.desktop.demos.rank

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
 * Shared scaffold for the rank-module demos: real top bar row, the demo's own
 * module content, then a few real-looking task rows below for context — so
 * each concept can be judged next to actual content, not in isolation.
 */
@Composable
fun RankDemoScaffold(module: @Composable (serif: FontFamily, sans: FontFamily, mono: FontFamily) -> Unit) {
    val serif = frauncesFamily()
    val sans = interFamily()
    val mono = monoFamily()
    Column(Modifier.fillMaxSize().background(RankRail.bg)) {
        TopBarRow(serif, sans)
        module(serif, sans, mono)
        Spacer(Modifier.padding(top = 8.dp))
        DemoData.main.take(3).forEach { task ->
            val rc = task.rarity.defaultColor()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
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
