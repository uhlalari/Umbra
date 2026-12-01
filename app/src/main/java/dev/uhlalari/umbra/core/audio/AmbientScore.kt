package dev.uhlalari.umbra.core.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

object AmbientScore {
    const val SAMPLE_RATE = 22_050

    private const val CHORD_SECONDS = 4.0
    private const val SLOT_SECONDS = 0.5
    private const val CHIME_SECONDS = 3.0
    private const val PAD_GAIN = 0.05
    private const val CHIME_GAIN = 0.12
    private const val PEAK = 0.9

    private val chords = listOf(
        doubleArrayOf(110.00, 164.81, 261.63, 329.63),
        doubleArrayOf(87.31, 130.81, 220.00, 329.63),
        doubleArrayOf(130.81, 196.00, 261.63, 392.00),
        doubleArrayOf(98.00, 146.83, 246.94, 293.66),
    )

    private val chimeNotes = doubleArrayOf(440.00, 523.25, 587.33, 659.25, 783.99, 880.00)

    private val chimePattern = intArrayOf(
        0, -1, 2, -1, 4, 3, -1, -1,
        5, -1, 4, -1, 2, -1, -1, -1,
        1, -1, 3, -1, 4, -1, 2, 0,
        -1, -1, 3, -1, -1, -1, -1, -1,
    )

    val durationSeconds: Double get() = chords.size * CHORD_SECONDS

    fun render(sampleRate: Int = SAMPLE_RATE): ShortArray {
        val total = (durationSeconds * sampleRate).toInt()
        val mix = DoubleArray(total)
        addPad(mix, sampleRate)
        addChimes(mix, sampleRate)
        val peak = mix.maxOf { abs(it) }.takeIf { it > 0.0 } ?: 1.0
        val scale = Short.MAX_VALUE * PEAK / peak
        return ShortArray(total) { (mix[it] * scale).toInt().toShort() }
    }

    private fun addPad(mix: DoubleArray, sampleRate: Int) {
        val chordLength = (CHORD_SECONDS * sampleRate).toInt()
        chords.forEachIndexed { index, chord ->
            val start = index * chordLength
            for (i in 0 until chordLength) {
                val t = i.toDouble() / sampleRate
                val envelope = sin(PI * i / chordLength)
                var sample = 0.0
                chord.forEach { frequency ->
                    sample += sin(2 * PI * frequency * t) + 0.2 * sin(4 * PI * frequency * t)
                }
                mix[start + i] += sample * envelope * PAD_GAIN
            }
        }
    }

    private fun addChimes(mix: DoubleArray, sampleRate: Int) {
        val chimeLength = (CHIME_SECONDS * sampleRate).toInt()
        val attack = sampleRate / 200
        chimePattern.forEachIndexed { slot, note ->
            if (note < 0) return@forEachIndexed
            val frequency = chimeNotes[note]
            val start = (slot * SLOT_SECONDS * sampleRate).toInt()
            for (i in 0 until chimeLength) {
                val index = start + i
                if (index >= mix.size) break
                val t = i.toDouble() / sampleRate
                val rise = if (i < attack) i.toDouble() / attack else 1.0
                val tone = sin(2 * PI * frequency * t) * exp(-t * 2.2) +
                    0.25 * sin(4 * PI * frequency * t) * exp(-t * 4.0)
                mix[index] += tone * rise * CHIME_GAIN
            }
        }
    }
}
