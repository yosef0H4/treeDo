package com.todo.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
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
    val warning = Color(0xFFE0A458)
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

/**
 * A soft, edgeless darkening drawn *behind* one element so it stays legible over the animated
 * background — without looking like a card. Strongest across the middle of the element,
 * feathering to fully transparent at the top and bottom edges: no visible rectangle, just
 * quietly boosted contrast wherever content sits. Semi-transparent by design (default 0.30) so
 * the background keeps showing through.
 *
 * Reusable and position-independent — apply to any element (top bar, rank module, a task row,
 * an editor node) on either screen. Place it BEFORE padding in the modifier chain so the backing
 * extends into the element's own padding: Modifier.fillMaxWidth().elementScrim().padding(...)
 */
fun Modifier.elementScrim(maxAlpha: Float = 0.30f, color: Color = RailColors.bg): Modifier =
    drawBehind {
        drawRect(
            Brush.verticalGradient(
                0f to color.copy(alpha = 0f),
                0.22f to color.copy(alpha = maxAlpha),
                0.78f to color.copy(alpha = maxAlpha),
                1f to color.copy(alpha = 0f),
            ),
        )
    }
