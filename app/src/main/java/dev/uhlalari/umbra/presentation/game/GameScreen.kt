package dev.uhlalari.umbra.presentation.game

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.uhlalari.umbra.R
import dev.uhlalari.umbra.core.audio.AmbientMusic
import dev.uhlalari.umbra.core.audio.SoundEngine
import dev.uhlalari.umbra.core.hardware.Haptics
import dev.uhlalari.umbra.core.hardware.StylusPoseTracker
import dev.uhlalari.umbra.domain.GardenRules
import dev.uhlalari.umbra.presentation.UmbraColors
import kotlinx.coroutines.delay

@Composable
fun GameScreen(
    viewModel: GameViewModel,
    haptics: Haptics,
    sound: SoundEngine,
    music: AmbientMusic,
    pose: StylusPoseTracker,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val muted by rememberUpdatedState(state.muted)

    LifecycleStartEffect(state.muted, music) {
        if (state.muted) music.pause() else music.play()
        onStopOrDispose { music.pause() }
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event -> playFeedback(event, haptics, sound, muted) }
    }
    HeartbeatEffect(
        active = state.stylus != null && !state.completed,
        proximity = state.gnomeProximity,
        muted = state.muted,
        haptics = haptics,
        sound = sound,
    )
    GameContent(state = state, pose = pose, onIntent = viewModel::onIntent)
}

@Composable
private fun GameContent(state: GameState, pose: StylusPoseTracker, onIntent: (GameIntent) -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(UmbraColors.Void),
    ) {
        Image(
            painter = painterResource(R.drawable.bg_garden),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        GardenLayer(state, Modifier.fillMaxSize())
        DarknessLayer(state, Modifier.fillMaxSize())
        Box(
            Modifier
                .fillMaxSize()
                .onSizeChanged { onIntent(GameIntent.ViewportChanged(it.width.toFloat(), it.height.toFloat())) }
                .stylusInput(pose, onIntent),
        )
        if (state.stylus == null && !state.completed) {
            BasicText(
                text = if (state.artifacts.none { it.collected }) {
                    stringResource(R.string.hint_objective) + "\n" + stringResource(R.string.hint_approach)
                } else {
                    stringResource(R.string.hint_approach)
                },
                style = TextStyle(color = UmbraColors.Slate, fontSize = 14.sp, textAlign = TextAlign.Center),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp),
            )
        }
        if (state.uvHintVisible) {
            BasicText(
                text = stringResource(R.string.hint_uv),
                style = TextStyle(color = UmbraColors.Violet, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 96.dp),
            )
        }
        Hud(state, onToggleSound = { onIntent(GameIntent.ToggleSound) }, modifier = Modifier.align(Alignment.TopCenter))
        BottomBar(state, Modifier.align(Alignment.BottomCenter))
        state.result?.let { result ->
            VictoryOverlay(
                result = result,
                level = state.level,
                isLastLevel = state.isLastLevel,
                onNext = { onIntent(GameIntent.NextLevel) },
            )
        }
    }
}

@Composable
private fun HeartbeatEffect(
    active: Boolean,
    proximity: Float,
    muted: Boolean,
    haptics: Haptics,
    sound: SoundEngine,
) {
    val currentProximity by rememberUpdatedState(proximity)
    val currentMuted by rememberUpdatedState(muted)
    LaunchedEffect(active) {
        while (active) {
            val level = currentProximity
            if (level > GardenRules.HEARTBEAT_THRESHOLD) {
                haptics.heartbeat(level)
                if (!currentMuted) sound.radarPing()
                delay(GardenRules.heartbeatIntervalMs(level))
            } else {
                delay(IDLE_HEARTBEAT_MS)
            }
        }
    }
}

private fun playFeedback(event: GameEvent, haptics: Haptics, sound: SoundEngine, muted: Boolean) {
    when (event) {
        GameEvent.ArtifactCollected -> haptics.collected()
        GameEvent.BatteryDepleted -> haptics.warning()
        GameEvent.BatteryRecovered -> haptics.tick()
        GameEvent.FocusChanged -> haptics.tick()
        GameEvent.Victory -> haptics.collected()
        GameEvent.UvToggled -> Unit
    }
    if (muted) return
    when (event) {
        GameEvent.ArtifactCollected -> sound.collected()
        GameEvent.BatteryDepleted -> sound.drained()
        GameEvent.BatteryRecovered -> sound.recovered()
        GameEvent.FocusChanged -> Unit
        GameEvent.UvToggled -> sound.uvToggle()
        GameEvent.Victory -> sound.victory()
    }
}

private const val IDLE_HEARTBEAT_MS = 200L
