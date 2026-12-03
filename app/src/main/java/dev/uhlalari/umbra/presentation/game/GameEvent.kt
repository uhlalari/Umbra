package dev.uhlalari.umbra.presentation.game

sealed interface GameEvent {
    data object CoreHit : GameEvent
    data object Cut : GameEvent
    data object Overload : GameEvent
    data object Reflected : GameEvent
    data object UvToggled : GameEvent
    data class CageClosed(val kills: Int) : GameEvent
    data class GameOver(val newRecord: Boolean) : GameEvent
    data class WaveStarted(val number: Int) : GameEvent
}
