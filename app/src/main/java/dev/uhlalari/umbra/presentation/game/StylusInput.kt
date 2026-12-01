package dev.uhlalari.umbra.presentation.game

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import dev.uhlalari.umbra.core.hardware.StylusPoseTracker

fun Modifier.stylusInput(pose: StylusPoseTracker, onIntent: (GameIntent) -> Unit): Modifier = pointerInput(pose, onIntent) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.type == PointerType.Stylus } ?: continue
            val sideButton = event.buttons.isPrimaryPressed || event.buttons.isSecondaryPressed
            when (event.type) {
                PointerEventType.Enter, PointerEventType.Move -> if (!change.pressed) {
                    onIntent(
                        GameIntent.StylusHover(
                            x = change.position.x,
                            y = change.position.y,
                            uvPressed = sideButton,
                            uptimeMillis = change.uptimeMillis,
                            tilt = pose.tilt,
                            orientation = pose.orientation,
                        ),
                    )
                }
                PointerEventType.Press -> {
                    onIntent(GameIntent.StylusTap(change.position.x, change.position.y, change.uptimeMillis))
                    change.consume()
                }
                PointerEventType.Exit -> onIntent(GameIntent.StylusExit)
            }
        }
    }
}
