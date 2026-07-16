package com.todo.sound

import com.todo.shared.generated.resources.Res
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.FloatControl
import javax.sound.sampled.LineEvent
import kotlin.math.log10

/**
 * javax.sound-based player. A fresh Clip per play lets rapid spark ticks overlap; every call is
 * wrapped in runCatching so headless machines (e2e harness) degrade to silence instead of crashing.
 * Clip has no playback-rate control, so [pitch] is ignored on desktop.
 */
class DesktopSoundPlayer : SoundPlayer {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val clips = mutableMapOf<SoundId, ByteArray>()

    init {
        scope.launch {
            SoundId.entries.forEach { id ->
                runCatching { clips[id] = Res.readBytes(id.resourcePath) }
            }
        }
    }

    override fun play(sound: SoundId, volume: Float, pitch: Float) {
        val bytes = clips[sound] ?: return
        scope.launch {
            runCatching {
                val stream = AudioSystem.getAudioInputStream(ByteArrayInputStream(bytes))
                val clip = AudioSystem.getClip()
                clip.open(stream)
                (clip.getControl(FloatControl.Type.MASTER_GAIN) as? FloatControl)?.let { gain ->
                    val db = 20f * log10(volume.coerceIn(0.0001f, 1f))
                    gain.value = db.coerceIn(gain.minimum, gain.maximum)
                }
                clip.addLineListener { event ->
                    if (event.type == LineEvent.Type.STOP) clip.close()
                }
                clip.start()
            }
        }
    }
}
