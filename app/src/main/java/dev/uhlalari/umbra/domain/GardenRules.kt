package dev.uhlalari.umbra.domain

import kotlin.random.Random

sealed interface CollectResult {
    data object ChestLocked : CollectResult
    data class Collected(val artifacts: List<Artifact>) : CollectResult
    data class ChestOpened(val artifacts: List<Artifact>) : CollectResult
}

object GardenRules {
    const val REACH = 0.10f
    const val GNOME_LIT_RADIUS = 0.09f
    const val RADAR_RADIUS = 0.40f
    const val HEARTBEAT_THRESHOLD = 0.15f
    const val HOVER_WINDOW_MS = 600L
    const val CYBER_DRAIN_DELAY_MS = 1_000L
    const val DRAIN_DURATION_MS = 4_000L
    const val KEY_HINT_MS = 2_000L

    private const val BEAM_NORMAL = 0.34f
    private const val BEAM_UV = 0.28f
    private const val BEAM_BOOST = 1.25f
    private const val BEAM_DRAINED = 0.55f
    private const val FLEE_MIN_DISTANCE = 0.30f
    private const val FLEE_ATTEMPTS = 8

    fun focusedArtifact(
        artifacts: List<Artifact>,
        stylus: Point,
        viewport: Viewport,
        uvActive: Boolean,
    ): ArtifactKind? = artifacts
        .filter { it.isVisible(uvActive) }
        .map { it to viewport.toPx(it.position).distanceTo(stylus) }
        .filter { (_, distance) -> distance <= REACH * viewport.unit }
        .minByOrNull { (_, distance) -> distance }
        ?.first
        ?.kind

    fun gnomeProximity(gnomes: List<Gnome>, stylus: Point, viewport: Viewport): Float {
        val radar = RADAR_RADIUS * viewport.unit
        return gnomes.maxOfOrNull { gnome ->
            val distance = viewport.toPx(gnome.position).distanceTo(stylus)
            (1f - distance / radar).coerceAtLeast(0f)
        } ?: 0f
    }

    fun litGnome(gnomes: List<Gnome>, stylus: Point, viewport: Viewport): Gnome? = gnomes
        .map { it to viewport.toPx(it.position).distanceTo(stylus) }
        .filter { (_, distance) -> distance <= GNOME_LIT_RADIUS * viewport.unit }
        .minByOrNull { (_, distance) -> distance }
        ?.first

    fun collect(artifacts: List<Artifact>, kind: ArtifactKind): CollectResult {
        val hasKey = artifacts.any { it.kind == ArtifactKind.KEY && it.collected }
        if (kind == ArtifactKind.CHEST && !hasKey) return CollectResult.ChestLocked
        val updated = artifacts.map { if (it.kind == kind) it.copy(collected = true) else it }
        return if (kind == ArtifactKind.CHEST) {
            CollectResult.ChestOpened(updated)
        } else {
            CollectResult.Collected(updated)
        }
    }

    fun fleeSpot(random: Random, avoid: Point): Point {
        var candidate = randomSpot(random)
        repeat(FLEE_ATTEMPTS) {
            if (candidate.distanceTo(avoid) >= FLEE_MIN_DISTANCE) return candidate
            candidate = randomSpot(random)
        }
        return Point(1f - avoid.x, 1f - avoid.y).clampToGarden()
    }

    fun beamRadius(unit: Float, uvActive: Boolean, boosted: Boolean, drained: Boolean): Float {
        val base = if (uvActive) BEAM_UV else BEAM_NORMAL
        val boost = if (boosted) BEAM_BOOST else 1f
        val drain = if (drained) BEAM_DRAINED else 1f
        return unit * base * boost * drain
    }

    fun heartbeatIntervalMs(proximity: Float): Long =
        (700L - (proximity.coerceIn(0f, 1f) * 450f).toLong()).coerceAtLeast(220L)

    private fun randomSpot(random: Random) = Point(
        x = 0.12f + random.nextFloat() * 0.76f,
        y = 0.22f + random.nextFloat() * 0.63f,
    )

    private fun Point.clampToGarden() = Point(x.coerceIn(0.12f, 0.88f), y.coerceIn(0.22f, 0.85f))
}
