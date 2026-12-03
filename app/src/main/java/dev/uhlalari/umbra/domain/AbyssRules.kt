package dev.uhlalari.umbra.domain

import kotlin.math.atan2
import kotlin.random.Random

object AbyssRules {
    const val TICK_MS = 16L
    const val HOVER_WINDOW_MS = 600L
    const val HEARTBEAT_THRESHOLD = 0.15f

    const val CORE_RADIUS = 0.06f
    const val CORE_GLOW_RADIUS = 0.22f
    const val LANTERN_RADIUS = 0.32f
    const val FILAMENT_GLOW_RADIUS = 0.10f
    const val THREAT_RANGE = 0.7f

    const val FILAMENT_LIFETIME_MS = 2_000L
    const val FILAMENT_COST_PER_UNIT = 0.35f
    const val MIN_STROKE_STEP = 0.006f
    const val ENERGY_RECHARGE_PER_SECOND = 0.18f
    const val CAGE_MIN_AREA = 0.002f
    const val CAGE_SNAP = 0.07f
    const val CAGE_MIN_PERIMETER = 0.35f
    const val UV_DRAIN_PER_SECOND = 0.3f
    const val CAGE_KILL_REFUND = 0.05f

    const val OVERLOAD_COST = 0.25f
    const val OVERLOAD_RADIUS = 0.09f

    const val SHIELD_RADIUS = 0.16f
    const val SHIELD_HALF_SPAN = 0.6f

    const val SHOOTER_RANGE = 0.42f
    const val SHOOTER_FIRST_SHOT_MS = 1_200L
    const val SHOOTER_FIRE_INTERVAL_MS = 2_600L
    const val PROJECTILE_SPEED = 0.16f
    const val PROJECTILE_RADIUS = 0.012f
    const val PROJECTILE_DAMAGE = 0.05f
    const val HIT_SHIELD_MS = 400L

    const val BURST_LIFETIME_MS = 600L
    const val PORTAL_LIFETIME_MS = 900L
    const val FIRST_WAVE_DELAY_MS = 1_200L

    fun newWorld(arena: Arena): AbyssWorld = AbyssWorld(arena)

    fun threat(world: AbyssWorld): Float = world.enemies.maxOfOrNull { enemy ->
        val gap = enemy.position.distanceTo(world.core.center) - world.core.radius - enemy.kind.radius
        (1f - gap / THREAT_RANGE).coerceIn(0f, 1f)
    } ?: 0f

    fun heartbeatIntervalMs(threat: Float): Long =
        (700L - (threat.coerceIn(0f, 1f) * 450f).toLong()).coerceAtLeast(220L)

    fun isRevealed(world: AbyssWorld, point: Point, lantern: Point?, phantom: Boolean = false): Boolean = when {
        phantom || world.uvActive -> world.uvActive
        else -> (lantern != null && lantern.distanceTo(point) <= LANTERN_RADIUS) ||
            world.core.center.distanceTo(point) <= CORE_GLOW_RADIUS ||
            world.filaments.any { Geometry.distanceToSegment(point, it.segment) <= FILAMENT_GLOW_RADIUS }
    }

    fun canBeCut(world: AbyssWorld, enemy: Enemy): Boolean =
        enemy.kind.cuttable && enemy.shieldedMs == 0L && (!enemy.kind.phantom || world.uvActive)

    fun setUv(world: AbyssWorld, on: Boolean): AbyssWorld =
        world.copy(uvActive = on && !world.over && world.energy > 0f)

    fun burstLifetimeMs(kind: BurstKind): Long =
        if (kind == BurstKind.PORTAL) PORTAL_LIFETIME_MS else BURST_LIFETIME_MS

    fun shieldAngle(core: Point, hover: Point, tiltX: Float, tiltY: Float): Float {
        val direction = Geometry.tiltDirection(tiltX, tiltY) ?: (hover - core).normalized()
        return atan2(direction.y, direction.x)
    }

    fun beginStroke(world: AbyssWorld, point: Point): AbyssWorld =
        if (world.over) world else world.copy(drawing = true, stroke = listOf(point))

    fun endStroke(world: AbyssWorld): AbyssWorld = world.copy(drawing = false, stroke = emptyList())

