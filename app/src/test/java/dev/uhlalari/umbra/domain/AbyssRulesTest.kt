package dev.uhlalari.umbra.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.random.Random

class AbyssRulesTest {

    private val arena = Arena(1f, 2f)
    private val core = arena.center
    private val random = Random(42)

    private fun world(vararg enemies: Enemy, energy: Float = 1f) = AbyssWorld(
        arena = arena,
        enemies = enemies.toList(),
        energy = energy,
        wave = WaveState(number = 1, breakMs = Long.MAX_VALUE),
    )

    private fun enemy(kind: EnemyKind, at: Point, id: Long = 1L) = Enemy(id = id, kind = kind, position = at)

    private fun draw(start: AbyssWorld, vararg points: Point): Outcome {
        var world = AbyssRules.beginStroke(start, points.first())
        val events = mutableListOf<AbyssEvent>()
        points.drop(1).forEach { point ->
            val outcome = AbyssRules.extendStroke(world, point)
            world = outcome.world
            events += outcome.events
        }
        return Outcome(world, events)
    }

    @Test
    fun `enemies walk toward the core`() {
        val start = world(enemy(EnemyKind.CRAWLER, Point(0.5f, 0.2f)))
        val after = AbyssRules.tick(start, 1_000L, null, random).world
        val moved = after.enemies.single()
        assertEquals(0.5f, moved.position.x, 1e-4f)
        assertEquals(0.2f + EnemyKind.CRAWLER.speed, moved.position.y, 1e-4f)
    }

    @Test
    fun `enemy reaching the core damages it`() {
        val start = world(enemy(EnemyKind.ARMORED, core + Point(0f, 0.1f)))
        val outcome = AbyssRules.tick(start, 1_000L, null, random)
        assertTrue(outcome.world.enemies.isEmpty())
        assertEquals(1f - EnemyKind.ARMORED.coreDamage, outcome.world.core.integrity, 1e-4f)
        assertTrue(outcome.events.any { it is AbyssEvent.CoreHit })
    }

    @Test
    fun `core falling to zero ends the run`() {
        val start = world(enemy(EnemyKind.CRYSTAL, core + Point(0f, 0.1f))).let {
            it.copy(core = it.core.copy(integrity = 0.2f))
        }
        val outcome = AbyssRules.tick(start, 1_000L, null, random)
        assertTrue(outcome.world.over)
        assertTrue(AbyssEvent.GameOver in outcome.events)
        val frozen = AbyssRules.tick(outcome.world, 1_000L, null, random)
        assertEquals(outcome.world, frozen.world)
        assertTrue(frozen.events.isEmpty())
    }

    @Test
    fun `slicing through a crawler kills it`() {
        val start = world(enemy(EnemyKind.CRAWLER, Point(0.5f, 0.3f)))
        val outcome = draw(start, Point(0.3f, 0.3f), Point(0.7f, 0.3f))
        assertTrue(outcome.world.enemies.isEmpty())
        assertEquals(1, outcome.world.kills)
        assertTrue(outcome.events.single() is AbyssEvent.Cut)
    }

    @Test
    fun `armored enemies ignore cuts`() {
        val start = world(enemy(EnemyKind.ARMORED, Point(0.5f, 0.3f)))
        val outcome = draw(start, Point(0.3f, 0.3f), Point(0.7f, 0.3f))
        assertEquals(1, outcome.world.enemies.size)
        assertTrue(outcome.events.isEmpty())
    }

    @Test
    fun `crystal needs several cuts`() {
        var current = world(enemy(EnemyKind.CRYSTAL, Point(0.5f, 0.3f)))
        current = draw(current, Point(0.3f, 0.3f), Point(0.7f, 0.3f)).world
        assertEquals(2, current.enemies.single().health)
        current = AbyssRules.endStroke(current).copy(filaments = emptyList())
        current = draw(current, Point(0.3f, 0.31f), Point(0.7f, 0.31f)).world
        assertEquals("shielded after a hit", 2, current.enemies.single().health)
    }

