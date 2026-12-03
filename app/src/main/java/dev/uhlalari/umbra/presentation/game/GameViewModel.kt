package dev.uhlalari.umbra.presentation.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.uhlalari.umbra.domain.AbyssEvent
import dev.uhlalari.umbra.domain.AbyssRules
import dev.uhlalari.umbra.domain.AbyssWorld
import dev.uhlalari.umbra.domain.Point
import dev.uhlalari.umbra.domain.Records
import dev.uhlalari.umbra.domain.RecordsStore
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
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class GameViewModel(
    private val store: RecordsStore,
    private val ioDispatcher: CoroutineDispatcher,
    private val random: Random = Random.Default,
) : ViewModel() {

    private val _state = MutableStateFlow(GameState())
    val state: StateFlow<GameState> = _state.asStateFlow()

    private val _events = Channel<GameEvent>(Channel.BUFFERED)
    val events: Flow<GameEvent> = _events.receiveAsFlow()

    private var lastHoverUptime: Long? = null
    private var lastHoverPx: Point? = null
    private var sideButtonDown = false
    private var lastSidePressUptime: Long? = null
    private var loop: Job? = null

    init {
        viewModelScope.launch {
            val saved = withContext(ioDispatcher) { store.load() }
            _state.update { it.copy(records = saved) }
        }
    }

    fun onIntent(intent: GameIntent) {
        when (intent) {
            GameIntent.Pause -> pause()
            GameIntent.Restart -> restart()
            GameIntent.Resume -> resume()
            GameIntent.StylusExit -> onStylusExit()
            GameIntent.StylusUp -> onStylusUp()
            GameIntent.ToggleSound -> toggleSound()
            is GameIntent.StylusDown -> onStylusDown(intent)
            is GameIntent.StylusDrag -> onStylusDrag(intent)
            is GameIntent.StylusHover -> onStylusHover(intent)
            is GameIntent.ViewportChanged -> onViewportChanged(intent)
        }
    }

    private fun onViewportChanged(intent: GameIntent.ViewportChanged) {
        if (intent.width <= 0f || intent.height <= 0f) return
        val viewport = Viewport(intent.width, intent.height)
        _state.update { current ->
            val world = current.world
            val fresh = world == null || (current.phase == Phase.READY && world.arena != viewport.arena())
            current.copy(
                viewport = viewport,
                world = if (fresh) AbyssRules.newWorld(viewport.arena()) else world,
            )
        }
    }

    private fun onStylusHover(intent: GameIntent.StylusHover) {
        val current = _state.value
        val viewport = current.viewport ?: return
        val world = current.world ?: return
        val px = Point(intent.x, intent.y)
        lastHoverUptime = intent.uptimeMillis
        lastHoverPx = px
        val hover = viewport.toWorld(px)
        val tiltX = sin(intent.orientation) * intent.tilt
        val tiltY = -cos(intent.orientation) * intent.tilt
        val shield = AbyssRules.shieldAngle(world.core.center, hover, tiltX, tiltY)
        _state.update {
            it.copy(
                hover = hover,
                pen = hover,
                shieldAngle = if (it.phase == Phase.PLAYING) shield else null,
                world = it.world?.let { w -> if (w.drawing) AbyssRules.endStroke(w) else w },
            )
        }
        handleSideButton(intent.sideButton, intent.uptimeMillis)
    }

    private fun onStylusExit() {
        sideButtonDown = false
        _state.update {
            it.copy(
                hover = null,
                shieldAngle = null,
                pen = if (it.drawing) it.pen else null,
                world = it.world?.let { w -> AbyssRules.setUv(w, false) },
            )
        }
    }

    private fun onStylusDown(intent: GameIntent.StylusDown) {
        val current = _state.value
        val viewport = current.viewport ?: return
        val world = current.world ?: return
        if (current.phase == Phase.OVER || current.paused) return
        if (!isBackedByHover(Point(intent.x, intent.y), intent.uptimeMillis, viewport)) return
        val point = viewport.toWorld(Point(intent.x, intent.y))
        sideButtonDown = intent.sideButton
        _state.update {
            it.copy(
                phase = Phase.PLAYING,
                world = AbyssRules.setUv(AbyssRules.beginStroke(world, point), intent.sideButton),
                pen = point,
                hover = null,
                shieldAngle = null,
            )
        }
        startLoop()
    }

    private fun onStylusDrag(intent: GameIntent.StylusDrag) {
        val current = _state.value
        val viewport = current.viewport ?: return
        val world = current.world ?: return
        if (!current.playing || !world.drawing) return
        val point = viewport.toWorld(Point(intent.x, intent.y))
        val outcome = AbyssRules.extendStroke(world, point)
        _state.update { it.copy(world = outcome.world, pen = point) }
        dispatch(outcome.events)
        handleSideButton(intent.sideButton, intent.uptimeMillis)
    }

    private fun onStylusUp() {
        _state.update { it.copy(world = it.world?.let(AbyssRules::endStroke)) }
    }

    private fun handleSideButton(pressed: Boolean, uptimeMillis: Long) {
        val pressedNow = pressed && !sideButtonDown
        val changed = pressed != sideButtonDown
        sideButtonDown = pressed
        if (changed) {
            _state.update { it.copy(world = it.world?.let { w -> AbyssRules.setUv(w, pressed) }) }
            send(GameEvent.UvToggled)
        }
        if (!pressedNow) return
        val previousPress = lastSidePressUptime
        lastSidePressUptime = uptimeMillis
        val doublePress = previousPress != null && uptimeMillis - previousPress in 0..DOUBLE_PRESS_MS
        if (!doublePress) return
        lastSidePressUptime = null
        val current = _state.value
        val world = current.world ?: return
        if (!current.playing) return
        val outcome = AbyssRules.overload(world)
        if (outcome.events.isEmpty()) return
        _state.update { it.copy(world = outcome.world) }
        dispatch(outcome.events)
    }

    private fun startLoop() {
        if (loop?.isActive == true || !_state.value.playing) return
        loop = viewModelScope.launch {
            while (_state.value.playing) {
                delay(AbyssRules.TICK_MS)
                step()
            }
        }
    }

    private fun step() {
        val current = _state.value
        val world = current.world ?: return
        if (!current.playing) return
        val outcome = AbyssRules.tick(world, AbyssRules.TICK_MS, current.shieldAngle, random)
        _state.update { it.copy(world = outcome.world, threat = AbyssRules.threat(outcome.world)) }
        dispatch(outcome.events)
        if (outcome.world.over) finish(outcome.world)
    }

    private fun finish(world: AbyssWorld) {
        val previous = _state.value.records
        val records = previous.merge(world.elapsedMs, world.bestCombo, world.wave.number)
        val result = RunResult(
            survivalMs = world.elapsedMs,
            wave = world.wave.number,
            cageCombo = world.bestCombo,
            kills = world.kills,
            newRecord = world.elapsedMs > previous.bestSurvivalMs,
        )
        _state.update {
            it.copy(phase = Phase.OVER, records = records, result = result, threat = 0f, shieldAngle = null)
        }
        send(GameEvent.GameOver(result.newRecord))
        persist(records)
    }

    private fun dispatch(events: List<AbyssEvent>) {
        events.mapNotNull { event ->
            when (event) {
                is AbyssEvent.CageClosed -> GameEvent.CageClosed(event.kills)
                is AbyssEvent.CoreHit -> GameEvent.CoreHit
                is AbyssEvent.Cut -> GameEvent.Cut
                is AbyssEvent.Overloaded -> GameEvent.Overload
                AbyssEvent.Reflected -> GameEvent.Reflected
                is AbyssEvent.WaveStarted -> GameEvent.WaveStarted(event.number)
                AbyssEvent.GameOver -> null
            }
        }.distinct().forEach(::send)
    }

    private fun isBackedByHover(tap: Point, uptimeMillis: Long, viewport: Viewport): Boolean {
        val hoverTime = lastHoverUptime ?: return false
        val hoverPoint = lastHoverPx ?: return false
        val elapsed = uptimeMillis - hoverTime
        return elapsed in 0..AbyssRules.HOVER_WINDOW_MS &&
            hoverPoint.distanceTo(tap) <= HOVER_REACH * viewport.unit
    }

    private fun pause() {
        loop?.cancel()
        sideButtonDown = false
        _state.update {
            it.copy(paused = true, world = it.world?.let { w -> AbyssRules.setUv(AbyssRules.endStroke(w), false) })
        }
    }

    private fun resume() {
        _state.update { it.copy(paused = false) }
        startLoop()
    }

    private fun restart() {
        loop?.cancel()
        lastHoverUptime = null
        lastHoverPx = null
        sideButtonDown = false
        lastSidePressUptime = null
        _state.update {
            GameState(
                records = it.records,
                viewport = it.viewport,
                paused = it.paused,
                world = it.viewport?.let { viewport -> AbyssRules.newWorld(viewport.arena()) },
            )
        }
    }

    private fun toggleSound() {
        _state.update { it.copy(records = it.records.copy(muted = !it.records.muted)) }
        persist(_state.value.records)
    }

    private fun persist(records: Records) {
        viewModelScope.launch(ioDispatcher) {
            runCatching { store.save(records) }
        }
    }

    private fun send(event: GameEvent) {
        _events.trySend(event)
    }

    private companion object {
        const val HOVER_REACH = 0.1f
        const val DOUBLE_PRESS_MS = 400L
    }
}
