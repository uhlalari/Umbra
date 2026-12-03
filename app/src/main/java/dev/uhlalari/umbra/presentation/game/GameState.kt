package dev.uhlalari.umbra.presentation.game

import dev.uhlalari.umbra.domain.AbyssWorld
import dev.uhlalari.umbra.domain.Point
import dev.uhlalari.umbra.domain.Records
import dev.uhlalari.umbra.domain.Viewport

enum class Phase { READY, PLAYING, OVER }

data class RunResult(
    val survivalMs: Long,
    val wave: Int,
    val cageCombo: Int,
    val kills: Int,
    val newRecord: Boolean,
)

data class GameState(
    val hover: Point? = null,
    val paused: Boolean = false,
    val pen: Point? = null,
    val phase: Phase = Phase.READY,
    val records: Records = Records(),
    val result: RunResult? = null,
    val shieldAngle: Float? = null,
    val threat: Float = 0f,
    val viewport: Viewport? = null,
    val world: AbyssWorld? = null,
) {
    val muted: Boolean get() = records.muted
    val drawing: Boolean get() = world?.drawing == true
    val playing: Boolean get() = phase == Phase.PLAYING && !paused
}
