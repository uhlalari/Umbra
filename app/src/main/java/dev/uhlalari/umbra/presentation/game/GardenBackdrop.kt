package dev.uhlalari.umbra.presentation.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import dev.uhlalari.umbra.R
import dev.uhlalari.umbra.domain.AbyssRules
import dev.uhlalari.umbra.domain.Point
import dev.uhlalari.umbra.presentation.UmbraColors

@Composable
fun GardenBackdrop(state: GameState, modifier: Modifier = Modifier) {
    val uv = state.world?.uvActive == true
    Box(modifier) {
        Image(
            painter = painterResource(R.drawable.bg_garden),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Canvas(Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
            drawRect(UmbraColors.Void.copy(alpha = if (uv) UV_DARKNESS else DARKNESS))
            val unit = state.viewport?.unit ?: return@Canvas
            val world = state.world ?: return@Canvas
            fun reveal(center: Point, radius: Float) {
                val origin = Offset(center.x * unit, center.y * unit)
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to Color.Black,
                        0.5f to Color.Black.copy(alpha = 0.7f),
                        1f to Color.Transparent,
                        center = origin,
                        radius = radius * unit,
                    ),
                    radius = radius * unit,
                    center = origin,
                    blendMode = BlendMode.DstOut,
                )
            }
            reveal(world.core.center, AbyssRules.CORE_GLOW_RADIUS * 1.2f)
            (state.hover ?: state.pen)?.let { reveal(it, AbyssRules.LANTERN_RADIUS) }
            if (uv) drawRect(UmbraColors.UvTint)
        }
    }
}

private const val DARKNESS = 0.9f
private const val UV_DARKNESS = 0.6f
