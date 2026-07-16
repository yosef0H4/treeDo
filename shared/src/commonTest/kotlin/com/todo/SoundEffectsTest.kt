package com.todo

import com.todo.sound.SoundEffects
import com.todo.sound.SoundId
import com.todo.sound.SoundPlayer
import kotlin.test.Test
import kotlin.test.assertEquals

class SoundEffectsTest {
    private class RecordingPlayer : SoundPlayer {
        val played = mutableListOf<Pair<SoundId, Float>>()
        override fun play(sound: SoundId, volume: Float, pitch: Float) {
            played.add(sound to volume)
        }
    }

    @Test
    fun mapsControlPositionPerceptuallyBeforeApplyingGain() {
        val player = RecordingPlayer()
        val sfx = SoundEffects(player)
        sfx.volume = 0.5f
        sfx.play(SoundId.COMPLETE_POP, gain = 0.8f)
        assertEquals(listOf(SoundId.COMPLETE_POP to 0.2f), player.played)
    }

    @Test
    fun disabledNeverReachesPlayer() {
        val player = RecordingPlayer()
        val sfx = SoundEffects(player)
        sfx.enabled = false
        sfx.play(SoundId.FAIL)
        assertEquals(emptyList(), player.played)
    }

    @Test
    fun zeroVolumeNeverReachesPlayer() {
        val player = RecordingPlayer()
        val sfx = SoundEffects(player)
        sfx.volume = 0f
        sfx.play(SoundId.SKIP)
        assertEquals(emptyList(), player.played)
    }
}
