package dev.uhlalari.umbra.domain

import kotlin.math.min

data class Viewport(val width: Float, val height: Float) {
    val unit: Float get() = min(width, height)

    fun toWorld(px: Point): Point = Point(px.x / unit, px.y / unit)

    fun toPx(world: Point): Point = Point(world.x * unit, world.y * unit)

    fun arena(): Arena = Arena(width / unit, height / unit)
}
