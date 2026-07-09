package com.todo.desktop.demos

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private object Rail {
    val bg = Color(0xFF0D1421)
    val rail = Color(0xFF223049)
    val node = Color(0xFF15202F)
    val sheet = Color(0xFF16233A)
    val field = Color(0xFF1E2C46)
    val text = Color(0xFFE8EBF2)
    val dim = Color(0xFF8B94A8)
    val faint = Color(0xFF5A6377)
    val green = Color(0xFF6FBF8B)
}

/** Design 1 — RAIL. The liked timeline, refined: equal rows, one emphasis device, visible actions. */
@Composable
fun RailDemo(mode: DemoMode) {
    val serif = frauncesFamily()
    val sans = interFamily()
    val mono = monoFamily()
    Box(Modifier.fillMaxSize().background(Rail.bg)) {
        // Right-edge time rail (thumb side)
        Box(
            Modifier.align(Alignment.CenterEnd).padding(end = 43.dp).width(2.dp).fillMaxHeight().background(Rail.rail),
        )
        Column(Modifier.fillMaxSize()) {
            RailTopStrip(serif, sans)
            if (mode == DemoMode.MAIN) RailMain(serif, sans, mono) else RailEditor(serif, sans, mono)
        }
        if (mode == DemoMode.MAIN) {
            // Add: round FAB bottom-left (rail owns the right edge)
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 20.dp, bottom = 24.dp)
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(Rail.text),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Add, "Add task", tint = Rail.bg, modifier = Modifier.size(30.dp))
            }
        } else {
            RailEditSheet(sans, mono, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun RailTopStrip(serif: FontFamily, sans: FontFamily) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 22.dp),
    ) {
        Text("Bronze", color = Rail.dim, fontFamily = serif, fontSize = 18.sp)
        Spacer(Modifier.width(10.dp))
        Text("· 34%", color = Rail.faint, fontFamily = sans, fontSize = 13.sp)
        Spacer(Modifier.weight(1f))
        Icon(Icons.Outlined.Sync, "Sync", tint = Rail.faint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(16.dp))
        Icon(Icons.Outlined.Settings, "Settings", tint = Rail.faint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun RailMain(serif: FontFamily, sans: FontFamily, mono: FontFamily) {
    val stack = DemoData.main.reversed() // next task at the bottom
    Column(
        Modifier.fillMaxSize().padding(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp, Alignment.Bottom),
    ) {
        stack.forEachIndexed { i, task ->
            val isNext = i == stack.lastIndex
            if (isNext) {
                // Next task shown mid-swipe-right: green ✓ reveal strip on the left,
                // row content nudged right but kept fully on screen (node stays on the rail).
                Box(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .width(86.dp)
                            .fillMaxHeight()
                            .background(Rail.green.copy(alpha = 0.16f))
                            .padding(vertical = 20.dp),
                    ) {
                        Icon(Icons.Rounded.Check, null, tint = Rail.green, modifier = Modifier.size(26.dp))
                        Text("+${task.points}", color = Rail.green, fontFamily = mono, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                    Box(Modifier.padding(start = 86.dp).background(Rail.bg)) {
                        RailRow(task, isNext = true, serif, sans, mono)
                    }
                }
            } else {
                RailRow(task, isNext = false, serif, sans, mono)
            }
        }
    }
}

@Composable
private fun RailRow(task: DemoTask, isNext: Boolean, serif: FontFamily, sans: FontFamily, mono: FontFamily) {
    val rc = task.rarity.defaultColor()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp),
    ) {
        Spacer(Modifier.width(24.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp), horizontalAlignment = Alignment.End) {
            Text(task.title, color = Rail.text, fontFamily = serif, fontSize = 24.sp, textAlign = TextAlign.End)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (task.points > 0) {
                    Text("+${task.points}", color = rc, fontFamily = sans, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                if (isNext) {
                    // The one emphasis device: countdown chip on the next task
                    Text(
                        task.countdown,
                        color = Rail.bg, fontFamily = mono, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(Rail.text).padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                } else {
                    Text(task.timeLabel, color = Rail.faint, fontFamily = mono, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.width(16.dp))
        // Node on the rail: filled = next, outline = rest
        Box(Modifier.width(88.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(if (isNext) rc else Rail.node)
                    .border(2.dp, if (isNext) rc else rc.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(task.emoji, fontSize = 21.sp)
            }
        }
    }
}

@Composable
private fun RailEditor(serif: FontFamily, sans: FontFamily, mono: FontFamily) {
    Column(
        Modifier.fillMaxSize().padding(bottom = 300.dp), // leave room for the edit sheet
        verticalArrangement = Arrangement.spacedBy(0.dp, Alignment.Bottom),
    ) {
        DemoData.editor.reversed().forEach { task ->
            val rc = task.rarity.defaultColor()
            val isChild = task.depth > 0
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            ) {
                Spacer(Modifier.width(24.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp), horizontalAlignment = Alignment.End) {
                    Text(
                        task.title,
                        color = Rail.text,
                        fontFamily = serif,
                        fontSize = if (task.isFolder) 22.sp else 18.sp,
                        fontWeight = if (task.isFolder) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = TextAlign.End,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (task.points > 0) Text("+${task.points}", color = rc, fontFamily = sans, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(task.timeLabel, color = Rail.faint, fontFamily = mono, fontSize = 12.sp)
                        if (task.canExpand) Text(if (task.expanded) "▾" else "▸", color = Rail.dim, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.width(16.dp))
                Box(Modifier.width(if (isChild) 132.dp else 88.dp), contentAlignment = Alignment.CenterStart) {
                    if (isChild) {
                        Box(
                            Modifier.align(Alignment.CenterEnd).padding(end = 43.dp).width(46.dp).height(2.dp).background(Rail.rail),
                        )
                    }
                    Box(
                        Modifier
                            .size(if (task.isFolder) 46.dp else 38.dp)
                            .clip(CircleShape)
                            .background(Rail.node)
                            .border(2.dp, rc, CircleShape)
                            .align(if (isChild) Alignment.CenterStart else Alignment.Center),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(task.emoji, fontSize = if (task.isFolder) 19.sp else 15.sp)
                    }
                }
            }
        }
    }
}

/** Bottom sheet: editing "Write proposal" — name, emoji row, time, rarity. */
@Composable
private fun RailEditSheet(sans: FontFamily, mono: FontFamily, modifier: Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
            .background(Rail.sheet)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).width(36.dp).height(4.dp).clip(CircleShape).background(Rail.faint))
        // Name field with emoji slot
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Rail.field).padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Text("📝", fontSize = 22.sp)
            Text("Write proposal", color = Rail.text, fontFamily = sans, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
        // Emoji picker row
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("📝", "💼", "✍️", "📊", "🧾", "📚").forEachIndexed { i, e ->
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(if (i == 0) Rail.field else Color.Transparent)
                        .border(if (i == 0) 2.dp else 1.dp, if (i == 0) Rail.text else Rail.rail, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Text(e, fontSize = 18.sp) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "09:30",
                color = Rail.text, fontFamily = mono, fontSize = 15.sp,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Rail.field).padding(horizontal = 14.dp, vertical = 9.dp),
            )
            listOf(Rarity.RARE, Rarity.EPIC, Rarity.LEGEND).forEach { r ->
                val selected = r == Rarity.EPIC
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (selected) r.defaultColor() else r.defaultColor().copy(alpha = 0.25f))
                        .border(if (selected) 2.dp else 0.dp, Rail.text, CircleShape),
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                "Save",
                color = Rail.bg, fontFamily = sans, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Rail.green).padding(horizontal = 22.dp, vertical = 10.dp),
            )
        }
    }
}
