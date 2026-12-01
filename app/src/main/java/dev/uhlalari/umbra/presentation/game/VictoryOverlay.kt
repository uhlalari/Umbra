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
fun VictoryOverlay(onRestart: () -> Unit, modifier: Modifier = Modifier) {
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
            style = TextStyle(color = UmbraColors.Cyan, fontSize = 24.sp, fontWeight = FontWeight.Bold),
        )
        BasicText(
            text = stringResource(R.string.victory_subtitle),
            style = TextStyle(color = UmbraColors.Slate, fontSize = 14.sp),
        )
        BasicText(
            text = stringResource(R.string.victory_restart),
            style = TextStyle(color = UmbraColors.Cyan, fontSize = 16.sp, fontWeight = FontWeight.Bold),
            modifier = Modifier
                .padding(top = 12.dp)
                .border(1.dp, UmbraColors.Cyan, shape)
                .clickable(role = Role.Button, onClick = onRestart)
                .padding(horizontal = 24.dp, vertical = 12.dp),
        )
    }
}
