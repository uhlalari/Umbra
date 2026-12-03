package dev.uhlalari.umbra.presentation.game

sealed interface GameIntent {
    data object Pause : GameIntent
    data object Restart : GameIntent
    data object Resume : GameIntent
    data object StylusExit : GameIntent
    data object StylusUp : GameIntent
    data object ToggleSound : GameIntent
    data class StylusDown(
        val x: Float,
        val y: Float,
        val uptimeMillis: Long,
        val sideButton: Boolean = false,
    ) : GameIntent
    data class StylusDrag(
        val x: Float,
        val y: Float,
        val uptimeMillis: Long = 0L,
        val sideButton: Boolean = false,
    ) : GameIntent
    data class StylusHover(
        val x: Float,
        val y: Float,
        val uptimeMillis: Long,
        val sideButton: Boolean = false,
        val tilt: Float = 0f,
        val orientation: Float = 0f,
    ) : GameIntent
    data class ViewportChanged(val width: Float, val height: Float) : GameIntent
}
