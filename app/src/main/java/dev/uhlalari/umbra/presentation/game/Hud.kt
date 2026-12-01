package dev.uhlalari.umbra.presentation.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.uhlalari.umbra.R
import dev.uhlalari.umbra.presentation.UmbraColors

@Composable
fun Hud(state: GameState, onToggleSound: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .displayCutoutPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .background(UmbraColors.Panel, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            state.artifacts.forEach { artifact ->
                Image(
                    painter = painterResource(artifact.kind.drawableRes),
                    contentDescription = stringResource(artifact.kind.labelRes),
                    modifier = Modifier.size(32.dp),
                    alpha = if (artifact.collected) 1f else 0.3f,
                    colorFilter = if (artifact.collected) {
                        null
                    } else {
                        ColorFilter.tint(UmbraColors.Slate, BlendMode.SrcIn)
                    },
                )
            }
        }
        SoundToggle(muted = state.muted, onClick = onToggleSound)
    }
}

@Composable
private fun SoundToggle(muted: Boolean, onClick: () -> Unit) {
    val label = stringResource(if (muted) R.string.sound_off else R.string.sound_on)
    val color = if (muted) UmbraColors.Slate else UmbraColors.Cyan
    Canvas(
        modifier = Modifier
            .size(40.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(8.dp),
    ) {
        val w = size.width
        val h = size.height
        val speaker = Path().apply {
            moveTo(0f, h * 0.35f)
            lineTo(w * 0.25f, h * 0.35f)
            lineTo(w * 0.5f, h * 0.1f)
            lineTo(w * 0.5f, h * 0.9f)
            lineTo(w * 0.25f, h * 0.65f)
            lineTo(0f, h * 0.65f)
            close()
        }
        drawPath(speaker, color)
        val stroke = Stroke(width = w * 0.08f, cap = StrokeCap.Round)
        if (muted) {
            drawLine(color, Offset(w * 0.65f, h * 0.32f), Offset(w * 0.95f, h * 0.68f), stroke.width, StrokeCap.Round)
            drawLine(color, Offset(w * 0.95f, h * 0.32f), Offset(w * 0.65f, h * 0.68f), stroke.width, StrokeCap.Round)
        } else {
            listOf(0.3f, 0.55f).forEach { spread ->
                drawArc(
                    color = color,
                    startAngle = -45f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(w * (0.5f - spread), h * (0.5f - spread)),
                    size = Size(w * spread * 2, h * spread * 2),
                    style = stroke,
                )
            }
        }
    }
}
