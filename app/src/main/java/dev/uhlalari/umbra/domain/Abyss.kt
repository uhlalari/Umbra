package dev.uhlalari.umbra.domain

data class Arena(val width: Float, val height: Float) {
    val center: Point get() = Point(width / 2f, height / 2f)

    fun contains(point: Point, margin: Float = 0f): Boolean =
        point.x >= -margin && point.y >= -margin && point.x <= width + margin && point.y <= height + margin
}

enum class EnemyKind(
    val radius: Float,
    val speed: Float,
    val coreDamage: Float,
    val health: Int,
    val cuttable: Boolean,
    val phantom: Boolean = false,
) {
    CRAWLER(radius = 0.028f, speed = 0.20f, coreDamage = 0.10f, health = 1, cuttable = true),
    ARMORED(radius = 0.045f, speed = 0.075f, coreDamage = 0.25f, health = 1, cuttable = false),
    SHOOTER(radius = 0.036f, speed = 0.11f, coreDamage = 0.15f, health = 1, cuttable = true),
    CRYSTAL(radius = 0.050f, speed = 0.06f, coreDamage = 0.30f, health = 3, cuttable = true),
    PHANTOM(radius = 0.030f, speed = 0.14f, coreDamage = 0.12f, health = 1, cuttable = true, phantom = true),
}

data class Enemy(
    val id: Long,
    val kind: EnemyKind,
    val position: Point,
    val speed: Float = kind.speed,
    val health: Int = kind.health,
    val heading: Float = 0f,
    val fireCooldownMs: Long = AbyssRules.SHOOTER_FIRST_SHOT_MS,
    val shieldedMs: Long = 0L,
)

data class Projectile(
    val id: Long,
    val position: Point,
    val velocity: Point,
    val reflected: Boolean = false,
)

data class Filament(val segment: Segment, val bornAtMs: Long)

enum class BurstKind { CUT, CAGE, OVERLOAD, CORE, PORTAL }

data class Burst(val center: Point, val bornAtMs: Long, val kind: BurstKind, val seed: Int, val value: Int = 0)

data class Core(val center: Point, val integrity: Float = 1f) {
    val radius: Float get() = AbyssRules.CORE_RADIUS
}

data class WaveState(
    val number: Int = 0,
    val pending: List<EnemyKind> = emptyList(),
    val spawnCooldownMs: Long = 0L,
    val breakMs: Long = AbyssRules.FIRST_WAVE_DELAY_MS,
)

data class AbyssWorld(
    val arena: Arena,
    val core: Core = Core(arena.center),
    val enemies: List<Enemy> = emptyList(),
    val projectiles: List<Projectile> = emptyList(),
    val filaments: List<Filament> = emptyList(),
    val bursts: List<Burst> = emptyList(),
    val stroke: List<Point> = emptyList(),
    val drawing: Boolean = false,
    val uvActive: Boolean = false,
    val energy: Float = 1f,
    val wave: WaveState = WaveState(),
    val elapsedMs: Long = 0L,
    val nextId: Long = 1L,
    val bestCombo: Int = 0,
    val kills: Int = 0,
) {
    val over: Boolean get() = core.integrity <= 0f
}

sealed interface AbyssEvent {
    data class Cut(val position: Point, val kind: EnemyKind, val killed: Boolean) : AbyssEvent
    data class CageClosed(val kills: Int, val center: Point) : AbyssEvent
    data class Overloaded(val kills: Int) : AbyssEvent
    data object Reflected : AbyssEvent
    data class CoreHit(val integrity: Float) : AbyssEvent
    data class WaveStarted(val number: Int) : AbyssEvent
    data object GameOver : AbyssEvent
}

data class Outcome(val world: AbyssWorld, val events: List<AbyssEvent> = emptyList())

data class Records(
    val muted: Boolean = false,
    val bestSurvivalMs: Long = 0L,
    val bestCageCombo: Int = 0,
    val bestWave: Int = 0,
) {
    fun merge(survivalMs: Long, cageCombo: Int, wave: Int): Records = copy(
        bestSurvivalMs = maxOf(bestSurvivalMs, survivalMs),
        bestCageCombo = maxOf(bestCageCombo, cageCombo),
        bestWave = maxOf(bestWave, wave),
    )
}

interface RecordsStore {
    fun load(): Records
    fun save(records: Records)
}
