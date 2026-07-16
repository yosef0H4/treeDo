package com.todo.sound

/** Bundled effect clips; paths resolve inside the shared module's Compose resources. */
enum class SoundId(val resourcePath: String) {
    COMPLETE_POP("files/sfx/complete_pop.wav"),
    SPARK_TICK("files/sfx/spark_tick.wav"),
    RANK_UP_LOW("files/sfx/rank_up_low.wav"),
    RANK_UP_HIGH("files/sfx/rank_up_high.wav"),
    SKIP("files/sfx/skip.wav"),
    FAIL("files/sfx/fail.wav"),
    REMINDER("files/sfx/reminder.wav"),
}

/** Platform playback backend. Implementations preload clips and must never throw from [play]. */
interface SoundPlayer {
    /** Fire-and-forget. [volume] is 0..1; [pitch] is a playback-rate multiplier where supported. */
    fun play(sound: SoundId, volume: Float, pitch: Float = 1f)
}

object NoOpSoundPlayer : SoundPlayer {
    override fun play(sound: SoundId, volume: Float, pitch: Float) = Unit
}
