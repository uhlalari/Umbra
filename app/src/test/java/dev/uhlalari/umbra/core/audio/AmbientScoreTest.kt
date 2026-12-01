package dev.uhlalari.umbra.core.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AmbientScoreTest {

    private val pcm = AmbientScore.render(8_000)

    @Test
    fun `renders the whole loop`() {
        assertEquals((AmbientScore.durationSeconds * 8_000).toInt(), pcm.size)
    }

    @Test
    fun `stays below clipping`() {
        val peak = pcm.maxOf { abs(it.toInt()) }
        assertTrue(peak <= (Short.MAX_VALUE * 0.9).toInt() + 1)
        assertTrue(peak > Short.MAX_VALUE / 2)
    }

    @Test
    fun `loop boundary is silent to avoid clicks`() {
        assertTrue(abs(pcm.first().toInt()) < 200)
        assertTrue(abs(pcm.last().toInt()) < 200)
    }
}
