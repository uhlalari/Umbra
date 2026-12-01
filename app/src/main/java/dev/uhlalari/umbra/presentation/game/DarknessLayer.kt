package dev.uhlalari.umbra.presentation.game

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import dev.uhlalari.umbra.domain.GardenRules
import dev.uhlalari.umbra.presentation.UmbraColors

@Composable
fun DarknessLayer(state: GameState, modifier: Modifier = Modifier) {
    val beamFactor by animateFloatAsState(
        targetValue = GardenRules.beamRadius(1f, state.uvActive, state.lanternBoost),
        label = "beam",
    )
    val tilt by animateFloatAsState(state.tilt, label = "tilt")
    val flicker by rememberInfiniteTransition(label = "flicker").animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 900
                0.82f at 90
                1f at 160
                0.9f at 420
                0.7f at 480
                1f at 560
            },
            repeatMode = RepeatMode.Restart,
        ),
        label = "flicker",
    )
    val lowBattery = state.battery < GardenRules.BATTERY_LOW_LEVEL

    Canvas(modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        drawRect(UmbraColors.Void)
        val stylus = state.stylus?.takeIf { state.lightOn } ?: return@Canvas
        val radius = beamFactor * minOf(size.width, size.height) * if (lowBattery) flicker else 1f
        val beam = GardenRules.beamShape(stylus, radius, tilt, state.orientation)
        val center = Offset(beam.center.x, beam.center.y)
        rotate(beam.rotationDegrees, pivot = center) {
            scale(beam.radiusAcross / radius, beam.radiusAlong / radius, pivot = center) {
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
                val core = if (state.uvActive) UmbraColors.UvTint else UmbraColors.LanternCore
                val edge = if (state.uvActive) UmbraColors.UvTint else UmbraColors.LanternEdge
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to core,
                        0.7f to edge,
                        1f to Color.Transparent,
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                )
            }
        }
    }
}