    @Test
    fun `filaments left behind cut enemies that walk into them`() {
        val start = world(enemy(EnemyKind.CRAWLER, Point(0.5f, 0.4f)))
        val walled = AbyssRules.endStroke(draw(start, Point(0.3f, 0.45f), Point(0.7f, 0.45f)).world)
        val after = AbyssRules.tick(walled, 300L, null, random).world
        assertTrue(after.enemies.isEmpty())
    }

    @Test
    fun `filaments expire`() {
        val drawn = AbyssRules.endStroke(draw(world(), Point(0.1f, 0.1f), Point(0.2f, 0.1f)).world)
        assertEquals(1, drawn.filaments.size)
        val later = AbyssRules.tick(drawn, AbyssRules.FILAMENT_LIFETIME_MS, null, random).world
        assertTrue(later.filaments.isEmpty())
    }

    @Test
    fun `drawing consumes energy and stops when empty`() {
        val outcome = draw(world(energy = 0.1f), Point(0.1f, 0.1f), Point(0.2f, 0.1f), Point(0.9f, 0.1f))
        assertEquals(1, outcome.world.filaments.size)
        assertEquals(0.1f - 0.1f * AbyssRules.FILAMENT_COST_PER_UNIT, outcome.world.energy, 1e-4f)
        assertEquals(listOf(Point(0.9f, 0.1f)), outcome.world.stroke)
    }

    @Test
    fun `tiny moves are ignored`() {
        val start = AbyssRules.beginStroke(world(), Point(0.1f, 0.1f))
        val outcome = AbyssRules.extendStroke(start, Point(0.101f, 0.1f))
        assertEquals(start, outcome.world)
    }

    @Test
    fun `extending without a stroke does nothing`() {
        val start = world()
        assertEquals(start, AbyssRules.extendStroke(start, Point(0.5f, 0.5f)).world)
    }

    @Test
    fun `energy recharges only while not drawing`() {
        val idle = AbyssRules.tick(world(energy = 0.5f), 1_000L, null, random).world
        assertEquals(0.5f + AbyssRules.ENERGY_RECHARGE_PER_SECOND, idle.energy, 1e-4f)
        val drawing = AbyssRules.beginStroke(world(energy = 0.5f), Point(0.1f, 0.1f))
        assertEquals(0.5f, AbyssRules.tick(drawing, 1_000L, null, random).world.energy, 1e-4f)
        assertEquals(1f, AbyssRules.rechargeEnergy(0.99f, 1_000L), 1e-4f)
    }

    @Test
    fun `closing a cage destroys everything inside, armored included`() {
        val start = world(
            enemy(EnemyKind.ARMORED, Point(0.5f, 0.3f), id = 1),
            enemy(EnemyKind.CRAWLER, Point(0.45f, 0.35f), id = 2),
            enemy(EnemyKind.CRAWLER, Point(0.9f, 0.9f), id = 3),
        )
        val outcome = draw(
            start,
            Point(0.3f, 0.1f), Point(0.7f, 0.1f), Point(0.7f, 0.5f),
            Point(0.38f, 0.5f), Point(0.38f, 0.05f),
        )
        val cage = outcome.events.filterIsInstance<AbyssEvent.CageClosed>().single()
        assertEquals(2, cage.kills)
        assertEquals(listOf(3L), outcome.world.enemies.map { it.id })
        assertEquals(2, outcome.world.bestCombo)
        assertEquals(listOf(Point(0.38f, 0.05f)), outcome.world.stroke)
    }

    @Test
    fun `tiny scribble loops are not cages`() {
        val outcome = draw(
            world(),
            Point(0.30f, 0.30f), Point(0.34f, 0.30f), Point(0.34f, 0.34f),
            Point(0.32f, 0.34f), Point(0.32f, 0.28f),
        )
        assertTrue(outcome.events.none { it is AbyssEvent.CageClosed })
    }

    @Test
    fun `overload detonates filaments and spares armored`() {
        val start = world(
            enemy(EnemyKind.CRAWLER, Point(0.5f, 0.38f), id = 1),
            enemy(EnemyKind.ARMORED, Point(0.5f, 0.42f), id = 2),
        )
        val drawn = AbyssRules.endStroke(draw(start, Point(0.2f, 0.3f), Point(0.8f, 0.3f)).world)
        val outcome = AbyssRules.overload(drawn)
        assertEquals(AbyssEvent.Overloaded(1), outcome.events.single())
        assertEquals(listOf(2L), outcome.world.enemies.map { it.id })
        assertTrue(outcome.world.filaments.isEmpty())
        assertEquals(drawn.energy - AbyssRules.OVERLOAD_COST, outcome.world.energy, 1e-4f)
    }

