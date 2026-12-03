package dev.uhlalari.umbra.presentation.game

import dev.uhlalari.umbra.domain.AbyssRules
import dev.uhlalari.umbra.domain.Enemy
import dev.uhlalari.umbra.domain.EnemyKind
import dev.uhlalari.umbra.domain.Point
import dev.uhlalari.umbra.domain.Records
import dev.uhlalari.umbra.domain.RecordsStore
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
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val store = FakeStore()
    private val width = 1000f
    private val height = 2000f

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(saved: Records = Records()): GameViewModel {
        store.saved = saved
        return GameViewModel(store, dispatcher, Random(3)).also {
            it.onIntent(GameIntent.ViewportChanged(width, height))
            advanceUntilIdle()
        }
    }

    private fun TestScope.events(viewModel: GameViewModel): List<GameEvent> {
        val events = mutableListOf<GameEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.events.toList(events) }
        return events
    }

    private fun GameViewModel.hover(x: Float, y: Float, time: Long = 1_000L, side: Boolean = false, tilt: Float = 0f, orientation: Float = 0f) =
        onIntent(GameIntent.StylusHover(x, y, time, side, tilt, orientation))

    private fun GameViewModel.down(x: Float, y: Float, time: Long = 1_050L) =
        onIntent(GameIntent.StylusDown(x, y, time))

    private fun GameViewModel.start(x: Float = 100f, y: Float = 100f) {
        hover(x, y)
        down(x, y)
    }

    private fun GameViewModel.stop() = onIntent(GameIntent.Pause)

    private fun GameViewModel.placeEnemies(vararg enemies: Enemy) {
        val field = GameViewModel::class.java.getDeclaredField("_state").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val flow = field.get(this) as kotlinx.coroutines.flow.MutableStateFlow<GameState>
        flow.value = flow.value.copy(world = flow.value.world!!.copy(enemies = enemies.toList()))
    }

    @Test
    fun `restores saved records`() = runTest(dispatcher) {
        val records = Records(muted = true, bestSurvivalMs = 90_000, bestCageCombo = 4, bestWave = 6)
        val viewModel = viewModel(records)
        assertEquals(records, viewModel.state.value.records)
        assertTrue(viewModel.state.value.muted)
    }

    @Test
    fun `viewport creates the arena in world units`() = runTest(dispatcher) {
        val state = viewModel().state.value
        assertEquals(1f, state.world!!.arena.width, 1e-4f)
        assertEquals(2f, state.world!!.arena.height, 1e-4f)
        assertEquals(Phase.READY, state.phase)
    }

    @Test
    fun `invalid viewport is ignored`() = runTest(dispatcher) {
        val viewModel = GameViewModel(store, dispatcher)
        viewModel.onIntent(GameIntent.ViewportChanged(0f, 100f))
        assertNull(viewModel.state.value.world)
    }

    @Test
    fun `touch without hover is rejected`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.down(100f, 100f)
        assertEquals(Phase.READY, viewModel.state.value.phase)
        viewModel.hover(100f, 100f, time = 0L)
        viewModel.down(100f, 100f, time = AbyssRules.HOVER_WINDOW_MS + 1)
        assertEquals(Phase.READY, viewModel.state.value.phase)
        viewModel.hover(100f, 100f, time = 1_000L)
        viewModel.down(900f, 1_900f, time = 1_010L)
        assertEquals(Phase.READY, viewModel.state.value.phase)
    }

    @Test
    fun `first touch starts the run and the loop advances time`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.start()
        assertEquals(Phase.PLAYING, viewModel.state.value.phase)
        assertTrue(viewModel.state.value.drawing)
        advanceTimeBy(AbyssRules.TICK_MS * 10 + 1)
        assertEquals(AbyssRules.TICK_MS * 10, viewModel.state.value.world!!.elapsedMs)
        viewModel.stop()
    }

    @Test
    fun `dragging draws filaments and cuts enemies`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val events = events(viewModel)
        viewModel.start(300f, 500f)
        viewModel.placeEnemies(Enemy(1, EnemyKind.CRAWLER, Point(0.5f, 0.5f)))
        viewModel.onIntent(GameIntent.StylusDrag(700f, 500f))
        val world = viewModel.state.value.world!!
        assertEquals(1, world.filaments.size)
        assertTrue(world.enemies.isEmpty())
        assertEquals(listOf<GameEvent>(GameEvent.Cut), events)
        assertEquals(Point(0.7f, 0.5f), viewModel.state.value.pen)
        viewModel.stop()
    }

    @Test
    fun `closing a loop emits cage with kills`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val events = events(viewModel)
        viewModel.start(300f, 100f)
        viewModel.placeEnemies(Enemy(1, EnemyKind.ARMORED, Point(0.5f, 0.3f)))
        listOf(700f to 100f, 700f to 500f, 380f to 500f, 380f to 50f).forEach { (x, y) ->
            viewModel.onIntent(GameIntent.StylusDrag(x, y))
        }
        assertTrue(GameEvent.CageClosed(1) in events)
        assertEquals(1, viewModel.state.value.world!!.bestCombo)
        viewModel.stop()
    }

    @Test
    fun `lifting the pen ends the stroke`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.start()
        viewModel.onIntent(GameIntent.StylusUp)
        assertFalse(viewModel.state.value.drawing)
        viewModel.onIntent(GameIntent.StylusDrag(500f, 500f))
        assertTrue(viewModel.state.value.world!!.filaments.isEmpty())
        viewModel.stop()
    }

    @Test
    fun `double side press triggers overload once`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val events = events(viewModel)
        viewModel.start(200f, 500f)
        viewModel.onIntent(GameIntent.StylusDrag(800f, 500f))
        viewModel.onIntent(GameIntent.StylusUp)
        viewModel.hover(500f, 800f, time = 2_000L, side = true)
        viewModel.hover(500f, 810f, time = 2_050L, side = true)
        assertTrue(events.none { it == GameEvent.Overload })
        viewModel.hover(500f, 810f, time = 2_100L, side = false)
        viewModel.hover(500f, 810f, time = 2_200L, side = true)
        assertEquals(1, events.count { it == GameEvent.Overload })
        assertTrue(viewModel.state.value.world!!.filaments.isEmpty())
        viewModel.stop()
    }

    @Test
    fun `slow second press does not overload`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val events = events(viewModel)
        viewModel.start(200f, 500f)
        viewModel.onIntent(GameIntent.StylusDrag(800f, 500f))
        viewModel.onIntent(GameIntent.StylusUp)
        viewModel.hover(500f, 800f, time = 2_000L, side = true)
        viewModel.hover(500f, 800f, time = 2_100L, side = false)
        viewModel.hover(500f, 800f, time = 3_000L, side = true)
        assertTrue(events.none { it == GameEvent.Overload })
        viewModel.stop()
    }

    @Test
    fun `holding the side button turns uv on and releasing turns it off`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val events = events(viewModel)
        viewModel.hover(500f, 800f, side = true)
        assertTrue(viewModel.state.value.world!!.uvActive)
        assertEquals(listOf<GameEvent>(GameEvent.UvToggled), events)
        viewModel.hover(500f, 800f, side = false)
        assertFalse(viewModel.state.value.world!!.uvActive)
        viewModel.hover(500f, 800f, side = true)
        viewModel.onIntent(GameIntent.StylusExit)
        assertFalse(viewModel.state.value.world!!.uvActive)
    }

    @Test
    fun `uv while drawing lets the stroke cut phantoms`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.hover(300f, 500f)
        viewModel.onIntent(GameIntent.StylusDown(300f, 500f, 1_050L, sideButton = true))
        assertTrue(viewModel.state.value.world!!.uvActive)
        viewModel.placeEnemies(Enemy(1, EnemyKind.PHANTOM, Point(0.5f, 0.5f)))
        viewModel.onIntent(GameIntent.StylusDrag(700f, 500f, 1_100L, sideButton = true))
        assertTrue(viewModel.state.value.world!!.enemies.isEmpty())
        viewModel.onIntent(GameIntent.Pause)
        assertFalse(viewModel.state.value.world!!.uvActive)
    }

    @Test
    fun `hover during play raises the shield toward the pen`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.start()
        viewModel.onIntent(GameIntent.StylusUp)
        viewModel.hover(500f, 500f)
        val shield = viewModel.state.value.shieldAngle
        assertNotNull(shield)
        assertEquals((-Math.PI / 2).toFloat(), shield!!, 1e-3f)
        viewModel.hover(500f, 500f, tilt = 0.8f, orientation = (Math.PI / 2).toFloat())
        assertEquals(0f, viewModel.state.value.shieldAngle!!, 1e-3f)
        viewModel.onIntent(GameIntent.StylusExit)
        assertNull(viewModel.state.value.shieldAngle)
        assertNull(viewModel.state.value.hover)
        viewModel.stop()
    }

    @Test
    fun `no shield before the run starts`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.hover(500f, 500f)
        assertNull(viewModel.state.value.shieldAngle)
        assertEquals(Point(0.5f, 0.5f), viewModel.state.value.hover)
    }

    @Test
    fun `core falling ends the run and saves records`() = runTest(dispatcher) {
        val viewModel = viewModel(Records(bestSurvivalMs = 1L))
        val events = events(viewModel)
        viewModel.start()
        viewModel.onIntent(GameIntent.StylusUp)
        val core = viewModel.state.value.world!!.core.center
        viewModel.placeEnemies(
            Enemy(1, EnemyKind.CRYSTAL, core),
            Enemy(2, EnemyKind.CRYSTAL, core),
            Enemy(3, EnemyKind.CRYSTAL, core),
            Enemy(4, EnemyKind.CRYSTAL, core),
        )
        advanceTimeBy(AbyssRules.TICK_MS + 1)
        runCurrent()
        val state = viewModel.state.value
        assertEquals(Phase.OVER, state.phase)
        assertNotNull(state.result)
        assertTrue(state.result!!.newRecord)
        assertTrue(GameEvent.GameOver(true) in events)
        assertTrue(GameEvent.CoreHit in events)
        advanceUntilIdle()
        assertEquals(AbyssRules.TICK_MS, store.saved.bestSurvivalMs)
    }

    @Test
    fun `game over ignores touches until restart`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.start()
        viewModel.onIntent(GameIntent.StylusUp)
        val core = viewModel.state.value.world!!.core.center
        viewModel.placeEnemies(*Array(4) { Enemy(it.toLong(), EnemyKind.CRYSTAL, core) })
        advanceTimeBy(AbyssRules.TICK_MS + 1)
        viewModel.start()
        assertFalse(viewModel.state.value.drawing)

        viewModel.onIntent(GameIntent.Restart)
        val state = viewModel.state.value
        assertEquals(Phase.READY, state.phase)
        assertNull(state.result)
        assertEquals(0L, state.world!!.elapsedMs)
        assertEquals(1f, state.world!!.core.integrity, 0f)
    }

    @Test
    fun `pause freezes the loop and resume continues`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.start()
        advanceTimeBy(AbyssRules.TICK_MS * 3 + 1)
        viewModel.onIntent(GameIntent.Pause)
        val frozen = viewModel.state.value.world!!.elapsedMs
        assertFalse(viewModel.state.value.drawing)
        advanceTimeBy(1_000L)
        assertEquals(frozen, viewModel.state.value.world!!.elapsedMs)
        viewModel.start()
        assertFalse("touch ignored while paused", viewModel.state.value.drawing)
        viewModel.onIntent(GameIntent.Resume)
        advanceTimeBy(AbyssRules.TICK_MS * 2 + 1)
        assertEquals(frozen + AbyssRules.TICK_MS * 2, viewModel.state.value.world!!.elapsedMs)
        viewModel.stop()
    }

    @Test
    fun `first wave starts after the opening delay`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val events = events(viewModel)
        viewModel.start()
        advanceTimeBy(AbyssRules.FIRST_WAVE_DELAY_MS + AbyssRules.TICK_MS * 2)
        assertTrue(GameEvent.WaveStarted(1) in events)
        assertEquals(1, viewModel.state.value.world!!.wave.number)
        assertTrue(viewModel.state.value.threat >= 0f)
        viewModel.stop()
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
    fun `store failures do not crash`() = runTest(dispatcher) {
        store.failOnSave = true
        val viewModel = viewModel()
        viewModel.onIntent(GameIntent.ToggleSound)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.muted)
    }

    private class FakeStore : RecordsStore {
        var saved = Records()
        var failOnSave = false

        override fun load(): Records = saved

        override fun save(records: Records) {
            if (failOnSave) error("disk full")
            saved = records
        }
    }
}
