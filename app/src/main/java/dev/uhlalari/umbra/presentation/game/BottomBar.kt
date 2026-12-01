package dev.uhlalari.umbra.presentation.game

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uhlalari.umbra.R
import dev.uhlalari.umbra.domain.GardenRules
import dev.uhlalari.umbra.presentation.UmbraColors
import kotlinx.coroutines.delay

@Composable
fun BottomBar(state: GameState, modifier: Modifier = Modifier) {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(state.startedAtMillis, state.completed) {
        while (!state.completed) {
            now = SystemClock.elapsedRealtime()
            delay(CLOCK_REFRESH_MS)
        }
    }
    val elapsed = state.result?.timeMs ?: (now - state.startedAtMillis)
    val (label, color) = when {
        state.depleted -> R.string.light_depleted to UmbraColors.Magenta
        state.uvActive -> R.string.light_uv to UmbraColors.Violet
        else -> R.string.light_normal to UmbraColors.Amber
    }
    val barColor = when {
        state.depleted || state.battery < GardenRules.BATTERY_LOW_LEVEL -> UmbraColors.Magenta
        state.uvActive -> UmbraColors.Violet
        else -> UmbraColors.Amber
    }

    Column(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BasicText(
            text = stringResource(R.string.level_label, state.level + 1, formatElapsed(elapsed)),
            style = TextStyle(color = UmbraColors.Slate, fontSize = 12.sp, letterSpacing = 1.sp),
        )
        Canvas(
            Modifier
                .width(160.dp)
                .height(6.dp),
        ) {
            val corner = CornerRadius(size.height / 2, size.height / 2)
            drawRoundRect(UmbraColors.Panel, cornerRadius = corner)
            drawRoundRect(barColor, size = Size(size.width * state.battery, size.height), cornerRadius = corner)
        }
        BasicText(
            text = stringResource(label),
            style = TextStyle(color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp),
        )
    }
}

private const val CLOCK_REFRESH_MS = 250L
