package dev.uhlalari.umbra.presentation.game

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uhlalari.umbra.R
import dev.uhlalari.umbra.presentation.UmbraColors

@Composable
fun LightIndicator(state: GameState, modifier: Modifier = Modifier) {
    val (text, color) = when {
        state.drained -> R.string.light_drained to UmbraColors.Magenta
        state.uvActive -> R.string.light_uv to UmbraColors.Violet
        else -> R.string.light_normal to UmbraColors.CyanMuted
    }
    BasicText(
        text = stringResource(text),
        style = TextStyle(color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp),
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 16.dp),
    )
}
