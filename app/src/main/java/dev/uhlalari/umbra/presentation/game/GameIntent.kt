package dev.uhlalari.umbra.presentation.game

sealed interface GameIntent {
    data object NextLevel : GameIntent
    data object StylusExit : GameIntent
    data object ToggleSound : GameIntent
    data class StylusHover(
        val x: Float,
        val y: Float,
        val uvPressed: Boolean,
        val uptimeMillis: Long,
        val tilt: Float = 0f,
        val orientation: Float = 0f,
    ) : GameIntent
    data class StylusTap(val x: Float, val y: Float, val uptimeMillis: Long) : GameIntent
    data class ViewportChanged(val width: Float, val height: Float) : GameIntent
}
