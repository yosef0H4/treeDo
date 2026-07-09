package com.todo.desktop.demos

import androidx.compose.ui.graphics.Color

/** Which surface a demo renders. */
enum class DemoMode { MAIN, EDITOR }

/** Rarity tiers, mirroring the real app's TaskRarity. */
enum class Rarity(val label: String) {
    COMMON("Common"),
    UNCOMMON("Uncommon"),
    RARE("Rare"),
    EPIC("Epic"),
    LEGEND("Legend"),
    MYTHIC("Mythic"),
}

/** A single mock task. Pure UI data — no coupling to the real model. */
data class DemoTask(
    val emoji: String,
    val title: String,
    val timeLabel: String,   // editor: "09:30"
    val countdown: String,   // main: "2h left"
    val points: Int,
    val rarity: Rarity,
    val isFolder: Boolean = false,
    val depth: Int = 0,
    val expanded: Boolean = false,
    val canExpand: Boolean = false,
) {
    /** Skipping costs a little; failing costs a lot. Consistent numbers across demo action menus. */
    val skipPenalty: Int get() = maxOf(points / 10, 20)
    val failPenalty: Int get() = maxOf(points / 2, 100)
}

/** Rank snapshot shown in the header. */
data class DemoRank(
    val name: String,
    val progress: Float,
    val mmrRemaining: String,
)

/** Shared sample content so every demo shows the same information. */
object DemoData {
    val rank = DemoRank(name = "Bronze", progress = 0.34f, mmrRemaining = "7,920")

    /** Actionable leaf tasks for the MAIN screen (next task first). */
    val main = listOf(
        DemoTask("📝", "Write proposal", "09:30", "2h left", 600, Rarity.EPIC),
        DemoTask("🔍", "Review PRs", "11:00", "4h left", 400, Rarity.RARE),
        DemoTask("💪", "Workout", "17:00", "6h left", 200, Rarity.UNCOMMON),
        DemoTask("📚", "Read", "21:00", "9h left", 0, Rarity.COMMON),
    )

    /** Tree rows for the EDITOR screen (flattened, with depth). */
    val editor = listOf(
        DemoTask("🧠", "Deep work", "09:00", "", 0, Rarity.EPIC, isFolder = true, depth = 0, expanded = true, canExpand = true),
        DemoTask("📝", "Write proposal", "09:30", "", 600, Rarity.EPIC, depth = 1),
        DemoTask("🔍", "Review PRs", "11:00", "", 400, Rarity.RARE, depth = 1),
        DemoTask("💪", "Workout", "17:00", "", 200, Rarity.UNCOMMON, depth = 0),
        DemoTask("📚", "Read", "21:00", "", 0, Rarity.COMMON, depth = 0),
        DemoTask("🚀", "Ship release", "23:00", "", 800, Rarity.LEGEND, depth = 0),
    )
}

/** Muted, tasteful rarity palette shared as a default (demos may override). */
fun Rarity.defaultColor(): Color = when (this) {
    Rarity.COMMON -> Color(0xFF8A8F98)
    Rarity.UNCOMMON -> Color(0xFF6FBF8B)
    Rarity.RARE -> Color(0xFF5B9DD9)
    Rarity.EPIC -> Color(0xFFB388E0)
    Rarity.LEGEND -> Color(0xFFE0A458)
    Rarity.MYTHIC -> Color(0xFFE0736F)
}
