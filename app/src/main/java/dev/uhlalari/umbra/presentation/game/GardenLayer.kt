package dev.uhlalari.umbra.presentation.game

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import dev.uhlalari.umbra.domain.ArtifactKind
import dev.uhlalari.umbra.presentation.UmbraColors
import kotlin.math.roundToInt

private const val ARTIFACT_SIZE = 0.10f
private const val GNOME_SIZE = 0.16f
private const val ARTIFACT_ALPHA = 0.85f

@Composable
fun GardenLayer(state: GameState, modifier: Modifier = Modifier) {
    val artifactImages = ArtifactKind.entries.associateWith { ImageBitmap.imageResource(it.drawableRes) }
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0.6f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse",
    )

    Canvas(modifier) {
        val unit = minOf(size.width, size.height)
        state.artifacts.filter { !it.collected }.forEach { artifact ->
            val center = Offset(artifact.position.x * size.width, artifact.position.y * size.height)
            if (artifact.isVisible(state.uvActive)) {
                val spriteSize = unit * if (artifact.kind.isGnome) GNOME_SIZE else ARTIFACT_SIZE
                drawSpriteCentered(artifactImages.getValue(artifact.kind), center, spriteSize, ARTIFACT_ALPHA)
            } else {
                drawUvShimmer(center, unit, pulse)
            }
        }
    }
}

private fun DrawScope.drawUvShimmer(center: Offset, unit: Float, pulse: Float) {
    val radius = unit * 0.05f * pulse
    drawCircle(
        brush = Brush.radialGradient(
            listOf(UmbraColors.Violet.copy(alpha = 0.35f * pulse), Color.Transparent),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}

private fun DrawScope.drawSpriteCentered(image: ImageBitmap, center: Offset, targetSize: Float, alpha: Float) {
    val ratio = image.width.toFloat() / image.height
    val width = if (ratio >= 1f) targetSize else targetSize * ratio
    val height = if (ratio >= 1f) targetSize / ratio else targetSize
    drawImage(
        image = image,
        dstOffset = IntOffset((center.x - width / 2).roundToInt(), (center.y - height / 2).roundToInt()),
        dstSize = IntSize(width.roundToInt(), height.roundToInt()),
        alpha = alpha,
    )
}
