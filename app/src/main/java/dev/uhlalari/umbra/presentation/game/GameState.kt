package dev.uhlalari.umbra.presentation.game

import dev.uhlalari.umbra.domain.Artifact
import dev.uhlalari.umbra.domain.ArtifactKind
import dev.uhlalari.umbra.domain.BeamShape
import dev.uhlalari.umbra.domain.GardenLevel
import dev.uhlalari.umbra.domain.GardenRules
import dev.uhlalari.umbra.domain.Point
import dev.uhlalari.umbra.domain.Viewport

data class LevelResult(val timeMs: Long, val bestMs: Long, val newRecord: Boolean)

data class GameState(
    val artifacts: List<Artifact> = GardenLevel.artifacts(),
    val battery: Float = 1f,
    val bestTimes: Map<Int, Long> = emptyMap(),
    val depleted: Boolean = false,
    val focused: ArtifactKind? = null,
    val gnomeProximity: Float = 0f,
    val level: Int = 0,
    val muted: Boolean = false,
    val orientation: Float = 0f,
    val result: LevelResult? = null,
    val startedAtMillis: Long = 0L,
    val stylus: Point? = null,
    val tilt: Float = 0f,
    val uvActive: Boolean = false,
    val uvHintVisible: Boolean = false,
    val viewport: Viewport? = null,
) {
    val completed: Boolean get() = result != null
    val lanternBoost: Boolean get() = isCollected(ArtifactKind.LANTERN)
    val lightOn: Boolean get() = stylus != null && !depleted
    val isLastLevel: Boolean get() = level == GardenLevel.count - 1

    fun beam(viewport: Viewport): BeamShape? {
        val tip = stylus?.takeIf { !depleted } ?: return null
        val radius = GardenRules.beamRadius(viewport.unit, uvActive, lanternBoost)
        return GardenRules.beamShape(tip, radius, tilt, orientation)
    }

    fun isCollected(kind: ArtifactKind): Boolean = artifacts.any { it.kind == kind && it.collected }
}
