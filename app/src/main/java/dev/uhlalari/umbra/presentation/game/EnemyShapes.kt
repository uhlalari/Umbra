package dev.uhlalari.umbra.presentation.game

import dev.uhlalari.umbra.domain.Point
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object EnemyShapes {

    private const val TAU = (2 * PI).toFloat()

    fun triangle(center: Point, radius: Float, heading: Float): List<Point> = listOf(
        polar(center, radius * 1.25f, heading),
        polar(center, radius, heading + 2.4f),
        polar(center, radius, heading - 2.4f),
    )

    fun hexagon(center: Point, radius: Float, rotation: Float = 0f): List<Point> =
        regular(center, radius, sides = 6, rotation = rotation - (PI / 2).toFloat())

    fun star(center: Point, outer: Float, inner: Float, heading: Float): List<Point> =
        (0 until 16).map { index ->
            val angle = heading + index * TAU / 16
            val radius = when {
                index % 4 == 0 -> outer
                index % 2 == 0 -> outer * 0.55f
                else -> inner
            }
            polar(center, radius, angle)
        }

    fun crystal(center: Point, radius: Float): List<Point> = listOf(
        Point(center.x, center.y - radius * 1.25f),
        Point(center.x + radius * 0.8f, center.y - radius * 0.35f),
        Point(center.x + radius * 0.7f, center.y + radius * 0.5f),
        Point(center.x, center.y + radius * 1.25f),
        Point(center.x - radius * 0.7f, center.y + radius * 0.5f),
        Point(center.x - radius * 0.8f, center.y - radius * 0.35f),
    )

    fun wisp(center: Point, radius: Float, heading: Float): List<Point> = listOf(
        polar(center, radius * 1.2f, heading),
        polar(center, radius * 0.7f, heading + 1.3f),
        polar(center, radius * 1.1f, heading + 2.6f),
        polar(center, radius * 0.5f, heading + PI.toFloat()),
        polar(center, radius * 1.1f, heading - 2.6f),
        polar(center, radius * 0.7f, heading - 1.3f),
    )

    fun regular(center: Point, radius: Float, sides: Int, rotation: Float = 0f): List<Point> =
        (0 until sides).map { polar(center, radius, rotation + it * TAU / sides) }

    fun burstRays(seed: Int, count: Int = 12): List<Pair<Float, Float>> {
        val random = kotlin.random.Random(seed)
        return List(count) { index ->
            val angle = index * TAU / count + random.nextFloat() * 0.4f
            val reach = 0.55f + random.nextFloat() * 0.45f
            angle to reach
        }
    }

    fun polar(center: Point, radius: Float, angle: Float): Point =
        Point(center.x + cos(angle) * radius, center.y + sin(angle) * radius)
}
