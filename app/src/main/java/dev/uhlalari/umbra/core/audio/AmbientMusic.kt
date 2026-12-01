package dev.uhlalari.umbra.core.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AmbientMusic(private val scope: CoroutineScope) {

    private var track: AudioTrack? = null
    private var preparing: Job? = null
    private var wantsToPlay = false

    fun play() {
        wantsToPlay = true
        track?.play() ?: prepare()
    }

    fun pause() {
        wantsToPlay = false
        track?.pause()
    }

    fun release() {
        preparing?.cancel()
        track?.release()
        track = null
    }

    private fun prepare() {
        if (preparing?.isActive == true) return
        preparing = scope.launch {
            val pcm = withContext(Dispatchers.Default) { AmbientScore.render() }
            val created = runCatching { createTrack(pcm) }.getOrNull() ?: return@launch
            track = created
            if (wantsToPlay) created.play()
        }
    }

    private fun createTrack(pcm: ShortArray): AudioTrack {
        val created = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(AmbientScore.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * Short.SIZE_BYTES)
            .build()
        created.write(pcm, 0, pcm.size)
        created.setLoopPoints(0, pcm.size, -1)
        created.setVolume(VOLUME)
        return created
    }

    private companion object {
        const val VOLUME = 0.45f
    }
}
