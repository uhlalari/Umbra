package dev.uhlalari.umbra.presentation.game

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.uhlalari.umbra.R
import dev.uhlalari.umbra.core.audio.SoundEngine
import dev.uhlalari.umbra.core.hardware.Haptics
import dev.uhlalari.umbra.domain.GardenRules
import dev.uhlalari.umbra.presentation.UmbraColors
import kotlinx.coroutines.delay

@Composable
fun GameScreen(viewModel: GameViewModel, haptics: Haptics, sound: SoundEngine) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val muted by rememberUpdatedState(state.muted)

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
    GameContent(state = state, onIntent = viewModel::onIntent)
}

@Composable
private fun GameContent(state: GameState, onIntent: (GameIntent) -> Unit) {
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
                .stylusInput(onIntent),
        )
        if (state.stylus == null && !state.completed) {
            BasicText(
                text = stringResource(R.string.hint_approach),
                style = TextStyle(color = UmbraColors.Slate, fontSize = 14.sp),
                modifier = Modifier.align(Alignment.Center),
            )
        }
        Hud(state, onToggleSound = { onIntent(GameIntent.ToggleSound) }, modifier = Modifier.align(Alignment.TopCenter))
        LightIndicator(state, Modifier.align(Alignment.BottomCenter))
        if (state.completed) {
            VictoryOverlay(onRestart = { onIntent(GameIntent.Restart) })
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
        GameEvent.ChestLocked, GameEvent.LightDrained -> haptics.warning()
        GameEvent.FocusChanged, GameEvent.GnomeFled -> haptics.tick()
        GameEvent.Victory -> haptics.collected()
        GameEvent.UvToggled -> Unit
    }
    if (muted) return
    when (event) {
        GameEvent.ArtifactCollected -> sound.collected()
        GameEvent.ChestLocked -> sound.locked()
        GameEvent.FocusChanged -> Unit
        GameEvent.GnomeFled -> sound.gnomeScared()
        GameEvent.LightDrained -> sound.drained()
        GameEvent.UvToggled -> sound.uvToggle()
        GameEvent.Victory -> sound.victory()
    }
}

private const val IDLE_HEARTBEAT_MS = 200L
