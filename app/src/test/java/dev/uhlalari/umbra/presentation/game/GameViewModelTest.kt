package dev.uhlalari.umbra.presentation.game

import dev.uhlalari.umbra.domain.ArtifactKind
import dev.uhlalari.umbra.domain.GardenLevel
import dev.uhlalari.umbra.domain.GardenRules
import dev.uhlalari.umbra.domain.Point
import dev.uhlalari.umbra.domain.Progress
import dev.uhlalari.umbra.domain.ProgressStore
import dev.uhlalari.umbra.domain.Viewport
import dev.uhlalari.umbra.domain.Visibility
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val viewport = Viewport(1000f, 2000f)
    private val store = FakeStore()
    private var now = 10_000L

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(saved: Progress = Progress()): GameViewModel {
        store.saved = saved
        return GameViewModel(store, dispatcher, clock = { now }).also {
            it.onIntent(GameIntent.ViewportChanged(viewport.width, viewport.height))
            advanceUntilIdle()
        }
    }

    private fun TestScope.events(viewModel: GameViewModel): List<GameEvent> {
        val events = mutableListOf<GameEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.events.toList(events) }
        return events
    }

    private fun artifactPx(kind: ArtifactKind) =
        viewport.toPx(GardenLevel.artifacts().first { it.kind == kind }.position)


    private fun GameViewModel.hover(point: Point, uv: Boolean = false, time: Long = 1_000L) =
        onIntent(GameIntent.StylusHover(point.x, point.y, uv, time))

    private fun GameViewModel.tap(point: Point, time: Long = 1_100L) =
        onIntent(GameIntent.StylusTap(point.x, point.y, time))

    private fun GameViewModel.clearLevel() {
        state.value.artifacts.forEach { artifact ->
            val point = viewport.toPx(artifact.position)
            hover(point, uv = artifact.visibility == Visibility.UV)
            tap(point)
        }
    }

    private fun GameViewModel.collect(kind: ArtifactKind, uv: Boolean = false) {
        hover(artifactPx(kind), uv)
        tap(artifactPx(kind))
    }

    @Test
    fun `restores saved progress`() = runTest(dispatcher) {
        val viewModel = viewModel(Progress(setOf(ArtifactKind.HAT), muted = true))
        assertTrue(viewModel.state.value.isCollected(ArtifactKind.HAT))
        assertTrue(viewModel.state.value.muted)
    }

    @Test
    fun `hover focuses artifact`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val events = events(viewModel)
        viewModel.hover(artifactPx(ArtifactKind.HAT))
        assertEquals(ArtifactKind.HAT, viewModel.state.value.focused)
        assertEquals(listOf(GameEvent.FocusChanged), events)
    }

    @Test
    fun `hover without viewport is ignored`() = runTest(dispatcher) {
        val viewModel = GameViewModel(store, dispatcher, clock = { now })
        viewModel.hover(Point(10f, 10f))
        assertNull(viewModel.state.value.stylus)
    }

    @Test
    fun `tap needs recent hover`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.tap(artifactPx(ArtifactKind.HAT))
        assertFalse(viewModel.state.value.isCollected(ArtifactKind.HAT))

        viewModel.hover(artifactPx(ArtifactKind.HAT), time = 0L)
        viewModel.tap(artifactPx(ArtifactKind.HAT), time = GardenRules.HOVER_WINDOW_MS + 1)
        assertFalse(viewModel.state.value.isCollected(ArtifactKind.HAT))
    }

    @Test
    fun `tap far from hover point is ignored`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.hover(Point(0f, 0f))
        viewModel.tap(artifactPx(ArtifactKind.HAT))
        assertFalse(viewModel.state.value.isCollected(ArtifactKind.HAT))
    }

    @Test
    fun `tap after hover collects and persists`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val events = events(viewModel)
        viewModel.collect(ArtifactKind.HAT)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.isCollected(ArtifactKind.HAT))
        assertTrue(GameEvent.ArtifactCollected in events)
        assertEquals(setOf(ArtifactKind.HAT), store.saved.collected)
    }

    @Test
    fun `uv artifact needs side button`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val events = events(viewModel)
        viewModel.collect(ArtifactKind.MUSHROOM, uv = false)
        assertFalse(viewModel.state.value.isCollected(ArtifactKind.MUSHROOM))

        viewModel.collect(ArtifactKind.MUSHROOM, uv = true)
        assertTrue(viewModel.state.value.isCollected(ArtifactKind.MUSHROOM))
        assertTrue(GameEvent.UvToggled in events)
    }

    @Test
    fun `uv survives stylus exit before tap`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.hover(artifactPx(ArtifactKind.SCROLL), uv = true)
        viewModel.onIntent(GameIntent.StylusExit)
        viewModel.tap(artifactPx(ArtifactKind.SCROLL))
        assertTrue(viewModel.state.value.isCollected(ArtifactKind.SCROLL))
    }

    @Test
    fun `collecting everything wins`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val events = events(viewModel)
        viewModel.collect(ArtifactKind.KEY)
        assertFalse(viewModel.state.value.completed)
        viewModel.clearLevel()
        advanceUntilIdle()
        assertTrue(viewModel.state.value.completed)
        assertTrue(GameEvent.Victory in events)
        assertEquals(emptySet<ArtifactKind>(), store.saved.collected)
    }

    @Test
    fun `completed game ignores input`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.clearLevel()
        viewModel.onIntent(GameIntent.StylusExit)
        viewModel.hover(artifactPx(ArtifactKind.HAT))
        assertNull(viewModel.state.value.stylus)
    }

    @Test
    fun `uv hint shows until button is used`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.hover(artifactPx(ArtifactKind.MUSHROOM))
        assertTrue(viewModel.state.value.uvHintVisible)
        viewModel.hover(artifactPx(ArtifactKind.MUSHROOM), uv = true)
        assertFalse(viewModel.state.value.uvHintVisible)
        viewModel.hover(artifactPx(ArtifactKind.SCROLL))
        assertFalse(viewModel.state.value.uvHintVisible)
    }

    @Test
    fun `uv hint hides far from uv artifacts`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.hover(Point(10f, 10f))
        assertFalse(viewModel.state.value.uvHintVisible)
    }

    @Test
    fun `gnome stays put and can be found`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val wise = artifactPx(ArtifactKind.GNOME_WISE)
        viewModel.hover(wise)
        assertEquals(1f, viewModel.state.value.gnomeProximity, 0.001f)
        assertEquals(ArtifactKind.GNOME_WISE, viewModel.state.value.focused)
        viewModel.tap(wise)
        assertTrue(viewModel.state.value.isCollected(ArtifactKind.GNOME_WISE))
        assertEquals(GardenLevel.artifacts(0).first { it.kind == ArtifactKind.GNOME_WISE }.position,
            viewModel.state.value.artifacts.first { it.kind == ArtifactKind.GNOME_WISE }.position)
    }

    @Test
    fun `finding gnome updates heartbeat`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.collect(ArtifactKind.GNOME_CYBER)
        assertTrue(viewModel.state.value.gnomeProximity < 1f)
    }

    @Test
    fun `hover keeps stylus pose`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.onIntent(GameIntent.StylusHover(10f, 10f, false, 1_000L, tilt = 0.5f, orientation = 1f))
        assertEquals(0.5f, viewModel.state.value.tilt, 0.001f)
        assertEquals(1f, viewModel.state.value.orientation, 0.001f)
        viewModel.onIntent(GameIntent.StylusExit)
        assertEquals(0f, viewModel.state.value.tilt, 0.001f)
        assertEquals(0f, viewModel.state.value.orientation, 0.001f)
    }

    @Test
    fun `toggle sound persists`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.onIntent(GameIntent.ToggleSound)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.muted)
        assertTrue(store.saved.muted)
    }

    @Test
    fun `exit turns light off`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.hover(artifactPx(ArtifactKind.HAT), uv = true)
        viewModel.onIntent(GameIntent.StylusExit)
        val state = viewModel.state.value
        assertNull(state.stylus)
        assertFalse(state.uvActive)
        assertNull(state.focused)
        assertEquals(0f, state.gnomeProximity, 0.001f)
    }

    @Test
    fun `victory records time and moves save to next level`() = runTest(dispatcher) {
        val viewModel = viewModel(Progress(bestTimes = mapOf(0 to 90_000L)))
        val events = events(viewModel)
        now += 42_000L
        viewModel.clearLevel()
        advanceUntilIdle()
        assertEquals(LevelResult(timeMs = 42_000L, bestMs = 42_000L, newRecord = true), viewModel.state.value.result)
        assertTrue(GameEvent.Victory in events)
        assertEquals(Progress(level = 1, bestTimes = mapOf(0 to 42_000L)), store.saved)
    }

    @Test
    fun `slower victory keeps previous record`() = runTest(dispatcher) {
        val viewModel = viewModel(Progress(bestTimes = mapOf(0 to 30_000L)))
        now += 50_000L
        viewModel.clearLevel()
        assertEquals(LevelResult(timeMs = 50_000L, bestMs = 30_000L, newRecord = false), viewModel.state.value.result)
    }

    @Test
    fun `next level resets garden and keeps sound`() = runTest(dispatcher) {
        val viewModel = viewModel(Progress(muted = true))
        viewModel.clearLevel()
        now = 99_000L
        viewModel.onIntent(GameIntent.NextLevel)
        advanceUntilIdle()
        val state = viewModel.state.value
        assertFalse(state.completed)
        assertEquals(1, state.level)
        assertEquals(GardenLevel.artifacts(1), state.artifacts)
        assertEquals(99_000L, state.startedAtMillis)
        assertTrue(state.muted)
        assertEquals(viewport, state.viewport)
        assertEquals(1, store.saved.level)
    }

    @Test
    fun `next level after last wraps to first`() = runTest(dispatcher) {
        val viewModel = viewModel(Progress(level = GardenLevel.count - 1))
        assertTrue(viewModel.state.value.isLastLevel)
        viewModel.clearLevel()
        viewModel.onIntent(GameIntent.NextLevel)
        assertEquals(0, viewModel.state.value.level)
    }

    @Test
    fun `next level mid game restarts current level`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.collect(ArtifactKind.HAT)
        viewModel.onIntent(GameIntent.NextLevel)
        assertEquals(0, viewModel.state.value.level)
        assertFalse(viewModel.state.value.isCollected(ArtifactKind.HAT))
    }

    @Test
    fun `restores saved level`() = runTest(dispatcher) {
        val viewModel = viewModel(Progress(level = 1, collected = setOf(ArtifactKind.HAT)))
        assertEquals(1, viewModel.state.value.level)
        assertTrue(viewModel.state.value.isCollected(ArtifactKind.HAT))
    }

    @Test
    fun `battery drains while lit and depletes`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val events = events(viewModel)
        viewModel.hover(Point(10f, 1990f))
        advanceTimeBy(10_000L)
        assertTrue(viewModel.state.value.battery < 1f)
        advanceUntilIdle()
        assertEquals(0f, viewModel.state.value.battery)
        assertTrue(viewModel.state.value.depleted)
        assertFalse(viewModel.state.value.lightOn)
        assertTrue(GameEvent.BatteryDepleted in events)
    }

    @Test
    fun `depleted light cannot collect`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.hover(Point(10f, 1990f))
        advanceUntilIdle()
        viewModel.collect(ArtifactKind.HAT)
        assertFalse(viewModel.state.value.isCollected(ArtifactKind.HAT))
        assertNull(viewModel.state.value.focused)
    }

    @Test
    fun `battery recharges away from screen`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val events = events(viewModel)
        viewModel.hover(Point(10f, 1990f))
        advanceUntilIdle()
        viewModel.onIntent(GameIntent.StylusExit)
        advanceTimeBy(1_000L)
        assertTrue(viewModel.state.value.depleted)
        advanceUntilIdle()
        assertEquals(1f, viewModel.state.value.battery)
        assertFalse(viewModel.state.value.depleted)
        assertTrue(GameEvent.BatteryRecovered in events)
    }

    @Test
    fun `failed save does not crash`() = runTest(dispatcher) {
        val viewModel = viewModel()
        store.failOnSave = true
        viewModel.collect(ArtifactKind.HAT)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.isCollected(ArtifactKind.HAT))
    }

    private class FakeStore : ProgressStore {
        var saved = Progress()
        var failOnSave = false

        override fun load() = saved

        override fun save(progress: Progress) {
            check(!failOnSave) { "disk full" }
            saved = progress
        }
    }
}
