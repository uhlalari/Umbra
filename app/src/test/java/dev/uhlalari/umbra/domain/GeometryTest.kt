package dev.uhlalari.umbra.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class GeometryTest {

    private val delta = 1e-4f

    @Test
    fun `crossing segments intersect at the crossing point`() {
        val hit = Geometry.intersection(
            Segment(Point(0f, 0f), Point(1f, 1f)),
            Segment(Point(0f, 1f), Point(1f, 0f)),
        )
        assertNotNull(hit)
        assertEquals(0.5f, hit!!.x, delta)
        assertEquals(0.5f, hit.y, delta)
    }

    @Test
    fun `parallel or distant segments do not intersect`() {
        assertNull(Geometry.intersection(Segment(Point(0f, 0f), Point(1f, 0f)), Segment(Point(0f, 1f), Point(1f, 1f))))
        assertNull(Geometry.intersection(Segment(Point(0f, 0f), Point(1f, 0f)), Segment(Point(2f, -1f), Point(2f, 1f))))
    }

    @Test
    fun `segments touching at an endpoint intersect`() {
        val hit = Geometry.intersection(Segment(Point(0f, 0f), Point(1f, 0f)), Segment(Point(1f, 0f), Point(1f, 1f)))
        assertEquals(Point(1f, 0f), hit)
    }

    @Test
    fun `distance to segment clamps to the endpoints`() {
        val segment = Segment(Point(0f, 0f), Point(1f, 0f))
        assertEquals(0.5f, Geometry.distanceToSegment(Point(0.5f, 0.5f), segment), delta)
        assertEquals(1f, Geometry.distanceToSegment(Point(2f, 0f), segment), delta)
        assertEquals(1f, Geometry.distanceToSegment(Point(-1f, 0f), segment), delta)
    }

    @Test
    fun `degenerate segment behaves as a point`() {
        val segment = Segment(Point(1f, 1f), Point(1f, 1f))
        assertEquals(1f, Geometry.distanceToSegment(Point(1f, 2f), segment), delta)
    }

    @Test
    fun `segment hits circle only within radius`() {
        val segment = Segment(Point(0f, 0f), Point(1f, 0f))
        assertTrue(Geometry.segmentHitsCircle(segment, Point(0.5f, 0.05f), 0.05f))
        assertFalse(Geometry.segmentHitsCircle(segment, Point(0.5f, 0.06f), 0.05f))
    }

    @Test
    fun `point in polygon for square`() {
        val square = listOf(Point(0f, 0f), Point(1f, 0f), Point(1f, 1f), Point(0f, 1f))
        assertTrue(Geometry.containsPoint(square, Point(0.5f, 0.5f)))
        assertFalse(Geometry.containsPoint(square, Point(1.5f, 0.5f)))
        assertFalse(Geometry.containsPoint(square, Point(0.5f, -0.1f)))
    }

    @Test
    fun `point in concave polygon`() {
        val shapeU = listOf(
            Point(0f, 0f), Point(3f, 0f), Point(3f, 3f), Point(2f, 3f),
            Point(2f, 1f), Point(1f, 1f), Point(1f, 3f), Point(0f, 3f),
        )
        assertTrue(Geometry.containsPoint(shapeU, Point(0.5f, 2f)))
        assertFalse(Geometry.containsPoint(shapeU, Point(1.5f, 2f)))
    }

    @Test
    fun `polygon with fewer than three points contains nothing`() {
        assertFalse(Geometry.containsPoint(listOf(Point(0f, 0f), Point(1f, 1f)), Point(0.5f, 0.5f)))
    }

    @Test
    fun `area of triangle and square`() {
        assertEquals(0.5f, Geometry.area(listOf(Point(0f, 0f), Point(1f, 0f), Point(0f, 1f))), delta)
        assertEquals(4f, Geometry.area(listOf(Point(0f, 0f), Point(0f, 2f), Point(2f, 2f), Point(2f, 0f))), delta)
        assertEquals(0f, Geometry.area(listOf(Point(0f, 0f))), delta)
    }

    @Test
    fun `reflect bounces off the normal`() {
        val reflected = Geometry.reflect(Point(1f, -1f), Point(0f, 2f))
        assertEquals(1f, reflected.x, delta)
        assertEquals(1f, reflected.y, delta)
    }

    @Test
    fun `head-on reflection reverses velocity`() {
        val reflected = Geometry.reflect(Point(0f, 0.2f), Point(0f, -1f))
        assertEquals(0f, reflected.x, delta)
        assertEquals(-0.2f, reflected.y, delta)
    }

    @Test
    fun `closed loop is detected when the stroke crosses itself`() {
        val stroke = listOf(Point(0f, 0f), Point(1f, 0f), Point(1f, 1f), Point(0.5f, 1f))
        val loop = Geometry.closedLoop(stroke, Point(0.5f, -0.5f))
        assertNotNull(loop)
        assertEquals(Point(0.5f, 0f), loop!!.first())
        assertTrue(Geometry.containsPoint(loop, Point(0.75f, 0.5f)))
        assertFalse(Geometry.containsPoint(loop, Point(0.25f, 0.5f)))
    }

    @Test
    fun `open stroke has no loop`() {
        val stroke = listOf(Point(0f, 0f), Point(1f, 0f), Point(1f, 1f))
        assertNull(Geometry.closedLoop(stroke, Point(2f, 1f)))
        assertNull(Geometry.closedLoop(listOf(Point(0f, 0f), Point(1f, 0f)), Point(0f, 1f)))
    }

    @Test
    fun `angle distance wraps around`() {
        assertEquals(0.2f, Geometry.angleDistance(0.1f, -0.1f), delta)
        assertEquals(0.2f, Geometry.angleDistance((PI - 0.1).toFloat(), (-PI + 0.1).toFloat()), delta)
    }

    @Test
    fun `tilt direction normalizes or returns null`() {
        assertNull(Geometry.tiltDirection(0f, 0f))
        val direction = Geometry.tiltDirection(3f, 4f)!!
        assertEquals(0.6f, direction.x, delta)
        assertEquals(0.8f, direction.y, delta)
    }

    @Test
    fun `point arithmetic`() {
        assertEquals(Point(3f, 5f), Point(1f, 2f) + Point(2f, 3f))
        assertEquals(Point(-1f, -1f), Point(1f, 2f) - Point(2f, 3f))
        assertEquals(Point(2f, 4f), Point(1f, 2f) * 2f)
        assertEquals(Point.ZERO, Point.ZERO.normalized())
        assertEquals(5f, Point(3f, 4f).length(), delta)
    }

    @Test
    fun `stroke ending near an earlier point snaps closed`() {
        val stroke = listOf(Point(0f, 0f), Point(1f, 0f), Point(1f, 1f), Point(0f, 1f))
        val loop = Geometry.closedLoop(stroke, Point(0.02f, 0.05f), snap = 0.1f, minPerimeter = 1f)
        assertEquals(stroke + Point(0.02f, 0.05f), loop)
        assertTrue(Geometry.containsPoint(loop!!, Point(0.5f, 0.5f)))
    }

    @Test
    fun `snap needs enough perimeter and distance`() {
        val stroke = listOf(Point(0f, 0f), Point(1f, 0f), Point(1f, 1f), Point(0f, 1f))
        assertNull(Geometry.closedLoop(stroke, Point(0.02f, 0.05f), snap = 0.1f, minPerimeter = 10f))
        assertNull(Geometry.closedLoop(stroke, Point(0.3f, 0.5f), snap = 0.1f, minPerimeter = 1f))
        assertNull(Geometry.closedLoop(stroke, Point(0.02f, 0.05f)))
    }

    @Test
    fun `path length sums the segments`() {
        assertEquals(2f, Geometry.pathLength(listOf(Point(0f, 0f), Point(1f, 0f), Point(1f, 1f))), delta)
        assertEquals(0f, Geometry.pathLength(listOf(Point(0f, 0f))), delta)
    }
}
