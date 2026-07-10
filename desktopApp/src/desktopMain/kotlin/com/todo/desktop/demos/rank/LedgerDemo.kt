package com.todo.desktop.demos.rank

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.todo.desktop.demos.DemoData

/** Design 7 — LEDGER. A monospace receipt-style readout: rank, MMR, delta-to-next as line items. */
@Composable
fun LedgerDemo() {
    RankDemoScaffold { _, _, mono ->
        val rank = DemoData.rank
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LedgerLine("RANK", rank.name.uppercase(), mono)
            LedgerLine("PROGRESS", "${(rank.progress * 100).toInt()}%", mono)
            LedgerLine("MMR TO NEXT", rank.mmrRemaining, mono)
        }
    }
}

@Composable
private fun LedgerLine(label: String, value: String, mono: androidx.compose.ui.text.font.FontFamily) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, color = RankRail.faint, fontFamily = mono, fontSize = 12.sp, letterSpacing = 1.sp)
        DotLeader(mono, Modifier.weight(1f).padding(horizontal = 6.dp))
        Text(value, color = RankRail.text, fontFamily = mono, fontSize = 12.sp)
    }
}

@Composable
private fun RowScope.DotLeader(mono: androidx.compose.ui.text.font.FontFamily, modifier: Modifier) {
    Text("··············································", color = RankRail.rail, fontFamily = mono, fontSize = 12.sp, maxLines = 1, modifier = modifier)
}
