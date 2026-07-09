package com.todo.desktop.demos

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private object Tk {
    val bg = Color(0xFF161210)
    val paper = Color(0xFF262019)
    val paperHi = Color(0xFF2E271E)
    val edge = Color(0xFF453B2D)
    val text = Color(0xFFF0E7D8)
    val dim = Color(0xFFB3A78F)
    val faint = Color(0xFF75694F)
    val red = Color(0xFFC9564A)
    val green = Color(0xFF9DBF7C)
}

/** Design 4 — TICKET. Tasks as perforated ticket stubs; tear the stub off to complete. */
@Composable
fun TicketDemo(mode: DemoMode) {
    val sans = interFamily()
    val mono = monoFamily()
    Column(Modifier.fillMaxSize().background(Tk.bg)) {
        TkTop(sans, mono)
        if (mode == DemoMode.MAIN) TkMain(sans, mono) else TkEditor(sans, mono)
    }
}

@Composable
private fun TkTop(sans: FontFamily, mono: FontFamily) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 22.dp, end = 16.dp, top = 22.dp),
    ) {
        Text("ADMIT · BRONZE", color = Tk.dim, fontFamily = mono, fontSize = 13.sp, letterSpacing = 2.sp)
        Spacer(Modifier.width(12.dp))
        Text("34%", color = Tk.faint, fontFamily = mono, fontSize = 13.sp)
        Spacer(Modifier.weight(1f))
        Icon(Icons.Outlined.Sync, "Sync", tint = Tk.faint, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(16.dp))
        Icon(Icons.Outlined.Settings, "Settings", tint = Tk.faint, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun Perforation(height: androidx.compose.ui.unit.Dp) {
    Canvas(Modifier.width(2.dp).height(height)) {
        drawLine(
            Tk.bg,
            Offset(size.width / 2, 0f),
            Offset(size.width / 2, size.height),
            strokeWidth = size.width,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 9f)),
        )
    }
}

@Composable
private fun TkMain(sans: FontFamily, mono: FontFamily) {
    val stack = DemoData.main.reversed() // next task at the bottom
    Column(
        Modifier.fillMaxSize().padding(horizontal = 16.dp).padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Bottom),
    ) {
        stack.forEachIndexed { i, task ->
            val isNext = i == stack.lastIndex
            if (isNext) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Action menu open on the next ticket: rubber-stamp choices
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(start = 6.dp)) {
                        Stamp("PUNCH +${task.points}", Tk.green, mono, rotation = -2f)
                        Stamp("VOID −${task.skipPenalty}", Tk.dim, mono, rotation = 1f)
                        Stamp("BURN −${task.failPenalty}", Tk.red, mono, rotation = -1f)
                    }
                    TornTicket(task, sans, mono)
                }
            } else {
                Ticket(task, sans, mono, tall = false)
            }
        }
    }
}

@Composable
private fun Stamp(label: String, color: Color, mono: FontFamily, rotation: Float) {
    Text(
        label,
        color = color, fontFamily = mono, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp,
        modifier = Modifier
            .rotate(rotation)
            .border(2.dp, color, RoundedCornerShape(4.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

@Composable
private fun Ticket(task: DemoTask, sans: FontFamily, mono: FontFamily, tall: Boolean) {
    val rc = task.rarity.defaultColor()
    val h = if (tall) 110.dp else 88.dp
    Row(
        modifier = Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(12.dp)).background(Tk.paper),
    ) {
        // Body
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(start = 16.dp)) {
            Text(task.emoji, fontSize = if (tall) 30.sp else 24.sp)
            Spacer(Modifier.width(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(task.title, color = Tk.text, fontFamily = sans, fontSize = if (tall) 22.sp else 17.sp, fontWeight = FontWeight.Bold)
                Text(
                    "№ ${task.timeLabel.replace(":", "")} · ${task.rarity.label.uppercase()} · ${task.countdown.uppercase()}",
                    color = Tk.faint, fontFamily = mono, fontSize = 10.sp, letterSpacing = 1.sp,
                )
            }
        }
        Perforation(h)
        // Tear-off stub: the points
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.width(78.dp).fillMaxHeight().background(rc.copy(alpha = 0.13f)),
        ) {
            Text(if (task.points > 0) "+${task.points}" else "±0", color = rc, fontFamily = mono, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text("PTS", color = Tk.faint, fontFamily = mono, fontSize = 9.sp, letterSpacing = 2.sp)
        }
    }
}

/** The next ticket, mid-tear: stub separated and tilted. */
@Composable
private fun TornTicket(task: DemoTask, sans: FontFamily, mono: FontFamily) {
    val rc = task.rarity.defaultColor()
    Row(verticalAlignment = Alignment.CenterVertically) {
        // Body (kept)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .height(110.dp)
                .clip(RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp, topEnd = 4.dp, bottomEnd = 4.dp))
                .background(Tk.paperHi)
                .padding(start = 16.dp),
        ) {
            Text(task.emoji, fontSize = 30.sp)
            Spacer(Modifier.width(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(task.title, color = Tk.text, fontFamily = sans, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    "№ ${task.timeLabel.replace(":", "")} · ${task.rarity.label.uppercase()} · ${task.countdown.uppercase()}",
                    color = Tk.faint, fontFamily = mono, fontSize = 10.sp, letterSpacing = 1.sp,
                )
                Text("tear stub to punch ✂", color = Tk.dim, fontFamily = sans, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.width(10.dp))
        // Stub (torn away, tilted)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .rotate(7f)
                .offset(y = (-4).dp)
                .width(78.dp)
                .height(102.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(rc.copy(alpha = 0.20f))
                .border(1.dp, rc.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
        ) {
            Text("+${task.points}", color = rc, fontFamily = mono, fontSize = 17.sp, fontWeight = FontWeight.Medium)
            Text("PTS", color = Tk.dim, fontFamily = mono, fontSize = 9.sp, letterSpacing = 2.sp)
        }
    }
}

@Composable
private fun TkEditor(sans: FontFamily, mono: FontFamily) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Column(
            Modifier.weight(1f).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.Bottom),
        ) {
            DemoData.editor.forEach { task ->
                val rc = task.rarity.defaultColor()
                if (task.isFolder) {
                    // Folder = ticket book: stacked edge + count badge
                    Box {
                        Box(
                            Modifier
                                .matchParentSize()
                                .offset(x = 4.dp, y = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Tk.paper.copy(alpha = 0.55f)),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Tk.paperHi)
                                .border(1.dp, Tk.edge, RoundedCornerShape(12.dp))
                                .padding(horizontal = 16.dp, vertical = 15.dp),
                        ) {
                            Text(task.emoji, fontSize = 24.sp)
                            Spacer(Modifier.width(12.dp))
                            Text(task.title, color = Tk.text, fontFamily = sans, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(
                                "BOOK ×2",
                                color = Tk.dim, fontFamily = mono, fontSize = 10.sp, letterSpacing = 1.sp,
                                modifier = Modifier.border(1.dp, Tk.edge, RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(if (task.expanded) "▾" else "▸", color = Tk.dim, fontSize = 16.sp)
                        }
                    }
                } else {
                    Box(Modifier.padding(start = (task.depth * 26).dp)) {
                        Ticket(task, sans, mono, tall = false)
                    }
                }
            }
        }
        // Bottom add bar: blank ticket
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(2.dp, Tk.faint, RoundedCornerShape(12.dp))
                .padding(vertical = 14.dp),
        ) {
            Text("＋ ISSUE NEW TICKET", color = Tk.dim, fontFamily = mono, fontSize = 13.sp, letterSpacing = 2.sp)
        }
    }
}
