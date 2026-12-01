package dev.uhlalari.umbra.presentation.game

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import dev.uhlalari.umbra.domain.GardenRules
import dev.uhlalari.umbra.presentation.UmbraColors

@Composable
fun DarknessLayer(state: GameState, modifier: Modifier = Modifier) {
    val beamFactor by animateFloatAsState(
        targetValue = GardenRules.beamRadius(1f, state.uvActive, state.lanternBoost, state.drained),
        label = "beam",
    )
    Canvas(modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        drawRect(UmbraColors.Void)
        val stylus = state.stylus ?: return@Canvas
        val center = Offset(stylus.x, stylus.y)
        val radius = beamFactor * minOf(size.width, size.height)
        drawCircle(
            brush = Brush.radialGradient(
                0f to Color.Black,
                0.55f to Color.Black,
                1f to Color.Transparent,
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
            blendMode = BlendMode.DstOut,
        )
        if (state.uvActive) {
            drawCircle(UmbraColors.UvTint, radius = radius * 0.85f, center = center)
        }
    }
}
