package dev.uhlalari.umbra.presentation.game

import dev.uhlalari.umbra.domain.Geometry
import dev.uhlalari.umbra.domain.Point
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EnemyShapesTest {

    private val center = Point(1f, 1f)

    @Test
    fun `triangle points its nose along the heading`() {
        val triangle = EnemyShapes.triangle(center, 0.1f, heading = 0f)
        assertEquals(3, triangle.size)
        assertEquals(1.125f, triangle.first().x, 1e-4f)
        assertTrue(Geometry.containsPoint(triangle, center))
    }

    @Test
    fun `hexagon has six equidistant vertices`() {
        val hexagon = EnemyShapes.hexagon(center, 0.2f)
        assertEquals(6, hexagon.size)
        hexagon.forEach { assertEquals(0.2f, it.distanceTo(center), 1e-4f) }
    }

    @Test
    fun `star alternates long, short and inner points`() {
        val star = EnemyShapes.star(center, outer = 1f, inner = 0.2f, heading = 0f)
        assertEquals(16, star.size)
        assertEquals(1f, star[0].distanceTo(center), 1e-4f)
        assertEquals(0.2f, star[1].distanceTo(center), 1e-4f)
        assertEquals(0.55f, star[2].distanceTo(center), 1e-4f)
    }

    @Test
    fun `crystal is taller than wide and contains its center`() {
        val gem = EnemyShapes.crystal(center, 0.1f)
        val heightSpan = gem.maxOf { it.y } - gem.minOf { it.y }
        val widthSpan = gem.maxOf { it.x } - gem.minOf { it.x }
        assertTrue(heightSpan > widthSpan)
        assertTrue(Geometry.containsPoint(gem, center))
    }

    @Test
    fun `burst rays are stable per seed`() {
        val rays = EnemyShapes.burstRays(seed = 5)
        assertEquals(12, rays.size)
        assertEquals(rays, EnemyShapes.burstRays(seed = 5))
        rays.forEach { (_, reach) -> assertTrue(reach in 0.55f..1f) }
    }
}