    fun extendStroke(world: AbyssWorld, point: Point): Outcome {
        if (world.over || !world.drawing) return Outcome(world)
        val last = world.stroke.lastOrNull() ?: return Outcome(world.copy(stroke = listOf(point)))
        val segment = Segment(last, point)
        if (segment.length < MIN_STROKE_STEP) return Outcome(world)
        val cost = segment.length * FILAMENT_COST_PER_UNIT
        if (world.energy < cost) return Outcome(world.copy(stroke = listOf(point)))

        val events = mutableListOf<AbyssEvent>()
        var next = world.copy(
            energy = world.energy - cost,
            filaments = world.filaments + Filament(segment, world.elapsedMs),
            projectiles = world.projectiles.filterNot {
                Geometry.segmentHitsCircle(segment, it.position, PROJECTILE_RADIUS)
            },
        )
        next = cutAlong(next, listOf(segment), events)

        val loop = Geometry.closedLoop(world.stroke, point, CAGE_SNAP, CAGE_MIN_PERIMETER)
        next = if (loop != null && Geometry.area(loop) >= CAGE_MIN_AREA) {
            closeCage(next, loop, events).copy(stroke = listOf(point))
        } else {
            next.copy(stroke = world.stroke + point)
        }
        return Outcome(next, events)
    }

    fun overload(world: AbyssWorld): Outcome {
        if (world.over || world.filaments.isEmpty() || world.energy < OVERLOAD_COST) return Outcome(world)
        val segments = world.filaments.map { it.segment }
        val (hit, spared) = world.enemies.partition { enemy ->
            canBeCut(world, enemy.copy(shieldedMs = 0L)) && segments.any {
                Geometry.distanceToSegment(enemy.position, it) <= OVERLOAD_RADIUS + enemy.kind.radius
            }
        }
        val bursts = segments.mapIndexed { index, segment ->
            Burst(segment.start, world.elapsedMs, BurstKind.OVERLOAD, seedFor(world, index))
        } + hit.map { Burst(it.position, world.elapsedMs, BurstKind.CUT, it.id.toInt()) }
        val next = world.copy(
            energy = world.energy - OVERLOAD_COST,
            enemies = spared,
            filaments = emptyList(),
            stroke = if (world.drawing) world.stroke.takeLast(1) else emptyList(),
            projectiles = world.projectiles.filterNot { projectile ->
                segments.any { Geometry.distanceToSegment(projectile.position, it) <= OVERLOAD_RADIUS }
            },
            bursts = world.bursts + bursts,
            kills = world.kills + hit.size,
        )
        return Outcome(next, listOf(AbyssEvent.Overloaded(hit.size)))
    }

    fun tick(world: AbyssWorld, dtMs: Long, shieldAngle: Float?, random: Random): Outcome {
        if (world.over) return Outcome(world)
        val events = mutableListOf<AbyssEvent>()
        var next = world.copy(elapsedMs = world.elapsedMs + dtMs)
        next = advanceWave(next, dtMs, random, events)
        next = moveEnemies(next, dtMs)
        next = moveProjectiles(next, dtMs, shieldAngle, events)
        next = cutAlong(next, next.filaments.map { it.segment }, events)
        next = strikeCore(next, events)
        next = next.copy(
            filaments = next.filaments.filter { next.elapsedMs - it.bornAtMs < FILAMENT_LIFETIME_MS },
            bursts = next.bursts.filter { next.elapsedMs - it.bornAtMs < burstLifetimeMs(it.kind) },
        )
        next = when {
            next.uvActive -> {
                val energy = (next.energy - UV_DRAIN_PER_SECOND * dtMs / 1_000f).coerceAtLeast(0f)
                next.copy(energy = energy, uvActive = energy > 0f)
            }
            next.drawing -> next
            else -> next.copy(energy = rechargeEnergy(next.energy, dtMs))
        }
        if (next.over) {
            next = next.copy(drawing = false, uvActive = false, stroke = emptyList())
            events += AbyssEvent.GameOver
        }
        return Outcome(next, events)
    }

    fun rechargeEnergy(energy: Float, dtMs: Long): Float =
        (energy + ENERGY_RECHARGE_PER_SECOND * dtMs / 1_000f).coerceAtMost(1f)

