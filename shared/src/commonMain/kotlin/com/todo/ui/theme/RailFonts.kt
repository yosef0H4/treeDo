package com.todo.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.todo.shared.generated.resources.Res
import com.todo.shared.generated.resources.fraunces_bold
import com.todo.shared.generated.resources.fraunces_regular
import com.todo.shared.generated.resources.fraunces_semibold
import com.todo.shared.generated.resources.inter_bold
import com.todo.shared.generated.resources.inter_light
import com.todo.shared.generated.resources.inter_medium
import com.todo.shared.generated.resources.inter_regular
import com.todo.shared.generated.resources.inter_semibold
import com.todo.shared.generated.resources.jetbrainsmono_medium
import com.todo.shared.generated.resources.jetbrainsmono_regular
import com.todo.shared.generated.resources.noto_color_emoji
import org.jetbrains.compose.resources.Font

/** Inter — workhorse sans used across the Rail theme. */
@Composable
fun railSansFamily(): FontFamily = FontFamily(
    Font(Res.font.inter_light, FontWeight.Light, FontStyle.Normal),
    Font(Res.font.inter_regular, FontWeight.Normal, FontStyle.Normal),
    Font(Res.font.inter_medium, FontWeight.Medium, FontStyle.Normal),
    Font(Res.font.inter_semibold, FontWeight.SemiBold, FontStyle.Normal),
    Font(Res.font.inter_bold, FontWeight.Bold, FontStyle.Normal),
)

/** Fraunces — display serif for task titles. */
@Composable
fun railSerifFamily(): FontFamily = FontFamily(
    Font(Res.font.fraunces_regular, FontWeight.Normal, FontStyle.Normal),
    Font(Res.font.fraunces_semibold, FontWeight.SemiBold, FontStyle.Normal),
    Font(Res.font.fraunces_bold, FontWeight.Bold, FontStyle.Normal),
)

/** JetBrains Mono — time/points/metadata. */
@Composable
fun railMonoFamily(): FontFamily = FontFamily(
    Font(Res.font.jetbrainsmono_regular, FontWeight.Normal, FontStyle.Normal),
    Font(Res.font.jetbrainsmono_medium, FontWeight.Medium, FontStyle.Normal),
)

/** Bundled Noto Color Emoji keeps task icons consistent on every device. */
@Composable
fun railEmojiFamily(): FontFamily = FontFamily(
    Font(Res.font.noto_color_emoji, FontWeight.Normal, FontStyle.Normal),
)
