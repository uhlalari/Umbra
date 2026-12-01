package dev.uhlalari.umbra.presentation.game

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatTest {

    @Test
    fun `formats minutes and seconds`() {
        assertEquals("00:00", formatElapsed(0L))
        assertEquals("00:59", formatElapsed(59_999L))
        assertEquals("01:05", formatElapsed(65_000L))
        assertEquals("12:00", formatElapsed(720_000L))
    }

    @Test
    fun `negative time shows zero`() {
        assertEquals("00:00", formatElapsed(-5L))
    }
}
