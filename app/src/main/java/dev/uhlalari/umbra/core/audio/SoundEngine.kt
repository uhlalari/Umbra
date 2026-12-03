package dev.uhlalari.umbra.core.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class SoundEngine(scope: CoroutineScope) {

    private enum class Sfx { CUT, CAGE, EXPLOSION, CORE_HIT, REFLECT }

    private var generator: ToneGenerator? = runCatching {
        ToneGenerator(AudioManager.STREAM_MUSIC, VOLUME)
    }.getOrNull()

    @Volatile
    private var tracks: Map<Sfx, AudioTrack> = emptyMap()

    private val loading: Job = scope.launch(Dispatchers.Default) {
        val rendered = mapOf(
            Sfx.CUT to SfxSynth.cut(),
            Sfx.CAGE to SfxSynth.cage(),
            Sfx.EXPLOSION to SfxSynth.explosion(),
            Sfx.CORE_HIT to SfxSynth.coreHit(),
            Sfx.REFLECT to SfxSynth.reflect(),
        )
        tracks = rendered.mapNotNull { (sfx, pcm) -> runCatching { sfx to createTrack(pcm) }.getOrNull() }.toMap()
    }

    fun uvToggle() = tone(ToneGenerator.TONE_PROP_BEEP, 40)

    fun radarPing() = tone(ToneGenerator.TONE_SUP_PIP, 35)

    fun waveStarted() = tone(ToneGenerator.TONE_PROP_BEEP2, 180)

    fun gameOver() = tone(ToneGenerator.TONE_PROP_NACK, 450)

    fun cut() = play(Sfx.CUT)

    fun cage() = play(Sfx.CAGE)

    fun explosion() = play(Sfx.EXPLOSION)

    fun coreHit() = play(Sfx.CORE_HIT)

    fun reflect() = play(Sfx.REFLECT)

    fun release() {
        loading.cancel()
        tracks.values.forEach { it.release() }
        tracks = emptyMap()
        generator?.release()
        generator = null
    }

    private fun play(sfx: Sfx) {
        val track = tracks[sfx] ?: return
        runCatching {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
            track.reloadStaticData()
            track.play()
        }
    }

    private fun tone(tone: Int, durationMs: Int) {
        generator?.startTone(tone, durationMs)
    }

    private fun createTrack(pcm: ShortArray): AudioTrack {
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SfxSynth.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * Short.SIZE_BYTES)
            .build()
        track.write(pcm, 0, pcm.size)
        track.setVolume(SFX_VOLUME)
        return track
    }

    private companion object {
        const val VOLUME = 70
        const val SFX_VOLUME = 0.8f
    }
}
