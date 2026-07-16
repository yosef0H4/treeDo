package com.todo.sound

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Settings-aware facade over the platform [SoundPlayer]; the only entry point callers use.
 * [enabled] and [volume] mirror [com.todo.model.AppSettings] and are kept current by
 * [com.todo.viewmodel.TodoListViewModel].
 */
class SoundEffects(private val player: SoundPlayer) {
    var enabled: Boolean = true
    var volume: Float = DEFAULT_VOLUME

    fun play(sound: SoundId, gain: Float = 1f, pitch: Float = 1f) {
        // The setting is a perceptual control position, not raw PCM amplitude. Squaring it
        // gives the quiet end enough travel to be useful while still allowing full volume.
        val controlPosition = volume.coerceIn(0f, 1f)
        val level = (controlPosition * controlPosition * gain).coerceIn(0f, 1f)
        if (enabled && level > 0f) player.play(sound, level, pitch)
    }

    companion object {
        const val DEFAULT_VOLUME = 0.35f
    }
}

val LocalSoundEffects = staticCompositionLocalOf { SoundEffects(NoOpSoundPlayer) }
