package com.todo.desktop.demos.rank

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.todo.desktop.demos.DemoData
import com.todo.desktop.demos.defaultColor
import com.todo.desktop.demos.frauncesFamily
import com.todo.desktop.demos.interFamily
import com.todo.desktop.demos.monoFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope

/**
 * Variant 22 — rank-up ceremony. Auto-cycles Bronze → Grand Master (click anywhere
 * to skip ahead). Three beats per promotion, borrowed from ranked-game promotion
 * screens but kept matte and typography-led to match the app:
 *
 *  1. CHARGE — the MMR line fills to the threshold while the screen dims.
 *  2. IMPACT — a brief tinted flash, an ember burst in the new rank's color, and
 *     the rank name stamps in oversized serif with a spring overshoot. Higher
 *     tiers add screen shake.
 *  3. SETTLE — the ambient background locks to the new rank's tint; both the tint
 *     strength and the density of idle rising embers scale with tier, so Bronze
 *     barely changes the room and Grand Master unmistakably does.
 */

internal data class CeremonyRank(val label: String, val color: Color, val tier: Int)

/** The full rank ladder with muted, matte tier colors (shared by variants 22 and 23). */
internal val RankLadder = listOf(
    CeremonyRank("Bronze", Color(0xFFB98860), 0),
    CeremonyRank("Silver", Color(0xFFA9B4C2), 1),
    CeremonyRank("Gold", Color(0xFFD9A441), 2),
    CeremonyRank("Platinum", Color(0xFF63B8AD), 3),
    CeremonyRank("Diamond", Color(0xFF5B9DD9), 4),
    CeremonyRank("Master", Color(0xFFB388E0), 5),
    CeremonyRank("Grand Master", Color(0xFFE0736F), 6),
)

internal class Ember(
    var x: Float, var y: Float,
    var vx: Float, var vy: Float,
    var life: Float, val decay: Float, val radius: Float,
)

internal class ParticleField {
    val embers = ArrayList<Ember>()

    fun burst(cx: Float, cy: Float, count: Int, speed: Float) {
        repeat(count) {
            val a = Random.nextFloat() * 2f * PI.toFloat()
            val v = (1.5f + Random.nextFloat() * 5f) * speed
            embers += Ember(
                x = cx, y = cy,
                vx = cos(a) * v, vy = sin(a) * v - 1.2f,
                life = 1f, decay = 0.008f + Random.nextFloat() * 0.012f,
                radius = 1.5f + Random.nextFloat() * 2.5f,
            )
        }
    }

    fun spawnIdle(w: Float, h: Float) {
        embers += Ember(
            x = Random.nextFloat() * w, y = h + 4f,
            vx = (Random.nextFloat() - 0.5f) * 0.4f,
            vy = -(0.4f + Random.nextFloat() * 0.9f),
            life = 1f, decay = 0.003f, radius = 0.8f + Random.nextFloat() * 1.4f,
        )
    }

    fun step() {
        val it = embers.iterator()
        while (it.hasNext()) {
            val e = it.next()
            e.x += e.vx; e.y += e.vy
            e.vx *= 0.99f
            e.life -= e.decay
            if (e.life <= 0f) it.remove()
        }
    }
}

