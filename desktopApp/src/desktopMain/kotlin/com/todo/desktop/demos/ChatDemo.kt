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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private object Chat {
    val bg = Color(0xFF12151B)
    val bubble = Color(0xFF1F242E)
    val bubbleMine = Color(0xFF2A4234)
    val bar = Color(0xFF181C24)
    val field = Color(0xFF222834)
    val text = Color(0xFFE9ECF1)
    val dim = Color(0xFF9199A8)
    val faint = Color(0xFF5C6472)
    val green = Color(0xFF87C79B)
    val red = Color(0xFFD98880)
}

/** Design 5 — CHAT. The day talks to you; you answer with your thumb. */
@Composable
fun ChatDemo(mode: DemoMode) {
    val sans = interFamily()
    val mono = monoFamily()
    Column(Modifier.fillMaxSize().background(Chat.bg)) {
        ChatHeader(sans, mono)
        if (mode == DemoMode.MAIN) ChatMain(sans, mono) else ChatEditor(sans, mono)
    }
}

@Composable
private fun ChatHeader(sans: FontFamily, mono: FontFamily) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().background(Chat.bar).padding(horizontal = 16.dp, vertical = 13.dp),
        ) {
            Box(
                Modifier.size(42.dp).clip(CircleShape).background(Chat.field),
                contentAlignment = Alignment.Center,
            ) { Text("🥉", fontSize = 20.sp) }
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Today", color = Chat.text, fontFamily = sans, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("Bronze · 34% · 4 tasks left", color = Chat.dim, fontFamily = sans, fontSize = 12.sp)
            }
            Spacer(Modifier.weight(1f))
            Icon(Icons.Outlined.Sync, "Sync", tint = Chat.faint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(16.dp))
            Icon(Icons.Outlined.Settings, "Settings", tint = Chat.faint, modifier = Modifier.size(20.dp))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF222834)))
    }
}

@Composable
private fun TaskBubble(task: DemoTask, sans: FontFamily, mono: FontFamily, big: Boolean = false) {
    Row(verticalAlignment = Alignment.Bottom) {
        Box(
            Modifier.size(if (big) 40.dp else 34.dp).clip(CircleShape).background(task.rarity.defaultColor().copy(alpha = 0.28f)),
            contentAlignment = Alignment.Center,
        ) { Text(task.emoji, fontSize = if (big) 19.sp else 15.sp) }
        Spacer(Modifier.width(10.dp))
        Column(
            Modifier
                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 4.dp))
                .background(Chat.bubble)
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(task.title, color = Chat.text, fontFamily = sans, fontSize = if (big) 19.sp else 16.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "${task.timeLabel} · ${task.countdown}" + if (task.points > 0) " · +${task.points}" else "",
                color = Chat.dim, fontFamily = mono, fontSize = 11.sp,
            )
        }
    }
}

@Composable
private fun ChatMain(sans: FontFamily, mono: FontFamily) {
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).padding(horizontal = 14.dp).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.Bottom),
        ) {
            DayDivider("THIS MORNING", mono)
            // A completed task: my reply bubble on the right
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Column(
                    Modifier
                        .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp))
                        .background(Chat.bubbleMine)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text("✓ Morning run", color = Chat.text, fontFamily = sans, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("+300 pts", color = Chat.green, fontFamily = mono, fontSize = 11.sp)
                }
            }
            DayDivider("UP NEXT", mono)
            DemoData.main.drop(1).reversed().forEach { TaskBubble(it, sans, mono) }
            TaskBubble(DemoData.main.first(), sans, mono, big = true)
        }
        // Quick replies for the next task (thumb zone)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            QuickReply("✓ Done +600", Chat.green, sans, filled = true)
            QuickReply("⏭ Skip −60", Chat.dim, sans)
            QuickReply("✗ Fail −300", Chat.red, sans)
        }
        ComposerBar("Add a task…", sans)
    }
}

@Composable
private fun DayDivider(label: String, mono: FontFamily) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Box(Modifier.weight(1f).height(1.dp).background(Chat.field))
        Text(label, color = Chat.faint, fontFamily = mono, fontSize = 10.sp, letterSpacing = 2.sp, modifier = Modifier.padding(horizontal = 10.dp))
        Box(Modifier.weight(1f).height(1.dp).background(Chat.field))
    }
}

@Composable
private fun QuickReply(label: String, color: Color, sans: FontFamily, filled: Boolean = false) {
    Text(
        label,
        color = if (filled) Chat.bg else color,
        fontFamily = sans,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (filled) color else Color.Transparent)
            .border(1.5.dp, color, RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 10.dp),
    )
}

@Composable
private fun ComposerBar(hint: String, sans: FontFamily) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().background(Chat.bar).padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("🙂", fontSize = 20.sp)
        Text(
            hint,
            color = Chat.faint, fontFamily = sans, fontSize = 15.sp,
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(50)).background(Chat.field).padding(horizontal = 16.dp, vertical = 11.dp),
        )
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(Chat.green),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.AutoMirrored.Rounded.Send, "Add", tint = Chat.bg, modifier = Modifier.size(20.dp)) }
    }
}

@Composable
private fun ChatEditor(sans: FontFamily, mono: FontFamily) {
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).padding(horizontal = 14.dp).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Bottom),
        ) {
            DayDivider("PLAN — EDIT MODE", mono)
            DemoData.editor.forEach { task ->
                if (task.isFolder) {
                    // Folder = a thread header bubble
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(task.rarity.defaultColor().copy(alpha = 0.28f)),
                            contentAlignment = Alignment.Center,
                        ) { Text(task.emoji, fontSize = 19.sp) }
                        Spacer(Modifier.width(10.dp))
                        Column(
                            Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(Chat.field)
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(task.title, color = Chat.text, fontFamily = sans, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(10.dp))
                                Text("thread · 2", color = Chat.faint, fontFamily = mono, fontSize = 11.sp)
                                Spacer(Modifier.width(8.dp))
                                Text(if (task.expanded) "▾" else "▸", color = Chat.dim, fontSize = 14.sp)
                            }
                            Text(task.timeLabel, color = Chat.dim, fontFamily = mono, fontSize = 11.sp)
                        }
                    }
                } else {
                    Box(Modifier.padding(start = (task.depth * 34).dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (task.depth > 0) {
                                Box(Modifier.width(2.dp).height(44.dp).background(Chat.field))
                                Spacer(Modifier.width(12.dp))
                            }
                            TaskBubble(task, sans, mono)
                        }
                    }
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            QuickReply("✏️ Edit", Chat.dim, sans)
            QuickReply("📁 New folder", Chat.dim, sans)
            QuickReply("🕘 Set time", Chat.dim, sans)
        }
        ComposerBar("New task… (📝 + name + time)", sans)
    }
}
