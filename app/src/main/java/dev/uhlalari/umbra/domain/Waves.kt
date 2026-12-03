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
            if (number >= 5) repeat((number - 3) / 2) { add(EnemyKind.CRYSTAL) }
        }
    }

    fun spawnIntervalMs(number: Int): Long = (1_300L - 90L * (number - 1)).coerceAtLeast(320L)

    fun speedMultiplier(number: Int): Float = 1f + 0.07f * (number - 1).coerceAtLeast(0)

    fun spawnPoint(arena: Arena, random: Random): Point {
        val perimeter = 2f * (arena.width + arena.height)
        var position = random.nextFloat() * perimeter
        if (position < arena.width) return Point(position, 0f)
        position -= arena.width
        if (position < arena.height) return Point(arena.width, position)
        position -= arena.height
        if (position < arena.width) return Point(arena.width - position, arena.height)
        position -= arena.width
        return Point(0f, arena.height - position)
    }

    fun start(number: Int, random: Random): WaveState = WaveState(
        number = number,
        pending = composition(number).shuffled(random),
        spawnCooldownMs = 0L,
        breakMs = 0L,
    )
}
