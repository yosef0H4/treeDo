package com.todo.ui.theme

import androidx.compose.ui.graphics.Color
import com.todo.model.TaskRarity

/** The single Rail color palette — used by every screen, dialog and sheet in the app. */
object RailColors {
    val bg = Color(0xFF0D1421)
    val rail = Color(0xFF223049)
    val node = Color(0xFF15202F)
    val sheet = Color(0xFF16233A)
    val sheetHandle = Color(0xFF3A4863)
    val field = Color(0xFF1E2C46)
    val fieldBorder = Color(0xFF2C3B57)
    val text = Color(0xFFE8EBF2)
    val dim = Color(0xFF8B94A8)
    val faint = Color(0xFF5A6377)
    val green = Color(0xFF6FBF8B)
    val danger = Color(0xFFD98880)
}

fun railRarityColor(rarity: TaskRarity): Color = when (rarity) {
    TaskRarity.COMMON -> Color(0xFF8A8F98)
    TaskRarity.UNCOMMON -> Color(0xFF6FBF8B)
    TaskRarity.RARE -> Color(0xFF5B9DD9)
    TaskRarity.EPIC -> Color(0xFFB388E0)
    TaskRarity.LEGEND -> Color(0xFFE0A458)
    TaskRarity.MYTHIC -> Color(0xFFE0736F)
}

/** Same mapping, keyed by rarity name string — matches UiState's `rarityToken` field. */
fun railRarityColor(rarityToken: String): Color =
    railRarityColor(runCatching { TaskRarity.valueOf(rarityToken) }.getOrDefault(TaskRarity.COMMON))