@Composable
fun RankUpDemo() {
    val serif = frauncesFamily()
    val sans = interFamily()
    val mono = monoFamily()

    var rankIndex by remember { mutableIntStateOf(1) }
    var ceremonyKey by remember { mutableIntStateOf(0) }
    val rank = RankLadder[rankIndex]
    val tierT = rank.tier / 6f

    // Sequence-driven values.
    val charge = remember { Animatable(0.72f) }   // MMR fill fraction
    val dim = remember { Animatable(0f) }         // pre-impact darkening
    val flash = remember { Animatable(0f) }       // impact flash (rank-tinted, low alpha)
    val stamp = remember { Animatable(0f) }       // rank-name scale-in progress
    val shake = remember { Animatable(0f) }       // screen shake amplitude in px
    var settled by remember { mutableStateOf(false) }

    // Ambient tint eases toward the current rank between ceremonies.
    val ambientColor by androidx.compose.animation.animateColorAsState(
        targetValue = rank.color, animationSpec = tween(1400), label = "ambient",
    )
    val ambientStrength by animateFloatAsState(
        targetValue = if (settled) 0.07f + tierT * 0.16f else 0.04f,
        animationSpec = tween(1400), label = "ambientStrength",
    )

    val field = remember { ParticleField() }
    var frame by remember { mutableIntStateOf(0) }

    // Particle clock: mutate the field, bump `frame` so the canvas redraws.
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { }
            field.step()
            frame++
        }
    }

    // The ceremony sequence itself.
    LaunchedEffect(ceremonyKey) {
        settled = false
        stamp.snapTo(0f)
        charge.snapTo(0.72f)
        // 1 — CHARGE
        dim.animateTo(0.35f, tween(400))
        charge.animateTo(1f, tween(900 + rank.tier * 150, easing = CubicBezierEasing(0.2f, 0.6f, 0.2f, 1f)))
        delay(120)
        // 2 — IMPACT
        settled = true
        flash.snapTo(0.10f + tierT * 0.16f)
        if (rank.tier >= 3) {
            launch {
                repeat(6) { i ->
                    shake.snapTo((if (i % 2 == 0) 1f else -1f) * (6f - i) * tierT * 1.6f)
                    delay(40)
                }
                shake.snapTo(0f)
            }
        }
        coroutineScope {
            launch { flash.animateTo(0f, tween(500)) }
            launch { dim.animateTo(0f, tween(600)) }
            launch {
                stamp.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
            }
        }
        // 3 — SETTLE, then auto-advance to the next promotion.
        delay(2600)
        rankIndex = (rankIndex + 1) % RankLadder.size
        if (rankIndex == 0) rankIndex = 1
        ceremonyKey++
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(RankRail.bg)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                rankIndex = (rankIndex + 1) % RankLadder.size
                if (rankIndex == 0) rankIndex = 1
                ceremonyKey++
            }
            .graphicsLayer { translationX = shake.value },
    ) {
        // Ambient background + particles. Idle ember density scales with tier once settled.
        Canvas(Modifier.fillMaxSize()) {
            frame // read so each field.step() invalidates this draw pass
            if (settled && Random.nextFloat() < (0.02f + tierT * tierT * 0.30f)) {
                field.spawnIdle(size.width, size.height)
            }
            drawRect(
                Brush.radialGradient(
                    colors = listOf(ambientColor.copy(alpha = ambientStrength), Color.Transparent),
                    center = Offset(size.width / 2f, size.height * 1.05f),
                    radius = size.height * 1.1f,
                ),
            )
            drawRect(
                Brush.radialGradient(
                    colors = listOf(ambientColor.copy(alpha = ambientStrength * 0.5f), Color.Transparent),
                    center = Offset(size.width / 2f, size.height * 0.38f),
                    radius = size.width * 0.7f,
                ),
            )
            for (e in field.embers) {
                drawCircle(ambientColor.copy(alpha = e.life * 0.8f), radius = e.radius * e.life, center = Offset(e.x, e.y))
            }
            drawRect(Color.Black.copy(alpha = dim.value))
            if (flash.value > 0f) drawRect(ambientColor.copy(alpha = flash.value))
        }

        Column(Modifier.fillMaxSize()) {
            // Real top bar: rank name tracks the ceremony, chrome icons stay put.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().elementScrim().padding(start = 24.dp, end = 16.dp, top = 22.dp, bottom = 12.dp),
            ) {
                Text(rank.label, color = rank.color.copy(alpha = 0.4f + 0.6f * stamp.value), fontFamily = serif, fontSize = 18.sp)
                Spacer(Modifier.weight(1f))
                Icon(Icons.Outlined.Sync, "Sync", tint = RankRail.faint, modifier = Modifier.padding(end = 16.dp))
                Icon(Icons.Outlined.Settings, "Settings", tint = RankRail.faint)
            }
            // Ceremony block — centered in the upper half, info-only zone.
            Column(
                Modifier.fillMaxWidth().weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    "RANK UP",
                    color = RankRail.faint,
                    fontFamily = sans,
                    fontSize = 12.sp,
                    letterSpacing = 6.sp,
                    modifier = Modifier.graphicsLayer { alpha = stamp.value },
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    rank.label,
                    color = rank.color,
                    fontFamily = serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (rank.label.length > 8) 44.sp else 64.sp,
                    modifier = Modifier.graphicsLayer {
                        val s = 0.6f + 0.4f * stamp.value
                        scaleX = s; scaleY = s
                        alpha = stamp.value
                    },
                )
                Spacer(Modifier.height(26.dp))
                // MMR line: the anticipation beat.
                Column(Modifier.width(240.dp).graphicsLayer { alpha = 1f - stamp.value * 0.85f }) {
                    Box(Modifier.fillMaxWidth().height(3.dp).background(RankRail.node)) {
                        Box(
                            Modifier
                                .fillMaxWidth(charge.value)
                                .height(3.dp)
                                .background(rank.color),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${(charge.value * 12_000).toInt()} / 12,000",
                        color = RankRail.dim,
                        fontFamily = mono,
                        fontSize = 12.sp,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            }
            // Task rows stay at the bottom, thumb zone — ceremony never displaces them.
            DemoData.main.take(3).forEach { task ->
                val rc = task.rarity.defaultColor()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().elementScrim().padding(horizontal = 24.dp, vertical = 14.dp),
                ) {
                    Text(task.emoji, fontSize = 20.sp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(task.title, color = RankRail.text, fontFamily = serif, fontSize = 19.sp)
                        Text(task.countdown, color = RankRail.faint, fontFamily = mono, fontSize = 12.sp)
                    }
                    if (task.points > 0) Text("+${task.points}", color = rc, fontFamily = sans, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }

    // Impact burst fires once per ceremony, scaled by tier.
    LaunchedEffect(ceremonyKey) {
        delay((400 + 900 + rank.tier * 150 + 130).toLong())
        // burst origin ≈ rank name position (upper-center); size unknown here, so use
        // a nominal 420x920 demo window center — good enough for a demo.
        field.burst(210f, 340f, count = 24 + (tierT * tierT * 160).toInt(), speed = 1f + tierT)
    }
}