    @Test
    fun `overload needs filaments and energy`() {
        val empty = world()
        assertEquals(empty, AbyssRules.overload(empty).world)
        val drawn = AbyssRules.endStroke(draw(world(), Point(0.2f, 0.3f), Point(0.8f, 0.3f)).world)
        val tired = drawn.copy(energy = 0.1f)
        assertEquals(tired, AbyssRules.overload(tired).world)
    }

    @Test
    fun `shooter stops at range and fires`() {
        val start = world(enemy(EnemyKind.SHOOTER, core + Point(0f, -AbyssRules.SHOOTER_RANGE + 0.01f)))
        val after = AbyssRules.tick(start, AbyssRules.SHOOTER_FIRST_SHOT_MS, null, random).world
        assertEquals(start.enemies.single().position, after.enemies.single().position)
        val shot = after.projectiles.single()
        assertTrue(shot.velocity.y > 0f)
        assertEquals(AbyssRules.PROJECTILE_SPEED, shot.velocity.length(), 1e-4f)
    }

    @Test
    fun `projectile hitting the core damages it`() {
        val start = world().copy(
            projectiles = listOf(Projectile(9, core + Point(0f, -0.08f), Point(0f, AbyssRules.PROJECTILE_SPEED))),
        )
        val outcome = AbyssRules.tick(start, 200L, null, random)
        assertTrue(outcome.world.projectiles.isEmpty())
        assertEquals(1f - AbyssRules.PROJECTILE_DAMAGE, outcome.world.core.integrity, 1e-4f)
    }

    @Test
    fun `shield facing the projectile reflects it`() {
        val start = world().copy(
            projectiles = listOf(Projectile(9, core + Point(0f, -0.17f), Point(0f, AbyssRules.PROJECTILE_SPEED))),
        )
        val up = (-PI / 2).toFloat()
        val outcome = AbyssRules.tick(start, 100L, up, random)
        val bounced = outcome.world.projectiles.single()
        assertTrue(bounced.reflected)
        assertTrue(bounced.velocity.y < 0f)
        assertTrue(AbyssEvent.Reflected in outcome.events)
        assertEquals(1f, outcome.world.core.integrity, 1e-4f)
    }

    @Test
    fun `shield facing away lets the projectile through`() {
        val start = world().copy(
            projectiles = listOf(Projectile(9, core + Point(0f, -0.17f), Point(0f, AbyssRules.PROJECTILE_SPEED))),
        )
        val down = (PI / 2).toFloat()
        val bounced = AbyssRules.tick(start, 100L, down, random).world.projectiles.single()
        assertFalse(bounced.reflected)
    }

    @Test
    fun `reflected projectile kills the enemy it hits`() {
        val shooter = enemy(EnemyKind.SHOOTER, core + Point(0f, -0.3f))
        val start = world(shooter).copy(
            projectiles = listOf(Projectile(9, core + Point(0f, -0.25f), Point(0f, -0.5f), reflected = true)),
        )
        val outcome = AbyssRules.tick(start, 100L, null, random)
        assertTrue(outcome.world.enemies.isEmpty())
        assertTrue(outcome.world.projectiles.isEmpty())
    }

    @Test
    fun `filaments absorb incoming projectiles`() {
        val drawn = AbyssRules.endStroke(draw(world(), Point(0.3f, 0.7f), Point(0.7f, 0.7f)).world)
        val start = drawn.copy(projectiles = listOf(Projectile(9, Point(0.5f, 0.69f), Point(0f, 0.16f))))
        assertTrue(AbyssRules.tick(start, 50L, null, random).world.projectiles.isEmpty())
    }

    @Test
    fun `projectiles leaving the arena are dropped`() {
        val start = world().copy(projectiles = listOf(Projectile(9, Point(0.01f, 0.5f), Point(-5f, 0f), true)))
        assertTrue(AbyssRules.tick(start, 100L, null, random).world.projectiles.isEmpty())
    }

