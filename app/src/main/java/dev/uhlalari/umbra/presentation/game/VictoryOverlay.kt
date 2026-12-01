package dev.uhlalari.umbra.presentation.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uhlalari.umbra.R
import dev.uhlalari.umbra.presentation.UmbraColors

@Composable
fun VictoryOverlay(
    result: LevelResult,
    level: Int,
    isLastLevel: Boolean,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(UmbraColors.Scrim),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            text = stringResource(R.string.victory_title),
            style = TextStyle(color = UmbraColors.Amber, fontSize = 24.sp, fontWeight = FontWeight.Bold),
        )
        BasicText(
            text = stringResource(R.string.victory_subtitle, level + 1),
            style = TextStyle(color = UmbraColors.Slate, fontSize = 14.sp),
        )
        BasicText(
            text = stringResource(R.string.victory_time, formatElapsed(result.timeMs)),
            style = TextStyle(color = UmbraColors.Cyan, fontSize = 18.sp, fontWeight = FontWeight.Bold),
        )
        BasicText(
            text = if (result.newRecord) {
                stringResource(R.string.victory_new_record)
            } else {
                stringResource(R.string.victory_best, formatElapsed(result.bestMs))
            },
            style = TextStyle(
                color = if (result.newRecord) UmbraColors.Amber else UmbraColors.Slate,
                fontSize = 14.sp,
            ),
        )
        BasicText(
            text = stringResource(if (isLastLevel) R.string.victory_restart else R.string.victory_next),
            style = TextStyle(color = UmbraColors.Amber, fontSize = 16.sp, fontWeight = FontWeight.Bold),
            modifier = Modifier
                .padding(top = 12.dp)
                .border(1.dp, UmbraColors.Amber, shape)
                .clickable(role = Role.Button, onClick = onNext)
                .padding(horizontal = 24.dp, vertical = 12.dp),
        )
    }
}