    private fun advanceWave(world: AbyssWorld, dtMs: Long, random: Random, events: MutableList<AbyssEvent>): AbyssWorld {
        val wave = world.wave
        if (wave.pending.isEmpty()) {
            if (world.enemies.isNotEmpty()) return world
            val remaining = wave.breakMs - dtMs
            if (remaining > 0) return world.copy(wave = wave.copy(breakMs = remaining))
            val started = Waves.start(wave.number + 1, random)
            events += AbyssEvent.WaveStarted(started.number)
            return world.copy(wave = started)
        }
        val cooldown = wave.spawnCooldownMs - dtMs
        if (cooldown > 0) return world.copy(wave = wave.copy(spawnCooldownMs = cooldown))
        val kind = wave.pending.first()
        val rest = wave.pending.drop(1)
        val enemy = Enemy(
            id = world.nextId,
            kind = kind,
            position = Waves.spawnPoint(world.arena, random),
            speed = kind.speed * Waves.speedMultiplier(wave.number),
        )
        val portal = Burst(enemy.position, world.elapsedMs, BurstKind.PORTAL, enemy.id.toInt())
        return world.copy(
            enemies = world.enemies + enemy,
            bursts = world.bursts + portal,
            nextId = world.nextId + 1,
            wave = wave.copy(
                pending = rest,
                spawnCooldownMs = Waves.spawnIntervalMs(wave.number),
                breakMs = if (rest.isEmpty()) Waves.BREAK_MS else 0L,
            ),
        )
    }

    private fun moveEnemies(world: AbyssWorld, dtMs: Long): AbyssWorld {
        val seconds = dtMs / 1_000f
        val core = world.core.center
        var nextId = world.nextId
        val projectiles = mutableListOf<Projectile>()
        val enemies = world.enemies.map { enemy ->
            val toCore = core - enemy.position
            val direction = toCore.normalized()
            val heading = atan2(direction.y, direction.x)
            val shielded = (enemy.shieldedMs - dtMs).coerceAtLeast(0L)
            if (enemy.kind == EnemyKind.SHOOTER && toCore.length() <= SHOOTER_RANGE) {
                val cooldown = enemy.fireCooldownMs - dtMs
                if (cooldown <= 0) {
                    projectiles += Projectile(
                        id = nextId++,
                        position = enemy.position + direction * (enemy.kind.radius + PROJECTILE_RADIUS),
                        velocity = direction * PROJECTILE_SPEED,
                    )
                    enemy.copy(heading = heading, fireCooldownMs = SHOOTER_FIRE_INTERVAL_MS, shieldedMs = shielded)
                } else {
                    enemy.copy(heading = heading, fireCooldownMs = cooldown, shieldedMs = shielded)
                }
            } else {
                val step = minOf(enemy.speed * seconds, toCore.length())
                enemy.copy(position = enemy.position + direction * step, heading = heading, shieldedMs = shielded)
            }
        }
        return world.copy(enemies = enemies, projectiles = world.projectiles + projectiles, nextId = nextId)
    }

    private fun moveProjectiles(
        world: AbyssWorld,
        dtMs: Long,
        shieldAngle: Float?,
        events: MutableList<AbyssEvent>,
    ): AbyssWorld {
        val seconds = dtMs / 1_000f
        val core = world.core
        val segments = world.filaments.map { it.segment }
        var integrity = core.integrity
        var enemies = world.enemies
        val bursts = mutableListOf<Burst>()
        var kills = 0
        val survivors = world.projectiles.mapNotNull { projectile ->
            var moved = projectile.copy(position = projectile.position + projectile.velocity * seconds)
            if (shieldAngle != null && !moved.reflected && crossesShield(projectile.position, moved.position, core.center, shieldAngle)) {
                val normal = (moved.position - core.center).normalized()
                val bounced = Geometry.reflect(moved.velocity, normal)
                moved = moved.copy(
                    position = core.center + normal * SHIELD_RADIUS,
                    velocity = bounced,
                    reflected = true,
                )
                events += AbyssEvent.Reflected
            }
            when {
                !world.arena.contains(moved.position, margin = 0.1f) -> null
                !moved.reflected && moved.position.distanceTo(core.center) <= core.radius + PROJECTILE_RADIUS -> {
                    integrity -= PROJECTILE_DAMAGE
                    bursts += Burst(moved.position, world.elapsedMs, BurstKind.CORE, moved.id.toInt())
                    events += AbyssEvent.CoreHit(integrity.coerceAtLeast(0f))
                    null
                }
                !moved.reflected && segments.any { Geometry.segmentHitsCircle(it, moved.position, PROJECTILE_RADIUS) } -> null
                moved.reflected -> {
                    val target = enemies.firstOrNull {
                        (!it.kind.phantom || world.uvActive) &&
                            it.position.distanceTo(moved.position) <= it.kind.radius + PROJECTILE_RADIUS
                    }
                    if (target == null) {
                        moved
                    } else {
                        enemies = enemies.filterNot { it.id == target.id }
                        kills++
                        bursts += Burst(target.position, world.elapsedMs, BurstKind.CUT, target.id.toInt())
                        events += AbyssEvent.Cut(target.position, target.kind, killed = true)
                        null
                    }
                }
                else -> moved
            }
        }
        return world.copy(
            projectiles = survivors,
            enemies = enemies,
            core = core.copy(integrity = integrity.coerceAtLeast(0f)),
            bursts = world.bursts + bursts,
            kills = world.kills + kills,
        )
    }