    @Test
    fun `first wave starts after the opening delay and spawns enemies`() {
        var current = AbyssRules.newWorld(arena)
        val events = mutableListOf<AbyssEvent>()
        repeat(((AbyssRules.FIRST_WAVE_DELAY_MS / AbyssRules.TICK_MS) + 2).toInt()) {
            val outcome = AbyssRules.tick(current, AbyssRules.TICK_MS, null, random)
            current = outcome.world
            events += outcome.events
        }
        assertEquals(AbyssEvent.WaveStarted(1), events.single())
        assertEquals(1, current.enemies.size)
        assertEquals(Waves.composition(1).size - 1, current.wave.pending.size)
    }

    @Test
    fun `next wave starts after the break once the field is clear`() {
        val cleared = AbyssWorld(arena = arena, wave = WaveState(number = 3, pending = emptyList(), breakMs = 100L))
        val waiting = AbyssRules.tick(cleared, 50L, null, random)
        assertTrue(waiting.events.isEmpty())
        val started = AbyssRules.tick(waiting.world, 60L, null, random)
        assertEquals(AbyssEvent.WaveStarted(4), started.events.single())
    }

    @Test
    fun `break waits while enemies are alive`() {
        val busy = world(enemy(EnemyKind.CRAWLER, Point(0f, 0f))).copy(wave = WaveState(2, emptyList(), 0L, 0L))
        assertTrue(AbyssRules.tick(busy, 50L, null, random).events.isEmpty())
    }

    @Test
    fun `spawned enemies get faster in later waves`() {
        val wave = WaveState(number = 6, pending = listOf(EnemyKind.CRAWLER), spawnCooldownMs = 0L, breakMs = 0L)
        val spawned = AbyssRules.tick(AbyssWorld(arena = arena, wave = wave), 1L, null, random).world.enemies.single()
        assertEquals(EnemyKind.CRAWLER.speed * Waves.speedMultiplier(6), spawned.speed, 1e-4f)
    }

    @Test
    fun `threat grows as enemies approach`() {
        assertEquals(0f, AbyssRules.threat(world()), 0f)
        val far = AbyssRules.threat(world(enemy(EnemyKind.CRAWLER, core + Point(0f, 0.6f))))
        val near = AbyssRules.threat(world(enemy(EnemyKind.CRAWLER, core + Point(0f, 0.15f))))
        assertTrue(near > far)
        assertTrue(AbyssRules.heartbeatIntervalMs(1f) < AbyssRules.heartbeatIntervalMs(0f))
    }

    @Test
    fun `enemies are revealed by lantern, core glow or filaments`() {
        val w = world()
        assertTrue(AbyssRules.isRevealed(w, Point(0.1f, 0.1f), lantern = Point(0.15f, 0.1f)))
        assertTrue(AbyssRules.isRevealed(w, core + Point(0.1f, 0f), lantern = null))
        assertFalse(AbyssRules.isRevealed(w, Point(0.1f, 0.1f), lantern = null))
        val lit = AbyssRules.endStroke(draw(w, Point(0.05f, 0.15f), Point(0.3f, 0.15f)).world)
        assertTrue(AbyssRules.isRevealed(lit, Point(0.1f, 0.1f), lantern = null))
    }

    @Test
    fun `shield angle follows tilt or falls back to hover direction`() {
        val tilted = AbyssRules.shieldAngle(core, core, tiltX = 1f, tiltY = 0f)
        assertEquals(0f, tilted, 1e-4f)
        val upright = AbyssRules.shieldAngle(core, core + Point(0f, -0.3f), 0f, 0f)
        assertTrue(abs(upright - (-PI / 2).toFloat()) < 1e-4f)
    }

    @Test
    fun `records keep the best values`() {
        val merged = Records(bestSurvivalMs = 10_000, bestCageCombo = 3, bestWave = 2).merge(5_000, 4, 5)
        assertEquals(Records(bestSurvivalMs = 10_000, bestCageCombo = 4, bestWave = 5), merged)
    }

