package dev.uhlalari.umbra.core.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SfxSynthTest {

    private val effects = mapOf(
        "cut" to SfxSynth.cut(),
        "cage" to SfxSynth.cage(),
        "explosion" to SfxSynth.explosion(),
        "coreHit" to SfxSynth.coreHit(),
        "reflect" to SfxSynth.reflect(),
    )

    @Test
    fun `effects are short and not silent`() {
        effects.forEach { (name, pcm) ->
            val seconds = pcm.size.toDouble() / SfxSynth.SAMPLE_RATE
            assertTrue(name, seconds in 0.05..0.7)
            assertTrue(name, pcm.maxOf { abs(it.toInt()) } > Short.MAX_VALUE / 2)
        }
    }

    @Test
    fun `effects start without a click`() {
        effects.forEach { (name, pcm) -> assertEquals(name, 0, pcm.first().toInt()) }
    }

    @Test
    fun `cut fades out`() {
        val pcm = SfxSynth.cut()
        val head = pcm.take(pcm.size / 4).maxOf { abs(it.toInt()) }
        val tail = pcm.takeLast(pcm.size / 4).maxOf { abs(it.toInt()) }
        assertTrue(tail < head / 4)
    }

    @Test
    fun `explosion is deterministic per seed`() {
        assertArrayEquals(SfxSynth.explosion(seed = 3), SfxSynth.explosion(seed = 3))
    }
}
