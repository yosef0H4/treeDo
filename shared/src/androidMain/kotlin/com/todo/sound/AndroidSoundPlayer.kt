package com.todo.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.todo.shared.generated.resources.Res
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/**
 * SoundPool-based player for low-latency effect playback. SoundPool cannot load from bytes, so
 * clips are staged once into the app cache dir; loads and plays before staging finishes are
 * silent no-ops.
 */
class AndroidSoundPlayer(context: Context) : SoundPlayer {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val soundPool = SoundPool.Builder()
        .setMaxStreams(8)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val sampleIds = mutableMapOf<SoundId, Int>()
    private val loaded = mutableSetOf<Int>()

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) synchronized(loaded) { loaded.add(sampleId) }
        }
        val cacheDir = File(context.cacheDir, "sfx")
        scope.launch {
            runCatching {
                cacheDir.mkdirs()
                SoundId.entries.forEach { id ->
                    runCatching {
                        val file = File(cacheDir, id.resourcePath.substringAfterLast('/'))
                        if (!file.exists()) file.writeBytes(Res.readBytes(id.resourcePath))
                        sampleIds[id] = soundPool.load(file.path, 1)
                    }
                }
            }
        }
    }

    override fun play(sound: SoundId, volume: Float, pitch: Float) {
        val sampleId = sampleIds[sound] ?: return
        if (synchronized(loaded) { sampleId !in loaded }) return
        soundPool.play(sampleId, volume, volume, 1, 0, pitch.coerceIn(0.5f, 2f))
    }
}