    private fun crossesShield(from: Point, to: Point, core: Point, shieldAngle: Float): Boolean {
        val before = from.distanceTo(core)
        val after = to.distanceTo(core)
        if (before < SHIELD_RADIUS || after > SHIELD_RADIUS) return false
        val angle = atan2(to.y - core.y, to.x - core.x)
        return Geometry.angleDistance(angle, shieldAngle) <= SHIELD_HALF_SPAN
    }

    private fun cutAlong(world: AbyssWorld, segments: List<Segment>, events: MutableList<AbyssEvent>): AbyssWorld {
        if (segments.isEmpty()) return world
        val bursts = mutableListOf<Burst>()
        var kills = 0
        val enemies = world.enemies.mapNotNull { enemy ->
            val touched = canBeCut(world, enemy) &&
                segments.any { Geometry.segmentHitsCircle(it, enemy.position, enemy.kind.radius) }
            if (!touched) return@mapNotNull enemy
            val health = enemy.health - 1
            bursts += Burst(enemy.position, world.elapsedMs, BurstKind.CUT, enemy.id.toInt() + health)
            events += AbyssEvent.Cut(enemy.position, enemy.kind, killed = health <= 0)
            if (health <= 0) {
                kills++
                null
            } else {
                enemy.copy(health = health, shieldedMs = HIT_SHIELD_MS)
            }
        }
        return world.copy(enemies = enemies, bursts = world.bursts + bursts, kills = world.kills + kills)
    }

    private fun closeCage(world: AbyssWorld, loop: List<Point>, events: MutableList<AbyssEvent>): AbyssWorld {
        val (caught, free) = world.enemies.partition { Geometry.containsPoint(loop, it.position) }
        val center = Point(loop.map { it.x }.average().toFloat(), loop.map { it.y }.average().toFloat())
        events += AbyssEvent.CageClosed(caught.size, center)
        val bursts = caught.map { Burst(it.position, world.elapsedMs, BurstKind.CUT, it.id.toInt()) } +
            Burst(center, world.elapsedMs, BurstKind.CAGE, seedFor(world, caught.size), value = caught.size)
        return world.copy(
            enemies = free,
            projectiles = world.projectiles.filterNot { Geometry.containsPoint(loop, it.position) },
            bursts = world.bursts + bursts,
            energy = (world.energy + caught.size * CAGE_KILL_REFUND).coerceAtMost(1f),
            kills = world.kills + caught.size,
            bestCombo = maxOf(world.bestCombo, caught.size),
        )
    }

    private fun strikeCore(world: AbyssWorld, events: MutableList<AbyssEvent>): AbyssWorld {
        val core = world.core
        val (arrived, walking) = world.enemies.partition {
            it.position.distanceTo(core.center) <= core.radius + it.kind.radius
        }
        if (arrived.isEmpty()) return world
        val integrity = (core.integrity - arrived.sumOf { it.kind.coreDamage.toDouble() }.toFloat()).coerceAtLeast(0f)
        events += AbyssEvent.CoreHit(integrity)
        return world.copy(
            enemies = walking,
            core = core.copy(integrity = integrity),
            bursts = world.bursts + arrived.map { Burst(it.position, world.elapsedMs, BurstKind.CORE, it.id.toInt()) },
        )
    }

    private fun seedFor(world: AbyssWorld, salt: Int): Int = (world.elapsedMs.toInt() * 31) xor salt
}
