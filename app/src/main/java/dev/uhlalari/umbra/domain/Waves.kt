package dev.uhlalari.umbra.domain

import kotlin.random.Random

object Waves {
    const val BREAK_MS = 2_500L

    fun composition(number: Int): List<EnemyKind> {
        if (number <= 0) return emptyList()
        return buildList {
            repeat(3 + 2 * number) { add(EnemyKind.CRAWLER) }
            if (number >= 2) repeat(number / 2) { add(EnemyKind.ARMORED) }
            if (number >= 3) repeat((number - 1) / 2) { add(EnemyKind.SHOOTER) }
            if (number >= 3) repeat((number - 1) / 2) { add(EnemyKind.PHANTOM) }
            if (number >= 5) repeat((number - 3) / 2) { add(EnemyKind.CRYSTAL) }
        }
    }

    fun spawnIntervalMs(number: Int): Long = (1_300L - 90L * (number - 1)).coerceAtLeast(320L)

    fun speedMultiplier(number: Int): Float = 1f + 0.07f * (number - 1).coerceAtLeast(0)

    const val CORNER_SPREAD = 0.08f

    fun spawnPoint(arena: Arena, random: Random): Point {
        val along = random.nextFloat() * CORNER_SPREAD
        val horizontal = random.nextBoolean()
        val x = if (horizontal) along else 0f
        val y = if (horizontal) 0f else along
        return when (random.nextInt(4)) {
            0 -> Point(x, y)
            1 -> Point(arena.width - x, y)
            2 -> Point(arena.width - x, arena.height - y)
            else -> Point(x, arena.height - y)
        }
    }

    fun start(number: Int, random: Random): WaveState = WaveState(
        number = number,
        pending = composition(number).shuffled(random),
        spawnCooldownMs = 0L,
        breakMs = 0L,
    )
}
