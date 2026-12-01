package dev.uhlalari.umbra.presentation.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.uhlalari.umbra.domain.ArtifactKind
import dev.uhlalari.umbra.domain.CollectResult
import dev.uhlalari.umbra.domain.GardenLevel
import dev.uhlalari.umbra.domain.GardenRules
import dev.uhlalari.umbra.domain.Gnome
import dev.uhlalari.umbra.domain.GnomeKind
import dev.uhlalari.umbra.domain.Point
import dev.uhlalari.umbra.domain.Progress
import dev.uhlalari.umbra.domain.ProgressStore
import dev.uhlalari.umbra.domain.Viewport
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

class GameViewModel(
    private val store: ProgressStore,
    private val random: Random,
    private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val _state = MutableStateFlow(GameState())
    val state: StateFlow<GameState> = _state.asStateFlow()

    private val _events = Channel<GameEvent>(Channel.BUFFERED)
    val events: Flow<GameEvent> = _events.receiveAsFlow()

    private var lastHoverUptime: Long? = null
    private var lastHoverPoint: Point? = null
    private var lastHoverUv = false
    private var cyberLitJob: Job? = null
    private var drainJob: Job? = null
    private var keyHintJob: Job? = null

    init {
        viewModelScope.launch {
            val saved = withContext(ioDispatcher) { store.load() }
            _state.update { current ->
                val collected = saved.collected + current.artifacts.filter { it.collected }.map { it.kind }
                current.copy(artifacts = GardenLevel.artifacts(collected), muted = saved.muted)
            }
        }
    }

    fun onIntent(intent: GameIntent) {
        when (intent) {
            GameIntent.Restart -> restart()
            GameIntent.StylusExit -> onStylusExit()
            GameIntent.ToggleSound -> toggleSound()
            is GameIntent.StylusHover -> onStylusHover(intent)
            is GameIntent.StylusTap -> onStylusTap(intent)
            is GameIntent.ViewportChanged -> _state.update {
                it.copy(viewport = Viewport(intent.width, intent.height))
            }
        }
    }

    private fun onStylusHover(intent: GameIntent.StylusHover) {
        val current = _state.value
        val viewport = current.viewport ?: return
        if (current.completed) return
        val stylus = Point(intent.x, intent.y)
        lastHoverUptime = intent.uptimeMillis
        lastHoverPoint = stylus
        lastHoverUv = intent.uvPressed

        val focused = GardenRules.focusedArtifact(current.artifacts, stylus, viewport, intent.uvPressed)
        _state.update {
            it.copy(
                stylus = stylus,
                uvActive = intent.uvPressed,
                focused = focused,
                gnomeProximity = GardenRules.gnomeProximity(it.gnomes, stylus, viewport),
            )
        }
        if (intent.uvPressed != current.uvActive) send(GameEvent.UvToggled)
        if (focused != null && focused != current.focused) send(GameEvent.FocusChanged)
        reactToLight(stylus, viewport, intent.uvPressed)
    }

    private fun reactToLight(stylus: Point, viewport: Viewport, uvActive: Boolean) {
        val lit = GardenRules.litGnome(_state.value.gnomes, stylus, viewport)
        when {
            lit == null -> cyberLitJob?.cancel()
            lit.kind == GnomeKind.WISE || uvActive -> flee(lit, viewport)
            cyberLitJob?.isActive != true && !_state.value.drained -> cyberLitJob = viewModelScope.launch {
                delay(GardenRules.CYBER_DRAIN_DELAY_MS)
                drainLight(lit, viewport)
            }
        }
    }

    private fun flee(gnome: Gnome, viewport: Viewport) {
        if (gnome.kind == GnomeKind.CYBER) cyberLitJob?.cancel()
        val stylus = _state.value.stylus
        val avoid = stylus?.let(viewport::toNormalized) ?: gnome.position
        val destination = GardenRules.fleeSpot(random, avoid)
        _state.update { state ->
            val gnomes = state.gnomes.map { if (it.kind == gnome.kind) it.copy(position = destination) else it }
            state.copy(
                gnomes = gnomes,
                gnomeProximity = stylus?.let { GardenRules.gnomeProximity(gnomes, it, viewport) } ?: 0f,
            )
        }
        send(GameEvent.GnomeFled)
    }

    private fun drainLight(gnome: Gnome, viewport: Viewport) {
        _state.update { it.copy(drained = true) }
        send(GameEvent.LightDrained)
        flee(gnome, viewport)
        drainJob?.cancel()
        drainJob = viewModelScope.launch {
            delay(GardenRules.DRAIN_DURATION_MS)
            _state.update { it.copy(drained = false) }
        }
    }

    private fun onStylusExit() {
        cyberLitJob?.cancel()
        _state.update { it.copy(stylus = null, uvActive = false, focused = null, gnomeProximity = 0f) }
    }

    private fun onStylusTap(intent: GameIntent.StylusTap) {
        val current = _state.value
        val viewport = current.viewport ?: return
        if (current.completed) return
        val tap = Point(intent.x, intent.y)
        if (!isBackedByHover(tap, intent.uptimeMillis, viewport)) return
        val target = GardenRules.focusedArtifact(current.artifacts, tap, viewport, lastHoverUv) ?: return

        when (val result = GardenRules.collect(current.artifacts, target)) {
            CollectResult.ChestLocked -> send(GameEvent.ChestLocked)
            is CollectResult.Collected -> {
                _state.update { it.copy(artifacts = result.artifacts, focused = null) }
                send(GameEvent.ArtifactCollected)
                if (target == ArtifactKind.SCROLL) showKeyHint()
                persist()
            }
            is CollectResult.ChestOpened -> {
                cancelTimers()
                _state.update {
                    it.copy(artifacts = result.artifacts, completed = true, focused = null, keyHintVisible = false)
                }
                send(GameEvent.Victory)
                persist(clearCollected = true)
            }
        }
    }

    private fun isBackedByHover(tap: Point, uptimeMillis: Long, viewport: Viewport): Boolean {
        val hoverTime = lastHoverUptime ?: return false
        val hoverPoint = lastHoverPoint ?: return false
        val elapsed = uptimeMillis - hoverTime
        return elapsed in 0..GardenRules.HOVER_WINDOW_MS &&
            hoverPoint.distanceTo(tap) <= GardenRules.REACH * viewport.unit
    }

    private fun showKeyHint() {
        keyHintJob?.cancel()
        _state.update { it.copy(keyHintVisible = true) }
        keyHintJob = viewModelScope.launch {
            delay(GardenRules.KEY_HINT_MS)
            _state.update { it.copy(keyHintVisible = false) }
        }
    }

    private fun toggleSound() {
        _state.update { it.copy(muted = !it.muted) }
        persist()
    }

    private fun restart() {
        cancelTimers()
        lastHoverUptime = null
        lastHoverPoint = null
        lastHoverUv = false
        _state.update { GameState(viewport = it.viewport, muted = it.muted) }
        persist()
    }

    private fun cancelTimers() {
        cyberLitJob?.cancel()
        drainJob?.cancel()
        keyHintJob?.cancel()
    }

    private fun persist(clearCollected: Boolean = false) {
        val state = _state.value
        val collected = if (clearCollected) {
            emptySet()
        } else {
            state.artifacts.filter { it.collected }.map { it.kind }.toSet()
        }
        val progress = Progress(collected = collected, muted = state.muted)
        viewModelScope.launch(ioDispatcher) {
            runCatching { store.save(progress) }
        }
    }

    private fun send(event: GameEvent) {
        _events.trySend(event)
    }
}
