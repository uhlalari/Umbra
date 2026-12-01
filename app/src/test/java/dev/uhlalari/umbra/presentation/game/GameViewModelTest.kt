package dev.uhlalari.umbra.presentation.game

import dev.uhlalari.umbra.domain.ArtifactKind
import dev.uhlalari.umbra.domain.GardenLevel
import dev.uhlalari.umbra.domain.GardenRules
import dev.uhlalari.umbra.domain.GnomeKind
import dev.uhlalari.umbra.domain.Point
import dev.uhlalari.umbra.domain.Progress
import dev.uhlalari.umbra.domain.ProgressStore
import dev.uhlalari.umbra.domain.Viewport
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
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val viewport = Viewport(1000f, 2000f)
    private val store = FakeStore()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(saved: Progress = Progress()): GameViewModel {
        store.saved = saved
        return GameViewModel(store, Random(7), dispatcher).also {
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

    private fun gnomePx(viewModel: GameViewModel, kind: GnomeKind) =
        viewport.toPx(viewModel.state.value.gnomes.first { it.kind == kind }.position)

    private fun GameViewModel.hover(point: Point, uv: Boolean = false, time: Long = 1_000L) =
        onIntent(GameIntent.StylusHover(point.x, point.y, uv, time))

    private fun GameViewModel.tap(point: Point, time: Long = 1_100L) =
        onIntent(GameIntent.StylusTap(point.x, point.y, time))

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
        val viewModel = GameViewModel(store, Random(7), dispatcher)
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
    fun `chest is locked without key`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val events = events(viewModel)
        viewModel.collect(ArtifactKind.CHEST)
        assertFalse(viewModel.state.value.completed)
        assertTrue(GameEvent.ChestLocked in events)
    }

    @Test
    fun `key opens chest and wins`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val events = events(viewModel)
        viewModel.collect(ArtifactKind.KEY)
        viewModel.collect(ArtifactKind.CHEST)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.completed)
        assertTrue(GameEvent.Victory in events)
        assertEquals(emptySet<ArtifactKind>(), store.saved.collected)
    }

    @Test
    fun `completed game ignores input`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.collect(ArtifactKind.KEY)
        viewModel.collect(ArtifactKind.CHEST)
        viewModel.collect(ArtifactKind.HAT)
        assertFalse(viewModel.state.value.isCollected(ArtifactKind.HAT))
    }

    @Test
    fun `wise gnome flees from light`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val events = events(viewModel)
        val before = gnomePx(viewModel, GnomeKind.WISE)
        viewModel.hover(before)
        assertNotEquals(before, gnomePx(viewModel, GnomeKind.WISE))
        assertTrue(GameEvent.GnomeFled in events)
    }

    @Test
    fun `cyber gnome drains normal light`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val events = events(viewModel)
        val cyber = gnomePx(viewModel, GnomeKind.CYBER)
        viewModel.hover(cyber)
        assertEquals(cyber, gnomePx(viewModel, GnomeKind.CYBER))

        advanceTimeBy(GardenRules.CYBER_DRAIN_DELAY_MS + 1)
        assertTrue(viewModel.state.value.drained)
        assertTrue(GameEvent.LightDrained in events)
        assertNotEquals(cyber, gnomePx(viewModel, GnomeKind.CYBER))

        advanceTimeBy(GardenRules.DRAIN_DURATION_MS + 1)
        assertFalse(viewModel.state.value.drained)
    }

    @Test
    fun `leaving cyber gnome cancels drain`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.hover(gnomePx(viewModel, GnomeKind.CYBER))
        viewModel.onIntent(GameIntent.StylusExit)
        advanceUntilIdle()
        assertFalse(viewModel.state.value.drained)
    }

    @Test
    fun `uv light scares cyber gnome`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val cyber = gnomePx(viewModel, GnomeKind.CYBER)
        viewModel.hover(cyber, uv = true)
        assertNotEquals(cyber, gnomePx(viewModel, GnomeKind.CYBER))
        advanceUntilIdle()
        assertFalse(viewModel.state.value.drained)
    }

    @Test
    fun `scroll reveals key hint briefly`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.collect(ArtifactKind.SCROLL, uv = true)
        assertTrue(viewModel.state.value.keyHintVisible)
        advanceTimeBy(GardenRules.KEY_HINT_MS + 1)
        assertFalse(viewModel.state.value.keyHintVisible)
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
    fun `restart resets garden and keeps sound`() = runTest(dispatcher) {
        val viewModel = viewModel(Progress(muted = true))
        viewModel.collect(ArtifactKind.KEY)
        viewModel.collect(ArtifactKind.CHEST)
        viewModel.onIntent(GameIntent.Restart)
        advanceUntilIdle()
        val state = viewModel.state.value
        assertFalse(state.completed)
        assertTrue(state.artifacts.none { it.collected })
        assertTrue(state.muted)
        assertEquals(viewport, state.viewport)
        assertEquals(Progress(muted = true), store.saved)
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
