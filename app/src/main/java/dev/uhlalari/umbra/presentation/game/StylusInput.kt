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
            val x = change.position.x
            val y = change.position.y
            when (event.type) {
                PointerEventType.Enter, PointerEventType.Move -> if (change.pressed) {
                    onIntent(GameIntent.StylusDrag(x, y, change.uptimeMillis, sideButton))
                    change.consume()
                } else {
                    onIntent(
                        GameIntent.StylusHover(
                            x = x,
                            y = y,
                            uptimeMillis = change.uptimeMillis,
                            sideButton = sideButton,
                            tilt = pose.tilt,
                            orientation = pose.orientation,
                        ),
                    )
                }
                PointerEventType.Press -> {
                    onIntent(GameIntent.StylusDown(x, y, change.uptimeMillis, sideButton))
                    change.consume()
                }
                PointerEventType.Release -> onIntent(GameIntent.StylusUp)
                PointerEventType.Exit -> onIntent(GameIntent.StylusExit)
            }
        }
    }
}
