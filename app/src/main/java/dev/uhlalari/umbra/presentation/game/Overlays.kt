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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uhlalari.umbra.R
import dev.uhlalari.umbra.domain.Records
import dev.uhlalari.umbra.presentation.UmbraColors

@Composable
fun ReadyOverlay(records: Records, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            text = stringResource(R.string.ready_title),
            style = TextStyle(color = UmbraColors.Cyan, fontSize = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = 8.sp),
        )
        BasicText(
            text = stringResource(R.string.ready_subtitle),
            style = TextStyle(color = UmbraColors.CrawlerViolet, fontSize = 16.sp, fontWeight = FontWeight.Bold),
        )
        listOf(R.string.ready_start, R.string.ready_cut, R.string.ready_cage, R.string.ready_shield, R.string.ready_uv, R.string.ready_overload)
            .forEach { line ->
                BasicText(
                    text = stringResource(line),
                    style = TextStyle(color = UmbraColors.Slate, fontSize = 13.sp, textAlign = TextAlign.Center),
                )
            }
        if (records.bestSurvivalMs > 0L) {
            BasicText(
                text = stringResource(
                    R.string.records_line,
                    formatElapsed(records.bestSurvivalMs),
                    records.bestWave,
                    records.bestCageCombo,
                ),
                style = TextStyle(color = UmbraColors.Amber, fontSize = 12.sp, textAlign = TextAlign.Center),
            )
        }
    }
}

@Composable
fun GameOverOverlay(result: RunResult, records: Records, onRestart: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(UmbraColors.Scrim),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            text = stringResource(R.string.over_title),
            style = TextStyle(color = UmbraColors.Magenta, fontSize = 24.sp, fontWeight = FontWeight.Bold),
        )
        BasicText(
            text = stringResource(R.string.over_time, formatElapsed(result.survivalMs)),
            style = TextStyle(color = UmbraColors.Cyan, fontSize = 20.sp, fontWeight = FontWeight.Bold),
        )
        BasicText(
            text = stringResource(R.string.over_stats, result.wave, result.kills, result.cageCombo),
            style = TextStyle(color = UmbraColors.Slate, fontSize = 14.sp),
        )
        BasicText(
            text = if (result.newRecord) {
                stringResource(R.string.over_new_record)
            } else {
                stringResource(
                    R.string.records_line,
                    formatElapsed(records.bestSurvivalMs),
                    records.bestWave,
                    records.bestCageCombo,
                )
            },
            style = TextStyle(color = UmbraColors.Amber, fontSize = 14.sp),
        )
        BasicText(
            text = stringResource(R.string.over_restart),
            style = TextStyle(color = UmbraColors.Amber, fontSize = 16.sp, fontWeight = FontWeight.Bold),
            modifier = Modifier
                .padding(top = 12.dp)
                .border(1.dp, UmbraColors.Amber, shape)
                .clickable(role = Role.Button, onClick = onRestart)
                .padding(horizontal = 24.dp, vertical = 12.dp),
        )
    }
}
