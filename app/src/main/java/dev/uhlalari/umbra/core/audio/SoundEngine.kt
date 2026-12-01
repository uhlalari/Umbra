package dev.uhlalari.umbra.core.audio

import android.media.AudioManager
import android.media.ToneGenerator

class SoundEngine {

    private var generator: ToneGenerator? = runCatching {
        ToneGenerator(AudioManager.STREAM_MUSIC, VOLUME)
    }.getOrNull()

    fun uvToggle() = play(ToneGenerator.TONE_PROP_BEEP, 40)

    fun radarPing() = play(ToneGenerator.TONE_SUP_PIP, 35)

    fun collected() = play(ToneGenerator.TONE_PROP_ACK, 150)

    fun drained() = play(ToneGenerator.TONE_PROP_NACK, 220)

    fun recovered() = play(ToneGenerator.TONE_PROP_ACK, 80)

    fun victory() = play(ToneGenerator.TONE_PROP_BEEP2, 400)

    fun release() {
        generator?.release()
        generator = null
    }

    private fun play(tone: Int, durationMs: Int) {
        generator?.startTone(tone, durationMs)
    }

    private companion object {
        const val VOLUME = 70
    }
}
