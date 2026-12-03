package dev.uhlalari.umbra.presentation.game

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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.uhlalari.umbra.R
import dev.uhlalari.umbra.core.audio.AmbientMusic
import dev.uhlalari.umbra.core.audio.SoundEngine
import dev.uhlalari.umbra.core.hardware.Haptics
import dev.uhlalari.umbra.core.hardware.StylusPoseTracker
import dev.uhlalari.umbra.domain.AbyssRules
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
    LifecycleStartEffect(viewModel) {
        viewModel.onIntent(GameIntent.Resume)
        onStopOrDispose { viewModel.onIntent(GameIntent.Pause) }
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event -> playFeedback(event, haptics, sound, muted) }
    }
    HeartbeatEffect(
        active = state.playing,
        threat = state.threat,
        muted = state.muted,
        haptics = haptics,
        sound = sound,
    )
    DragEffect(active = state.playing && state.drawing, haptics = haptics)
    GameContent(state = state, pose = pose, onIntent = viewModel::onIntent)
}

@Composable
private fun GameContent(state: GameState, pose: StylusPoseTracker, onIntent: (GameIntent) -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(UmbraColors.Void),
    ) {
        GardenBackdrop(state, Modifier.fillMaxSize())
        AbyssCanvas(state, Modifier.fillMaxSize())
        Box(
            Modifier
                .fillMaxSize()
                .onSizeChanged { onIntent(GameIntent.ViewportChanged(it.width.toFloat(), it.height.toFloat())) }
                .stylusInput(pose, onIntent),
        )
        if (state.phase == Phase.READY) {
            ReadyOverlay(
                state.records,
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 72.dp),
            )
        }
        if (state.paused && state.phase == Phase.PLAYING) {
            BasicText(
                text = stringResource(R.string.paused),
                style = TextStyle(color = UmbraColors.Slate, fontSize = 18.sp, fontWeight = FontWeight.Bold),
                modifier = Modifier.align(Alignment.Center),
            )
        }
        Hud(state, onToggleSound = { onIntent(GameIntent.ToggleSound) }, modifier = Modifier.align(Alignment.TopCenter))
        state.result?.takeIf { state.phase == Phase.OVER }?.let { result ->
            GameOverOverlay(result = result, records = state.records, onRestart = { onIntent(GameIntent.Restart) })
        }
    }
}

@Composable
private fun HeartbeatEffect(
    active: Boolean,
    threat: Float,
    muted: Boolean,
    haptics: Haptics,
    sound: SoundEngine,
) {
    val currentThreat by rememberUpdatedState(threat)
    val currentMuted by rememberUpdatedState(muted)
    LaunchedEffect(active) {
        while (active) {
            val level = currentThreat
            if (level > AbyssRules.HEARTBEAT_THRESHOLD) {
                haptics.heartbeat(level)
                if (!currentMuted) sound.radarPing()
                delay(AbyssRules.heartbeatIntervalMs(level))
            } else {
                delay(IDLE_HEARTBEAT_MS)
            }
        }
    }
}

@Composable
private fun DragEffect(active: Boolean, haptics: Haptics) {
    LaunchedEffect(active) {
        while (active) {
            haptics.drag()
            delay(DRAG_PULSE_INTERVAL_MS)
        }
    }
}

private fun playFeedback(event: GameEvent, haptics: Haptics, sound: SoundEngine, muted: Boolean) {
    when (event) {
        GameEvent.CoreHit -> haptics.warning()
        GameEvent.Cut -> haptics.cut()
        GameEvent.Overload -> haptics.explosion()
        GameEvent.Reflected -> haptics.tick()
        GameEvent.UvToggled -> haptics.tick()
        is GameEvent.CageClosed -> haptics.cage()
        is GameEvent.GameOver -> haptics.explosion()
        is GameEvent.WaveStarted -> haptics.tick()
    }
    if (muted) return
    when (event) {
        GameEvent.CoreHit -> sound.coreHit()
        GameEvent.Cut -> sound.cut()
        GameEvent.Overload -> sound.explosion()
        GameEvent.Reflected -> sound.reflect()
        GameEvent.UvToggled -> sound.uvToggle()
        is GameEvent.CageClosed -> {
            sound.cage()
            if (event.kills > 0) sound.explosion()
        }
        is GameEvent.GameOver -> sound.gameOver()
        is GameEvent.WaveStarted -> sound.waveStarted()
    }
}

private const val IDLE_HEARTBEAT_MS = 200L
private const val DRAG_PULSE_INTERVAL_MS = 60L
