package dev.uhlalari.umbra.presentation.game

sealed interface GameEvent {
    data object ArtifactCollected : GameEvent
    data object BatteryDepleted : GameEvent
    data object BatteryRecovered : GameEvent
    data object FocusChanged : GameEvent
    data object UvToggled : GameEvent
    data object Victory : GameEvent
}
