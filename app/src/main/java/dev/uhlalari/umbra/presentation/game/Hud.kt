package dev.uhlalari.umbra.presentation.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uhlalari.umbra.R
import dev.uhlalari.umbra.presentation.UmbraColors

@Composable
fun Hud(state: GameState, onToggleSound: () -> Unit, modifier: Modifier = Modifier) {
    val world = state.world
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
        Column {
            BasicText(
                text = formatElapsed(world?.elapsedMs ?: 0L),
                style = TextStyle(color = UmbraColors.Cyan, fontSize = 22.sp, fontWeight = FontWeight.Bold),
            )
            BasicText(
                text = stringResource(R.string.hud_wave, world?.wave?.number ?: 0),
                style = TextStyle(color = UmbraColors.Slate, fontSize = 12.sp, fontWeight = FontWeight.Bold),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(
                text = stringResource(R.string.hud_core),
                style = TextStyle(color = UmbraColors.Slate, fontSize = 10.sp),
            )
            IntegrityBar(world?.core?.integrity ?: 1f)
            BasicText(
                text = stringResource(R.string.hud_record, formatElapsed(state.records.bestSurvivalMs)),
                style = TextStyle(color = UmbraColors.Slate, fontSize = 10.sp),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BasicText(
                    text = (world?.kills ?: 0).toString(),
                    style = TextStyle(color = UmbraColors.CrawlerViolet, fontSize = 22.sp, fontWeight = FontWeight.Bold),
                )
                BasicText(
                    text = stringResource(if (world?.uvActive == true) R.string.hud_uv else R.string.hud_kills),
                    style = TextStyle(
                        color = if (world?.uvActive == true) UmbraColors.Phantom else UmbraColors.Slate,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
            SoundToggle(muted = state.muted, onClick = onToggleSound)
        }
    }
}

@Composable
private fun IntegrityBar(integrity: Float) {
    val color = if (integrity < 0.3f) UmbraColors.Magenta else UmbraColors.Cyan
    Canvas(
        Modifier
            .padding(vertical = 4.dp)
            .width(120.dp)
            .height(6.dp),
    ) {
        val radius = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(color.copy(alpha = 0.2f), cornerRadius = radius)
        drawRoundRect(color, size = Size(size.width * integrity.coerceIn(0f, 1f), size.height), cornerRadius = radius)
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
