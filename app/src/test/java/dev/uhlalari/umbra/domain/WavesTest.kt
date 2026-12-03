package dev.uhlalari.umbra.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class WavesTest {

    @Test
    fun `first wave only has crawlers`() {
        val wave = Waves.composition(1)
        assertEquals(5, wave.size)
        assertTrue(wave.all { it == EnemyKind.CRAWLER })
    }

    @Test
    fun `new enemy kinds join as waves advance`() {
        assertTrue(EnemyKind.ARMORED in Waves.composition(2))
        assertTrue(EnemyKind.SHOOTER !in Waves.composition(2))
        assertTrue(EnemyKind.SHOOTER in Waves.composition(3))
        assertTrue(EnemyKind.CRYSTAL !in Waves.composition(4))
        assertTrue(EnemyKind.CRYSTAL in Waves.composition(5))
    }

    @Test
    fun `waves grow and get faster`() {
        (1..10).zipWithNext().forEach { (a, b) ->
            assertTrue(Waves.composition(b).size > Waves.composition(a).size)
            assertTrue(Waves.spawnIntervalMs(b) <= Waves.spawnIntervalMs(a))
            assertTrue(Waves.speedMultiplier(b) > Waves.speedMultiplier(a))
        }
        assertEquals(320L, Waves.spawnIntervalMs(50))
        assertTrue(Waves.composition(0).isEmpty())
    }

    @Test
    fun `spawn points lie on the arena border`() {
        val arena = Arena(1f, 2f)
        val random = Random(7)
        repeat(500) {
            val point = Waves.spawnPoint(arena, random)
            assertTrue(arena.contains(point, margin = 1e-4f))
            val onBorder = point.x < 1e-4f || point.y < 1e-4f ||
                point.x > arena.width - 1e-4f || point.y > arena.height - 1e-4f
            assertTrue("$point", onBorder)
        }
    }

    @Test
    fun `start shuffles the composition deterministically`() {
        val a = Waves.start(4, Random(1))
        val b = Waves.start(4, Random(1))
        assertEquals(a, b)
        assertEquals(4, a.number)
        assertEquals(Waves.composition(4).sorted(), a.pending.sorted())
    }

    @Test
    fun `spawns come out of the four corners`() {
        val arena = Arena(1f, 2f)
        val random = Random(11)
        val corners = listOf(Point(0f, 0f), Point(1f, 0f), Point(1f, 2f), Point(0f, 2f))
        val used = mutableSetOf<Point>()
        repeat(400) {
            val point = Waves.spawnPoint(arena, random)
            val corner = corners.minBy { it.distanceTo(point) }
            assertTrue("$point", corner.distanceTo(point) <= Waves.CORNER_SPREAD + 1e-4f)
            used += corner
        }
        assertEquals(4, used.size)
    }

    @Test
    fun `phantoms join from the third wave`() {
        assertTrue(EnemyKind.PHANTOM !in Waves.composition(2))
        assertTrue(EnemyKind.PHANTOM in Waves.composition(3))
    }
}
