package dev.uhlalari.umbra.presentation.game

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import dev.uhlalari.umbra.domain.Artifact
import dev.uhlalari.umbra.domain.ArtifactKind
import dev.uhlalari.umbra.domain.GnomeKind
import dev.uhlalari.umbra.domain.Visibility
import dev.uhlalari.umbra.presentation.UmbraColors
import kotlin.math.roundToInt

private const val ARTIFACT_SIZE = 0.16f
private const val CHEST_SIZE = 0.22f
private const val GNOME_SIZE = 0.20f
private const val FOCUS_SCALE = 1.18f

@Composable
fun GardenLayer(state: GameState, modifier: Modifier = Modifier) {
    val artifactImages = ArtifactKind.entries.associateWith { ImageBitmap.imageResource(it.drawableRes) }
    val gnomeImages = GnomeKind.entries.associateWith { ImageBitmap.imageResource(it.drawableRes) }
    val gnomePositions = state.gnomes.map { gnome ->
        key(gnome.kind) {
            val position by animateOffsetAsState(
                targetValue = Offset(gnome.position.x, gnome.position.y),
                animationSpec = tween(durationMillis = 450),
                label = "gnome",
            )
            gnome.kind to position
        }
    }
    val focusScale by animateFloatAsState(
        targetValue = if (state.focused != null) FOCUS_SCALE else 1f,
        label = "focus",
    )
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0.6f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse",
    )

    Canvas(modifier) {
        val unit = minOf(size.width, size.height)
        gnomePositions.forEach { (kind, position) ->
            val center = Offset(position.x * size.width, position.y * size.height)
            drawSpriteCentered(gnomeImages.getValue(kind), center, unit * GNOME_SIZE, alpha = 0.92f)
        }
        state.artifacts.filter { it.isVisible(state.uvActive) }.forEach { artifact ->
            drawArtifact(
                artifact = artifact,
                image = artifactImages.getValue(artifact.kind),
                unit = unit,
                focused = artifact.kind == state.focused,
                focusScale = focusScale,
                chestUnlocked = state.hasKey,
                pulse = pulse,
            )
        }
        val keyArtifact = state.artifacts.first { it.kind == ArtifactKind.KEY }
        if (state.keyHintVisible && !keyArtifact.collected) {
            val center = Offset(keyArtifact.position.x * size.width, keyArtifact.position.y * size.height)
            drawCircle(
                color = UmbraColors.Cyan.copy(alpha = pulse),
                radius = unit * 0.12f * (2f - pulse),
                center = center,
                style = Stroke(width = unit * 0.008f),
            )
        }
    }
}

private fun DrawScope.drawArtifact(
    artifact: Artifact,
    image: ImageBitmap,
    unit: Float,
    focused: Boolean,
    focusScale: Float,
    chestUnlocked: Boolean,
    pulse: Float,
) {
    val isChest = artifact.kind == ArtifactKind.CHEST
    val center = Offset(artifact.position.x * size.width, artifact.position.y * size.height)
    val baseSize = unit * if (isChest) CHEST_SIZE else ARTIFACT_SIZE
    val spriteSize = if (focused) baseSize * focusScale else baseSize
    val glowing = focused || (isChest && chestUnlocked)

    if (glowing) {
        val aura = if (artifact.visibility == Visibility.UV) UmbraColors.VioletAura else UmbraColors.CyanAura
        val radius = spriteSize * 0.85f * if (isChest && !focused) pulse else 1f
        drawCircle(
            brush = Brush.radialGradient(listOf(aura, Color.Transparent), center = center, radius = radius),
            radius = radius,
            center = center,
        )
    }
    val alpha = when {
        isChest && !chestUnlocked -> 0.45f
        focused -> 1f
        else -> 0.78f
    }
    drawSpriteCentered(image, center, spriteSize, alpha)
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
