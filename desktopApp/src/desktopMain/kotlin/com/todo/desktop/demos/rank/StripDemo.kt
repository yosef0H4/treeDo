package com.todo.desktop.demos.rank

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.todo.desktop.demos.DemoData
import com.todo.desktop.demos.Rarity
import com.todo.desktop.demos.defaultColor

/** Design 8 — STRIP. A slim segmented XP bar, game-HUD style; rank name inline with the fill. */
@Composable
fun StripDemo() {
    RankDemoScaffold { serif, sans, mono ->
        val rank = DemoData.rank
        val segments = 8
        val filled = (segments * rank.progress).toInt().coerceIn(0, segments)
        val accent = Rarity.RARE.defaultColor()
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(rank.name, color = RankRail.text, fontFamily = serif, fontSize = 20.sp)
                Spacer(Modifier.weight(1f))
                Text("${rank.mmrRemaining} to next", color = RankRail.faint, fontFamily = mono, fontSize = 12.sp)
            }
            Row(Modifier.fillMaxWidth().height(10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(segments) { i ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (i < filled) accent else RankRail.rail),
                    ) {}
                }
            }
        }
    }
}
