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
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private object Deck {
    val bg = Color(0xFF171512)
    val card = Color(0xFF221F1A)
    val cardHi = Color(0xFF2B2721)
    val edge = Color(0xFF3A352C)
    val text = Color(0xFFEFEAE0)
    val dim = Color(0xFFA69E8E)
    val faint = Color(0xFF6B6455)
    val green = Color(0xFF8FBF7F)

    fun tint(r: Rarity): Color = r.defaultColor().copy(alpha = 0.10f).compositeOver(card)
}

/** Design 3 — DECK. The day as a physical card deck; swipe the front card away to complete. */
@Composable
fun DeckDemo(mode: DemoMode) {
    val sans = interFamily()
    val mono = monoFamily()
    Box(Modifier.fillMaxSize().background(Deck.bg)) {
        Column(Modifier.fillMaxSize()) {
            DeckTop(sans, mono)
            if (mode == DemoMode.MAIN) DeckMain(sans, mono) else DeckEditor(sans, mono)
        }
    }
}

@Composable
private fun DeckTop(sans: FontFamily, mono: FontFamily) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 22.dp, end = 16.dp, top = 22.dp),
    ) {
        Text("🥉", fontSize = 20.sp)
        Spacer(Modifier.width(10.dp))
        Text("Bronze", color = Deck.text, fontFamily = sans, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(10.dp))
        Text("34%", color = Deck.faint, fontFamily = mono, fontSize = 13.sp)
        Spacer(Modifier.weight(1f))
        Icon(Icons.Outlined.Sync, "Sync", tint = Deck.faint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(16.dp))
        Icon(Icons.Outlined.Settings, "Settings", tint = Deck.faint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun DeckMain(sans: FontFamily, mono: FontFamily) {
    val queue = DemoData.main // next first
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 18.dp)) {
        Spacer(Modifier.weight(1f))
        // Upcoming cards peek as stacked headers (farthest at top)
        queue.drop(1).reversed().forEach { task ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .background(Deck.tint(task.rarity))
                    .border(1.dp, Deck.edge, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                Text(task.emoji, fontSize = 18.sp)
                Spacer(Modifier.width(12.dp))
                Text(task.title, color = Deck.dim, fontFamily = sans, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(task.timeLabel, color = Deck.faint, fontFamily = mono, fontSize = 12.sp)
            }
        }
        // Front card: the next task, drawn mid-swipe with the ✓ revealed beneath
        Box(Modifier.fillMaxWidth().height(300.dp)) {
            Box(
                Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Deck.green.copy(alpha = 0.14f))
                    .border(2.dp, Deck.green.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.CenterStart,
            ) {
                Column(Modifier.padding(start = 26.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Check, null, tint = Deck.green, modifier = Modifier.size(36.dp))
                    Text("+600", color = Deck.green, fontFamily = mono, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                }
            }
            FrontCard(queue.first(), sans, mono, Modifier.offset(x = 26.dp, y = (-4).dp).rotate(2f))
        }
    }
}

@Composable
private fun FrontCard(task: DemoTask, sans: FontFamily, mono: FontFamily, modifier: Modifier) {
    val rc = task.rarity.defaultColor()
    Column(
        modifier
            .fillMaxWidth()
            .height(300.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Deck.cardHi)
            .border(1.dp, Deck.edge, RoundedCornerShape(20.dp))
            .padding(22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(task.timeLabel, color = Deck.faint, fontFamily = mono, fontSize = 13.sp)
            Spacer(Modifier.weight(1f))
            Text(
                task.rarity.label.uppercase(),
                color = rc, fontFamily = sans, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp,
                modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(rc.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        Text(task.emoji, fontSize = 54.sp)
        Spacer(Modifier.height(10.dp))
        Text(task.title, color = Deck.text, fontFamily = sans, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("${task.countdown} · +${task.points} pts", color = Deck.dim, fontFamily = mono, fontSize = 14.sp)
        Spacer(Modifier.weight(1f))
        // Actions on the card's lower edge, thumb side: done big, skip small (cheaper than fail)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("swipe → to finish", color = Deck.faint, fontFamily = sans, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(
                    Modifier.size(46.dp).clip(CircleShape).border(2.dp, Deck.dim, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.SkipNext, "Skip", tint = Deck.dim, modifier = Modifier.size(22.dp)) }
                Text("−${task.skipPenalty}", color = Deck.faint, fontFamily = mono, fontSize = 10.sp)
            }
            Spacer(Modifier.width(14.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(
                    Modifier.size(62.dp).clip(CircleShape).background(Deck.green),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Check, "Done", tint = Deck.bg, modifier = Modifier.size(30.dp)) }
                Text("+${task.points}", color = Deck.green, fontFamily = mono, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun DeckEditor(sans: FontFamily, mono: FontFamily) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom),
    ) {
        DemoData.editor.forEach { task ->
            val rc = task.rarity.defaultColor()
            if (task.isFolder) {
                // Folder = labeled divider card
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Deck.tint(task.rarity))
                        .border(1.dp, rc.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 18.dp, vertical = 15.dp),
                ) {
                    Text(task.emoji, fontSize = 22.sp)
                    Spacer(Modifier.width(12.dp))
                    Text(task.title, color = Deck.text, fontFamily = sans, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("2 cards", color = Deck.faint, fontFamily = mono, fontSize = 11.sp)
                    Spacer(Modifier.width(10.dp))
                    Text(if (task.expanded) "▾" else "▸", color = Deck.dim, fontSize = 17.sp)
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = (task.depth * 26).dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Deck.card)
                        .border(1.dp, Deck.edge, RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                ) {
                    Text(task.emoji, fontSize = 18.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(task.title, color = Deck.text, fontFamily = sans, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            (if (task.points > 0) "+${task.points} · " else "") + task.timeLabel,
                            color = Deck.faint, fontFamily = mono, fontSize = 11.sp,
                        )
                    }
                    Box(Modifier.size(10.dp).clip(CircleShape).background(rc))
                }
            }
        }
        // Add = a card stub at the bottom of the stack
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .border(2.dp, Deck.faint, RoundedCornerShape(12.dp))
                .padding(vertical = 13.dp),
        ) {
            Icon(Icons.Rounded.Add, "Add", tint = Deck.dim, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("New card", color = Deck.dim, fontFamily = sans, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
