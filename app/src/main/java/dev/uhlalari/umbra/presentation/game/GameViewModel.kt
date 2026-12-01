package dev.uhlalari.umbra.presentation.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.uhlalari.umbra.domain.CollectResult
import dev.uhlalari.umbra.domain.GardenLevel
import dev.uhlalari.umbra.domain.GardenRules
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

class GameViewModel(
    private val store: ProgressStore,
    private val ioDispatcher: CoroutineDispatcher,
    private val clock: () -> Long,
) : ViewModel() {

    private val _state = MutableStateFlow(GameState(startedAtMillis = clock()))
    val state: StateFlow<GameState> = _state.asStateFlow()

    private val _events = Channel<GameEvent>(Channel.BUFFERED)
    val events: Flow<GameEvent> = _events.receiveAsFlow()

    private var lastHoverUptime: Long? = null
    private var lastHoverPoint: Point? = null
    private var lastHoverUv = false
    private var uvUsed = false
    private var batteryJob: Job? = null

    init {
        viewModelScope.launch {
            val saved = withContext(ioDispatcher) { store.load() }
            val level = saved.level.coerceIn(0, GardenLevel.count - 1)
            _state.update { current ->
                val sameLevel = current.level == level
                val pending = if (sameLevel) current.artifacts.filter { it.collected }.map { it.kind } else emptyList()
                current.copy(
                    level = level,
                    artifacts = GardenLevel.artifacts(level, saved.collected + pending),
                    muted = saved.muted,
                    bestTimes = saved.bestTimes,
                )
            }
        }
    }

    fun onIntent(intent: GameIntent) {
        when (intent) {
            GameIntent.NextLevel -> nextLevel()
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
        if (intent.uvPressed) uvUsed = true

        val focused = if (current.depleted) {
            null
        } else {
            GardenRules.focusedArtifact(current.artifacts, stylus, viewport, intent.uvPressed)
        }
        _state.update {
            it.copy(
                stylus = stylus,
                uvActive = intent.uvPressed,
                tilt = intent.tilt,
                orientation = intent.orientation,
                focused = focused,
                gnomeProximity = GardenRules.gnomeProximity(it.artifacts, stylus, viewport),
                uvHintVisible = !uvUsed && !it.depleted && GardenRules.hiddenUvNearby(it.artifacts, stylus, viewport),
            )
        }
        ensureBatteryTicker()
        if (current.depleted) return
        if (intent.uvPressed != current.uvActive) send(GameEvent.UvToggled)
        if (focused != null && focused != current.focused) send(GameEvent.FocusChanged)
    }

    private fun onStylusExit() {
        _state.update {
            it.copy(
                stylus = null,
                uvActive = false,
                uvHintVisible = false,
                tilt = 0f,
                orientation = 0f,
                focused = null,
                gnomeProximity = 0f,
            )
        }
        ensureBatteryTicker()
    }

    private fun ensureBatteryTicker() {
        if (batteryJob?.isActive == true) return
        batteryJob = viewModelScope.launch {
            do {
                delay(GardenRules.BATTERY_TICK_MS)
            } while (tickBattery())
        }
    }

    private fun tickBattery(): Boolean {
        val state = _state.value
        if (state.completed) return false
        return when {
            state.lightOn -> {
                val energy = GardenRules.drainBattery(
                    energy = state.battery,
                    drainPerSecond = GardenLevel.batteryDrainPerSecond(state.level),
                    uvActive = state.uvActive,
                    elapsedMs = GardenRules.BATTERY_TICK_MS,
                )
                _state.update { it.copy(battery = energy) }
                if (energy <= 0f) deplete()
                energy > 0f
            }
            state.stylus == null -> {
                val energy = GardenRules.rechargeBattery(state.battery, GardenRules.BATTERY_TICK_MS)
                val recovered = state.depleted && energy >= GardenRules.BATTERY_RESUME_LEVEL
                _state.update { it.copy(battery = energy, depleted = it.depleted && !recovered) }
                if (recovered) send(GameEvent.BatteryRecovered)
                energy < 1f
            }
            else -> false
        }
    }

    private fun deplete() {
        _state.update { it.copy(battery = 0f, depleted = true, focused = null) }
        send(GameEvent.BatteryDepleted)
    }

    private fun onStylusTap(intent: GameIntent.StylusTap) {
        val current = _state.value
        val viewport = current.viewport ?: return
        if (current.completed || current.depleted) return
        val tap = Point(intent.x, intent.y)
        if (!isBackedByHover(tap, intent.uptimeMillis, viewport)) return
        val target = GardenRules.focusedArtifact(current.artifacts, tap, viewport, lastHoverUv) ?: return

        when (val result = GardenRules.collect(current.artifacts, target)) {
            is CollectResult.Collected -> {
                _state.update {
                    it.copy(
                        artifacts = result.artifacts,
                        focused = null,
                        gnomeProximity = GardenRules.gnomeProximity(result.artifacts, tap, viewport),
                    )
                }
                send(GameEvent.ArtifactCollected)
                persist()
            }
            is CollectResult.LevelCleared -> win(result)
        }
    }

    private fun win(result: CollectResult.LevelCleared) {
        cancelTimers()
        val current = _state.value
        val time = (clock() - current.startedAtMillis).coerceAtLeast(1L)
        val previousBest = current.bestTimes[current.level]
        val best = previousBest?.coerceAtMost(time) ?: time
        val bestTimes = current.bestTimes + (current.level to best)
        _state.update {
            it.copy(
                artifacts = result.artifacts,
                bestTimes = bestTimes,
                focused = null,
                uvHintVisible = false,
                result = LevelResult(timeMs = time, bestMs = best, newRecord = previousBest == null || time < previousBest),
            )
        }
        send(GameEvent.Victory)
        persist()
    }

    private fun isBackedByHover(tap: Point, uptimeMillis: Long, viewport: Viewport): Boolean {
        val hoverTime = lastHoverUptime ?: return false
        val hoverPoint = lastHoverPoint ?: return false
        val elapsed = uptimeMillis - hoverTime
        return elapsed in 0..GardenRules.HOVER_WINDOW_MS &&
            hoverPoint.distanceTo(tap) <= GardenRules.REACH * viewport.unit
    }

    private fun toggleSound() {
        _state.update { it.copy(muted = !it.muted) }
        persist()
    }

    private fun nextLevel() {
        cancelTimers()
        lastHoverUptime = null
        lastHoverPoint = null
        lastHoverUv = false
        _state.update {
            val level = if (it.completed) GardenLevel.next(it.level) else it.level
            GameState(
                artifacts = GardenLevel.artifacts(level),
                bestTimes = it.bestTimes,
                level = level,
                muted = it.muted,
                startedAtMillis = clock(),
                viewport = it.viewport,
            )
        }
        persist()
    }

    private fun cancelTimers() {
        batteryJob?.cancel()
    }

    private fun persist() {
        val progress = currentProgress()
        viewModelScope.launch(ioDispatcher) {
            runCatching { store.save(progress) }
        }
    }

    private fun currentProgress(): Progress {
        val state = _state.value
        return if (state.completed) {
            Progress(muted = state.muted, level = GardenLevel.next(state.level), bestTimes = state.bestTimes)
        } else {
            Progress(
                collected = state.artifacts.filter { it.collected }.map { it.kind }.toSet(),
                muted = state.muted,
                level = state.level,
                bestTimes = state.bestTimes,
            )
        }
    }

    private fun send(event: GameEvent) {
        _events.trySend(event)
    }
}
