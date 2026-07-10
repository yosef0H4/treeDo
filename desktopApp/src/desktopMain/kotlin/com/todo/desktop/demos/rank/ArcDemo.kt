package com.todo.desktop.demos.rank

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.todo.desktop.demos.DemoData
import com.todo.desktop.demos.Rarity
import com.todo.desktop.demos.defaultColor

/** Design 6 — ARC. A circular progress ring around the rank emoji; MMR-to-next as an arc sweep. */
@Composable
fun ArcDemo() {
    RankDemoScaffold { serif, _, mono -> ArcModuleContent(serif, mono) }
}

/** The ARC module content alone, reused by the background demos so they show the chosen module in context. */
@Composable
fun ArcModuleContent(serif: FontFamily, mono: FontFamily) {
    val rank = DemoData.rank
    Box(
        Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(148.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(148.dp)) {
                val stroke = 10.dp.toPx()
                val diameter = size.minDimension - stroke
                val topLeft = androidx.compose.ui.geometry.Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                val arcSize = Size(diameter, diameter)
                drawArc(
                    color = RankRail.rail,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                drawArc(
                    color = Rarity.RARE.defaultColor(),
                    startAngle = -90f,
                    sweepAngle = 360f * rank.progress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("🥉", fontSize = 30.sp)
                Text(rank.name, color = RankRail.text, fontFamily = serif, fontSize = 16.sp)
                Text("${(rank.progress * 100).toInt()}%", color = RankRail.faint, fontFamily = mono, fontSize = 11.sp)
            }
        }
    }
    Text(
        "${rank.mmrRemaining} MMR to next rank",
        color = RankRail.dim,
        fontFamily = mono,
        fontSize = 12.sp,
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}
