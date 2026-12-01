package dev.uhlalari.umbra.domain

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class BeamShape(
    val center: Point,
    val radiusAlong: Float,
    val radiusAcross: Float,
    val rotationDegrees: Float,
)

sealed interface CollectResult {
    val artifacts: List<Artifact>

    data class Collected(override val artifacts: List<Artifact>) : CollectResult
    data class LevelCleared(override val artifacts: List<Artifact>) : CollectResult
}

object GardenRules {
    const val REACH = 0.10f
    const val RADAR_RADIUS = 0.40f
    const val HEARTBEAT_THRESHOLD = 0.15f
    const val HOVER_WINDOW_MS = 600L
    const val BATTERY_TICK_MS = 100L
    const val BATTERY_RESUME_LEVEL = 0.3f
    const val BATTERY_LOW_LEVEL = 0.2f

    private const val BEAM_NORMAL = 0.34f
    private const val BEAM_UV = 0.28f
    private const val BEAM_BOOST = 1.25f
    private const val BEAM_TILT_SHIFT = 0.9f
    private const val BEAM_TILT_STRETCH = 1.4f
    private const val BEAM_TILT_WIDEN = 0.45f
    private const val BATTERY_RECHARGE_PER_SECOND = 0.12f
    private const val UV_DRAIN_MULTIPLIER = 2f
    private const val UV_HINT_RADIUS = 0.25f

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

    fun gnomeProximity(artifacts: List<Artifact>, stylus: Point, viewport: Viewport): Float {
        val radar = RADAR_RADIUS * viewport.unit
        return artifacts
            .filter { it.kind.isGnome && !it.collected }
            .maxOfOrNull { gnome ->
                val distance = viewport.toPx(gnome.position).distanceTo(stylus)
                (1f - distance / radar).coerceAtLeast(0f)
            } ?: 0f
    }

    fun collect(artifacts: List<Artifact>, kind: ArtifactKind): CollectResult {
        val updated = artifacts.map { if (it.kind == kind) it.copy(collected = true) else it }
        return if (updated.all { it.collected }) {
            CollectResult.LevelCleared(updated)
        } else {
            CollectResult.Collected(updated)
        }
    }

    fun hiddenUvNearby(artifacts: List<Artifact>, stylus: Point, viewport: Viewport): Boolean =
        artifacts.any {
            !it.collected && it.visibility == Visibility.UV &&
                viewport.toPx(it.position).distanceTo(stylus) <= UV_HINT_RADIUS * viewport.unit
        }

    fun beamRadius(unit: Float, uvActive: Boolean, boosted: Boolean): Float {
        val base = if (uvActive) BEAM_UV else BEAM_NORMAL
        val boost = if (boosted) BEAM_BOOST else 1f
        return unit * base * boost
    }

    fun beamShape(tip: Point, radius: Float, tilt: Float, orientation: Float): BeamShape {
        val lean = (tilt / (PI.toFloat() / 2f)).coerceIn(0f, 1f)
        val shift = radius * lean * BEAM_TILT_SHIFT
        return BeamShape(
            center = Point(tip.x + sin(orientation) * shift, tip.y - cos(orientation) * shift),
            radiusAlong = radius * (1f + lean * BEAM_TILT_STRETCH),
            radiusAcross = radius * (1f + lean * BEAM_TILT_WIDEN),
            rotationDegrees = Math.toDegrees(orientation.toDouble()).toFloat(),
        )
    }

    fun drainBattery(energy: Float, drainPerSecond: Float, uvActive: Boolean, elapsedMs: Long): Float {
        val multiplier = if (uvActive) UV_DRAIN_MULTIPLIER else 1f
        return (energy - drainPerSecond * multiplier * elapsedMs / 1_000f).coerceAtLeast(0f)
    }

    fun rechargeBattery(energy: Float, elapsedMs: Long): Float =
        (energy + BATTERY_RECHARGE_PER_SECOND * elapsedMs / 1_000f).coerceAtMost(1f)

    fun heartbeatIntervalMs(proximity: Float): Long =
        (700L - (proximity.coerceIn(0f, 1f) * 450f).toLong()).coerceAtLeast(220L)
}
