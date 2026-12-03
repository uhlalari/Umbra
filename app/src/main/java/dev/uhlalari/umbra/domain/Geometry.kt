package dev.uhlalari.umbra.domain

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

data class Point(val x: Float, val y: Float) {
    operator fun plus(other: Point) = Point(x + other.x, y + other.y)
    operator fun minus(other: Point) = Point(x - other.x, y - other.y)
    operator fun times(factor: Float) = Point(x * factor, y * factor)

    fun dot(other: Point): Float = x * other.x + y * other.y
    fun length(): Float = hypot(x, y)
    fun distanceTo(other: Point): Float = hypot(x - other.x, y - other.y)

    fun normalized(): Point {
        val length = length()
        return if (length == 0f) ZERO else Point(x / length, y / length)
    }

    companion object {
        val ZERO = Point(0f, 0f)
    }
}

data class Segment(val start: Point, val end: Point) {
    val length: Float get() = start.distanceTo(end)
}

object Geometry {

    private const val EPSILON = 1e-6f

    fun distanceToSegment(point: Point, segment: Segment): Float =
        point.distanceTo(closestPointOnSegment(point, segment))

    fun closestPointOnSegment(point: Point, segment: Segment): Point {
        val direction = segment.end - segment.start
        val lengthSquared = direction.dot(direction)
        if (lengthSquared < EPSILON) return segment.start
        val t = ((point - segment.start).dot(direction) / lengthSquared).coerceIn(0f, 1f)
        return segment.start + direction * t
    }

    fun segmentHitsCircle(segment: Segment, center: Point, radius: Float): Boolean =
        distanceToSegment(center, segment) <= radius

    fun intersection(a: Segment, b: Segment): Point? {
        val r = a.end - a.start
        val s = b.end - b.start
        val denominator = cross(r, s)
        if (abs(denominator) < EPSILON) return null
        val offset = b.start - a.start
        val t = cross(offset, s) / denominator
        val u = cross(offset, r) / denominator
        if (t < 0f || t > 1f || u < 0f || u > 1f) return null
        return a.start + r * t
    }

    fun containsPoint(polygon: List<Point>, point: Point): Boolean {
        if (polygon.size < 3) return false
        var inside = false
        var j = polygon.lastIndex
        for (i in polygon.indices) {
            val a = polygon[i]
            val b = polygon[j]
            val crosses = (a.y > point.y) != (b.y > point.y) &&
                point.x < (b.x - a.x) * (point.y - a.y) / (b.y - a.y) + a.x
            if (crosses) inside = !inside
            j = i
        }
        return inside
    }

    fun area(polygon: List<Point>): Float {
        if (polygon.size < 3) return 0f
        var sum = 0f
        var j = polygon.lastIndex
        for (i in polygon.indices) {
            sum += cross(polygon[j], polygon[i])
            j = i
        }
        return abs(sum) / 2f
    }

    fun reflect(velocity: Point, normal: Point): Point {
        val n = normal.normalized()
        return velocity - n * (2f * velocity.dot(n))
    }

    fun closedLoop(stroke: List<Point>, next: Point, snap: Float = 0f, minPerimeter: Float = 0f): List<Point>? {
        if (stroke.size < 3) return null
        val newSegment = Segment(stroke.last(), next)
        for (i in 0 until stroke.size - 2) {
            val crossing = intersection(Segment(stroke[i], stroke[i + 1]), newSegment) ?: continue
            val loop = buildList {
                add(crossing)
                addAll(stroke.subList(i + 1, stroke.size))
            }
            if (loop.size >= 3) return loop
        }
        if (snap <= 0f) return null
        var remaining = pathLength(stroke) + stroke.last().distanceTo(next)
        for (i in 0 until stroke.size - 2) {
            if (remaining < minPerimeter) return null
            if (stroke[i].distanceTo(next) <= snap) return stroke.subList(i, stroke.size) + next
            remaining -= stroke[i].distanceTo(stroke[i + 1])
        }
        return null
    }

    fun pathLength(points: List<Point>): Float =
        points.zipWithNext().sumOf { (a, b) -> a.distanceTo(b).toDouble() }.toFloat()

    fun angleDistance(a: Float, b: Float): Float {
        val twoPi = (2 * Math.PI).toFloat()
        var diff = (a - b) % twoPi
        if (diff < 0) diff += twoPi
        return if (diff > Math.PI) twoPi - diff else diff
    }

    fun unitVector(angle: Float): Point = Point(kotlin.math.cos(angle), kotlin.math.sin(angle))

    fun tiltDirection(tiltX: Float, tiltY: Float): Point? {
        val magnitude = sqrt(tiltX * tiltX + tiltY * tiltY)
        return if (magnitude < EPSILON) null else Point(tiltX / magnitude, tiltY / magnitude)
    }

    private fun cross(a: Point, b: Point): Float = a.x * b.y - a.y * b.x
}
