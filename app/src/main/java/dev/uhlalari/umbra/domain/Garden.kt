package dev.uhlalari.umbra.domain

import kotlin.math.hypot
import kotlin.math.min

data class Point(val x: Float, val y: Float) {
    fun distanceTo(other: Point): Float = hypot(x - other.x, y - other.y)
}

data class Viewport(val width: Float, val height: Float) {
    val unit: Float get() = min(width, height)

    fun toPx(normalized: Point): Point = Point(normalized.x * width, normalized.y * height)

    fun toNormalized(px: Point): Point = Point(px.x / width, px.y / height)
}

enum class ArtifactKind(val isGnome: Boolean = false) {
    HAT,
    LANTERN,
    MUSHROOM,
    SCROLL,
    KEY,
    GNOME_WISE(isGnome = true),
    GNOME_CYBER(isGnome = true),
}

enum class Visibility { NORMAL, UV }

data class Artifact(
    val kind: ArtifactKind,
    val position: Point,
    val visibility: Visibility,
    val collected: Boolean = false,
) {
    fun isVisible(uvActive: Boolean): Boolean =
        !collected && (visibility == Visibility.NORMAL || uvActive)
}

data class Progress(
    val collected: Set<ArtifactKind> = emptySet(),
    val muted: Boolean = false,
    val level: Int = 0,
    val bestTimes: Map<Int, Long> = emptyMap(),
)

interface ProgressStore {
    fun load(): Progress
    fun save(progress: Progress)
}
