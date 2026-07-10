package com.todo.desktop.demos.rank

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.todo.desktop.demos.DemoData
import com.todo.desktop.demos.Rarity
import com.todo.desktop.demos.defaultColor

private data class Tier(val emoji: String, val name: String, val rarity: Rarity)

private val TIERS = listOf(
    Tier("🥉", "Bronze", Rarity.COMMON),
    Tier("🥈", "Silver", Rarity.UNCOMMON),
    Tier("🥇", "Gold", Rarity.RARE),
    Tier("💎", "Platinum", Rarity.EPIC),
    Tier("👑", "Legend", Rarity.LEGEND),
)

/** Design 9 — CONSTELLATION. Rank-tier nodes on the rail line; current tier lit, rest dim. */
@Composable
fun ConstellationDemo() {
    RankDemoScaffold { serif, sans, mono ->
        val rank = DemoData.rank
        val currentIndex = TIERS.indexOfFirst { it.name == rank.name }.let { if (it < 0) 0 else it }
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                Box(Modifier.fillMaxWidth().height(2.dp).padding(top = 14.dp).background(RankRail.rail))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TIERS.forEachIndexed { i, tier ->
                        val active = i == currentIndex
                        val past = i < currentIndex
                        val color = if (active || past) tier.rarity.defaultColor() else RankRail.faint
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                Modifier
                                    .size(if (active) 40.dp else 28.dp)
                                    .clip(CircleShape)
                                    .background(if (active) color.copy(alpha = 0.22f) else RankRail.bg)
                                    .border(2.dp, color, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(tier.emoji, fontSize = if (active) 18.sp else 13.sp)
                            }
                            if (active) {
                                Text(tier.name, color = RankRail.text, fontFamily = serif, fontSize = 12.sp, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }
            Text(
                "${rank.mmrRemaining} MMR to ${TIERS.getOrNull(currentIndex + 1)?.name ?: "max rank"}",
                color = RankRail.faint,
                fontFamily = mono,
                fontSize = 12.sp,
            )
        }
    }
}
