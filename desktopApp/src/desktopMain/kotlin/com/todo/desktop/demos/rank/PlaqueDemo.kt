package com.todo.desktop.demos.rank

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.todo.desktop.demos.DemoData
import com.todo.desktop.demos.Rarity
import com.todo.desktop.demos.defaultColor

/** Design 10 — PLAQUE. Understated typographic treatment: big serif rank name, thin progress rule beneath. */
@Composable
fun PlaqueDemo() {
    RankDemoScaffold { serif, sans, mono ->
        val rank = DemoData.rank
        val accent = Rarity.RARE.defaultColor()
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                rank.name.uppercase(),
                color = RankRail.text,
                fontFamily = serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 40.sp,
                textAlign = TextAlign.Center,
            )
            Box(Modifier.fillMaxWidth().height(2.dp)) {
                Box(Modifier.fillMaxWidth().height(2.dp).background(RankRail.rail))
                Box(
                    Modifier
                        .width((rank.progress * 372).dp)
                        .height(2.dp)
                        .background(accent),
                )
            }
            Text(
                "${(rank.progress * 100).toInt()}%   ·   ${rank.mmrRemaining} MMR to next",
                color = RankRail.faint,
                fontFamily = mono,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}
