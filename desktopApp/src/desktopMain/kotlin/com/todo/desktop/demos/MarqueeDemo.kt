package com.todo.desktop.demos

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private object Mq {
    val bg = Color(0xFF111111)
    val ink = Color(0xFFEDEDEA)
    val dim = Color(0xFF7D7D78)
    val faint = Color(0xFF4A4A46)
    val rule = Color(0xFF2C2C29)
    val panel = Color(0xFF1A1A18)
    val orange = Color(0xFFFF5C1F)
    val green = Color(0xFF7FBF6F)
}

/** Per-length step-down so long titles keep to one line at poster scale. */
private fun titleSize(title: String, base: Int): Int = when {
    title.length <= 8 -> base
    title.length <= 12 -> base * 3 / 4
    else -> base * 3 / 5
}

/** Design 2 — MARQUEE. The liked poster main, plus a working outline editor. */
@Composable
fun MarqueeDemo(mode: DemoMode) {
    val sans = interFamily()
    val mono = monoFamily()
    Column(Modifier.fillMaxSize().background(Mq.bg)) {
        MqMasthead(sans, mono)
        if (mode == DemoMode.MAIN) MqMain(sans, mono) else MqEditor(sans, mono)
    }
}

@Composable
private fun MqMasthead(sans: FontFamily, mono: FontFamily) {
    Column {
        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 18.dp),
        ) {
            Text("TODAY", color = Mq.ink, fontFamily = sans, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
            Spacer(Modifier.width(16.dp))
            Icon(Icons.Outlined.Sync, "Sync", tint = Mq.faint, modifier = Modifier.size(18.dp).align(Alignment.CenterVertically))
            Spacer(Modifier.width(12.dp))
            Icon(Icons.Outlined.Settings, "Settings", tint = Mq.faint, modifier = Modifier.size(18.dp).align(Alignment.CenterVertically))
            Spacer(Modifier.weight(1f))
            Text("BRONZE", color = Mq.dim, fontFamily = mono, fontSize = 12.sp, letterSpacing = 2.sp)
            Spacer(Modifier.width(10.dp))
            Text("34", color = Mq.orange, fontFamily = sans, fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
            Text("%", color = Mq.orange, fontFamily = sans, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 3.dp))
        }
        Box(Modifier.fillMaxWidth().height(4.dp).background(Mq.ink))
    }
}

@Composable
private fun MqMain(sans: FontFamily, mono: FontFamily) {
    val stack = DemoData.main.reversed()
    Column(
        Modifier.fillMaxSize().padding(bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp, Alignment.Bottom),
    ) {
        stack.forEachIndexed { i, task ->
            val isNext = i == stack.lastIndex
            if (i > 0) Box(Modifier.fillMaxWidth().height(2.dp).background(Mq.rule))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = if (isNext) 22.dp else 16.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.width(58.dp),
                ) {
                    Text(task.emoji, fontSize = 15.sp)
                    Text(task.timeLabel, color = Mq.faint, fontFamily = mono, fontSize = 10.sp)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        task.title.uppercase(),
                        color = if (isNext) Mq.orange else Mq.ink,
                        fontFamily = sans,
                        fontSize = titleSize(task.title, if (isNext) 52 else 40).sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-1.5).sp,
                        maxLines = 1,
                    )
                    Text(
                        (if (task.points > 0) "+${task.points} PTS · " else "") + task.countdown.uppercase(),
                        color = Mq.dim, fontFamily = mono, fontSize = 11.sp, letterSpacing = 1.sp,
                    )
                    if (isNext) {
                        // Action menu open on the next task: done / skip / fail with point deltas
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MqAction("✓ DONE", "+${task.points}", Mq.green, sans, mono, filled = true)
                            MqAction("» SKIP", "−${task.skipPenalty}", Mq.dim, sans, mono)
                            MqAction("✕ FAIL", "−${task.failPenalty}", Mq.orange, sans, mono)
                        }
                    }
                }
                Box(
                    Modifier.width(8.dp).height(if (isNext) 88.dp else 48.dp).background(if (isNext) Mq.orange else Mq.rule),
                )
                Spacer(Modifier.width(10.dp))
            }
        }
    }
}

@Composable
private fun MqAction(label: String, delta: String, color: Color, sans: FontFamily, mono: FontFamily, filled: Boolean = false) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .background(if (filled) color else Color.Transparent)
            .border(2.dp, color)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(label, color = if (filled) Mq.bg else color, fontFamily = sans, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Text(delta, color = if (filled) Mq.bg else color, fontFamily = mono, fontSize = 11.sp)
    }
}

@Composable
private fun MqEditor(sans: FontFamily, mono: FontFamily) {
    Column(Modifier.fillMaxSize()) {
        // Outline: folders get the orange chapter rule; children are clean lines with drag handles
        Column(
            Modifier.weight(1f).padding(bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp, Alignment.Bottom),
        ) {
            DemoData.editor.forEach { task ->
                if (task.isFolder) {
                    Box(Modifier.fillMaxWidth().height(3.dp).background(Mq.orange))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    ) {
                        Text(task.emoji, fontSize = 18.sp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            task.title.uppercase(),
                            color = Mq.ink, fontFamily = sans,
                            fontSize = titleSize(task.title, 34).sp,
                            fontWeight = FontWeight.Bold, letterSpacing = (-1).sp, maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                        Text(if (task.expanded) "▾" else "▸", color = Mq.orange, fontSize = 20.sp)
                    }
                } else {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Mq.rule))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (18 + task.depth * 24).dp, end = 18.dp, top = 13.dp, bottom = 13.dp),
                    ) {
                        Text("≡", color = Mq.faint, fontSize = 17.sp)
                        Spacer(Modifier.width(14.dp))
                        Text(task.emoji, fontSize = 15.sp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            task.title,
                            color = Mq.ink, fontFamily = sans, fontSize = 19.sp, fontWeight = FontWeight.Medium,
                            maxLines = 1, modifier = Modifier.weight(1f),
                        )
                        if (task.points > 0) {
                            Text("+${task.points}", color = Mq.orange, fontFamily = mono, fontSize = 12.sp)
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(task.timeLabel, color = Mq.faint, fontFamily = mono, fontSize = 11.sp)
                    }
                }
            }
        }
        // Bottom add bar (thumb zone)
        Box(Modifier.fillMaxWidth().height(2.dp).background(Mq.rule))
        Row(modifier = Modifier.fillMaxWidth().background(Mq.panel).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "+ TASK",
                color = Mq.bg, fontFamily = sans, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                modifier = Modifier.weight(1f).background(Mq.ink).padding(vertical = 13.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Text(
                "+ FOLDER",
                color = Mq.ink, fontFamily = sans, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                modifier = Modifier.weight(1f).border(2.dp, Mq.ink).padding(vertical = 13.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}