    @Test
    fun `begin stroke is ignored after game over`() {
        val over = world().let { it.copy(core = it.core.copy(integrity = 0f)) }
        assertFalse(AbyssRules.beginStroke(over, Point(0.1f, 0.1f)).drawing)
        assertNull(AbyssRules.extendStroke(over, Point(0.2f, 0.2f)).events.firstOrNull())
    }

    private fun circle(center: Point, radius: Float, steps: Int, sweep: Double): Array<Point> =
        Array(steps + 1) { index ->
            val angle = sweep * index / steps
            Point(center.x + radius * kotlin.math.cos(angle).toFloat(), center.y + radius * kotlin.math.sin(angle).toFloat())
        }

    @Test
    fun `circle that returns near its start closes a cage`() {
        val target = enemy(EnemyKind.ARMORED, Point(0.5f, 0.5f))
        val outcome = draw(world(target), *circle(Point(0.5f, 0.5f), 0.2f, steps = 24, sweep = 2 * PI * 0.97))
        assertEquals(1, outcome.events.filterIsInstance<AbyssEvent.CageClosed>().single().kills)
        assertTrue(outcome.world.enemies.isEmpty())
    }

    @Test
    fun `open arc does not close a cage`() {
        val outcome = draw(world(), *circle(Point(0.5f, 0.5f), 0.2f, steps = 12, sweep = PI))
        assertTrue(outcome.events.none { it is AbyssEvent.CageClosed })
    }

    @Test
    fun `phantoms are hidden and uncuttable without uv`() {
        val phantom = enemy(EnemyKind.PHANTOM, Point(0.5f, 0.3f))
        val dark = world(phantom)
        assertFalse(AbyssRules.isRevealed(dark, phantom.position, lantern = phantom.position, phantom = true))
        val missed = draw(dark, Point(0.3f, 0.3f), Point(0.7f, 0.3f))
        assertEquals(1, missed.world.enemies.size)

        val lit = AbyssRules.setUv(world(phantom), on = true)
        assertTrue(AbyssRules.isRevealed(lit, phantom.position, lantern = null, phantom = true))
        val hit = draw(lit, Point(0.3f, 0.3f), Point(0.7f, 0.3f))
        assertTrue(hit.world.enemies.isEmpty())
    }

    @Test
    fun `uv reveals every shadow in the dark`() {
        val far = Point(0.05f, 0.05f)
        assertFalse(AbyssRules.isRevealed(world(), far, lantern = null))
        assertTrue(AbyssRules.isRevealed(AbyssRules.setUv(world(), true), far, lantern = null))
    }

    @Test
    fun `uv drains energy and switches off when empty`() {
        val lit = AbyssRules.setUv(world(energy = 0.2f), on = true)
        val after = AbyssRules.tick(lit, 500L, null, random).world
        assertEquals(0.2f - AbyssRules.UV_DRAIN_PER_SECOND * 0.5f, after.energy, 1e-4f)
        assertTrue(after.uvActive)
        val drained = AbyssRules.tick(after, 1_000L, null, random).world
        assertEquals(0f, drained.energy, 0f)
        assertFalse(drained.uvActive)
        assertFalse(AbyssRules.setUv(drained, on = true).uvActive)
    }

    @Test
    fun `spawning opens a portal at the corner`() {
        val wave = WaveState(number = 1, pending = listOf(EnemyKind.CRAWLER), spawnCooldownMs = 0L, breakMs = 0L)
        val after = AbyssRules.tick(AbyssWorld(arena = arena, wave = wave), 1L, null, random).world
        val portal = after.bursts.single { it.kind == BurstKind.PORTAL }
        assertEquals(after.enemies.single().position.x, portal.center.x, 0.01f)
        assertEquals(AbyssRules.PORTAL_LIFETIME_MS, AbyssRules.burstLifetimeMs(BurstKind.PORTAL))
    }

    @Test
    fun `cage burst carries the combo`() {
        val start = world(enemy(EnemyKind.CRAWLER, Point(0.5f, 0.3f)))
        val outcome = draw(start, Point(0.3f, 0.1f), Point(0.7f, 0.1f), Point(0.7f, 0.5f), Point(0.38f, 0.5f), Point(0.38f, 0.05f))
        assertEquals(1, outcome.world.bursts.single { it.kind == BurstKind.CAGE }.value)
    }
}
