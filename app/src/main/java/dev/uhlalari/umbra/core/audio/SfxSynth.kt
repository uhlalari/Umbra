package dev.uhlalari.umbra.core.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

object SfxSynth {
    const val SAMPLE_RATE = 22_050

    private const val PEAK = 0.8

    fun cut(sampleRate: Int = SAMPLE_RATE): ShortArray =
        sweep(fromHz = 1_400.0, toHz = 180.0, seconds = 0.14, decay = 18.0, sampleRate = sampleRate)

    fun coreHit(sampleRate: Int = SAMPLE_RATE): ShortArray =
        sweep(fromHz = 220.0, toHz = 60.0, seconds = 0.3, decay = 9.0, sampleRate = sampleRate)

    fun reflect(sampleRate: Int = SAMPLE_RATE): ShortArray =
        sweep(fromHz = 600.0, toHz = 1_800.0, seconds = 0.09, decay = 20.0, sampleRate = sampleRate)

    fun cage(sampleRate: Int = SAMPLE_RATE): ShortArray {
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1_046.50)
        val step = 0.07
        val tail = 0.35
        val mix = DoubleArray(((step * notes.size + tail) * sampleRate).toInt())
        notes.forEachIndexed { index, frequency ->
            val start = (index * step * sampleRate).toInt()
            for (i in 0 until mix.size - start) {
                val t = i.toDouble() / sampleRate
                val tone = sin(2 * PI * frequency * t) + 0.3 * sin(4 * PI * frequency * t)
                mix[start + i] += tone * exp(-t * 6.0) * attack(i, sampleRate)
            }
        }
        return normalize(mix)
    }

    fun explosion(sampleRate: Int = SAMPLE_RATE, seed: Int = 7): ShortArray {
        val random = Random(seed)
        val length = (0.5 * sampleRate).toInt()
        val mix = DoubleArray(length)
        var low = 0.0
        for (i in 0 until length) {
            val t = i.toDouble() / sampleRate
            low += (random.nextDouble(-1.0, 1.0) - low) * 0.08
            val rumble = sin(2 * PI * (70.0 - 30.0 * t) * t)
            mix[i] = (low * 3.0 + rumble * 0.6) * exp(-t * 6.5) * attack(i, sampleRate)
        }
        return normalize(mix)
    }

    private fun sweep(fromHz: Double, toHz: Double, seconds: Double, decay: Double, sampleRate: Int): ShortArray {
        val length = (seconds * sampleRate).toInt()
        val mix = DoubleArray(length)
        var phase = 0.0
        for (i in 0 until length) {
            val progress = i.toDouble() / length
            val frequency = fromHz * Math.pow(toHz / fromHz, progress)
            phase += 2 * PI * frequency / sampleRate
            val t = i.toDouble() / sampleRate
            mix[i] = (sin(phase) + 0.35 * sin(2 * phase)) * exp(-t * decay) * attack(i, sampleRate)
        }
        return normalize(mix)
    }

    private fun attack(index: Int, sampleRate: Int): Double {
        val samples = sampleRate / 500
        return if (index < samples) index.toDouble() / samples else 1.0
    }

    private fun normalize(mix: DoubleArray): ShortArray {
        val peak = mix.maxOfOrNull { abs(it) }?.takeIf { it > 0.0 } ?: 1.0
        val scale = Short.MAX_VALUE * PEAK / peak
        return ShortArray(mix.size) { (mix[it] * scale).toInt().toShort() }
    }
}
