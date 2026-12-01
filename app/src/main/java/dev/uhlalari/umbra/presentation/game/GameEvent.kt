package dev.uhlalari.umbra.presentation.game

sealed interface GameEvent {
    data object ArtifactCollected : GameEvent
    data object ChestLocked : GameEvent
    data object FocusChanged : GameEvent
    data object GnomeFled : GameEvent
    data object LightDrained : GameEvent
    data object UvToggled : GameEvent
    data object Victory : GameEvent
}
