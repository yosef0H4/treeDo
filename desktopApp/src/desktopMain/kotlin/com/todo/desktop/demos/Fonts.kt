package com.todo.desktop.demos

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.todo.desktop.generated.resources.Res
import com.todo.desktop.generated.resources.fraunces_bold
import com.todo.desktop.generated.resources.fraunces_regular
import com.todo.desktop.generated.resources.fraunces_semibold
import com.todo.desktop.generated.resources.inter_bold
import com.todo.desktop.generated.resources.inter_light
import com.todo.desktop.generated.resources.inter_medium
import com.todo.desktop.generated.resources.inter_regular
import com.todo.desktop.generated.resources.inter_semibold
import com.todo.desktop.generated.resources.jetbrainsmono_medium
import com.todo.desktop.generated.resources.jetbrainsmono_regular
import org.jetbrains.compose.resources.Font

/** Inter — the workhorse sans used across demos. */
@Composable
fun interFamily(): FontFamily = FontFamily(
    Font(Res.font.inter_light, FontWeight.Light, FontStyle.Normal),
    Font(Res.font.inter_regular, FontWeight.Normal, FontStyle.Normal),
    Font(Res.font.inter_medium, FontWeight.Medium, FontStyle.Normal),
    Font(Res.font.inter_semibold, FontWeight.SemiBold, FontStyle.Normal),
    Font(Res.font.inter_bold, FontWeight.Bold, FontStyle.Normal),
)

/** Fraunces — expressive display serif for the Editorial demo. */
@Composable
fun frauncesFamily(): FontFamily = FontFamily(
    Font(Res.font.fraunces_regular, FontWeight.Normal, FontStyle.Normal),
    Font(Res.font.fraunces_semibold, FontWeight.SemiBold, FontStyle.Normal),
    Font(Res.font.fraunces_bold, FontWeight.Bold, FontStyle.Normal),
)

/** JetBrains Mono — for the Pro/Dense demo's metadata. */
@Composable
fun monoFamily(): FontFamily = FontFamily(
    Font(Res.font.jetbrainsmono_regular, FontWeight.Normal, FontStyle.Normal),
    Font(Res.font.jetbrainsmono_medium, FontWeight.Medium, FontStyle.Normal),
)
