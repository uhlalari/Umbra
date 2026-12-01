package dev.uhlalari.umbra.presentation.game

import dev.uhlalari.umbra.domain.Artifact
import dev.uhlalari.umbra.domain.ArtifactKind
import dev.uhlalari.umbra.domain.GardenLevel
import dev.uhlalari.umbra.domain.Gnome
import dev.uhlalari.umbra.domain.Point
import dev.uhlalari.umbra.domain.Viewport

data class GameState(
    val artifacts: List<Artifact> = GardenLevel.artifacts(),
    val completed: Boolean = false,
    val drained: Boolean = false,
    val focused: ArtifactKind? = null,
    val gnomeProximity: Float = 0f,
    val gnomes: List<Gnome> = GardenLevel.gnomes(),
    val keyHintVisible: Boolean = false,
    val muted: Boolean = false,
    val stylus: Point? = null,
    val uvActive: Boolean = false,
    val viewport: Viewport? = null,
) {
    val hasKey: Boolean get() = isCollected(ArtifactKind.KEY)
    val lanternBoost: Boolean get() = isCollected(ArtifactKind.LANTERN)

    fun isCollected(kind: ArtifactKind): Boolean = artifacts.any { it.kind == kind && it.collected }
}
