package dev.uhlalari.umbra.domain

data class LevelLayout(
    val artifacts: Map<ArtifactKind, Point>,
    val batteryDrainPerSecond: Float,
)

object GardenLevel {

    private val uvOnly = setOf(ArtifactKind.MUSHROOM, ArtifactKind.SCROLL)

    private val layouts = listOf(
        LevelLayout(
            artifacts = mapOf(
                ArtifactKind.HAT to Point(0.22f, 0.34f),
                ArtifactKind.LANTERN to Point(0.80f, 0.26f),
                ArtifactKind.MUSHROOM to Point(0.76f, 0.64f),
                ArtifactKind.SCROLL to Point(0.20f, 0.74f),
                ArtifactKind.KEY to Point(0.84f, 0.86f),
                ArtifactKind.GNOME_WISE to Point(0.34f, 0.46f),
                ArtifactKind.GNOME_CYBER to Point(0.66f, 0.40f),
            ),
            batteryDrainPerSecond = 1f / 45f,
        ),
        LevelLayout(
            artifacts = mapOf(
                ArtifactKind.HAT to Point(0.78f, 0.70f),
                ArtifactKind.LANTERN to Point(0.18f, 0.58f),
                ArtifactKind.MUSHROOM to Point(0.30f, 0.28f),
                ArtifactKind.SCROLL to Point(0.82f, 0.42f),
                ArtifactKind.KEY to Point(0.14f, 0.88f),
                ArtifactKind.GNOME_WISE to Point(0.70f, 0.82f),
                ArtifactKind.GNOME_CYBER to Point(0.36f, 0.64f),
            ),
            batteryDrainPerSecond = 1f / 35f,
        ),
        LevelLayout(
            artifacts = mapOf(
                ArtifactKind.HAT to Point(0.50f, 0.84f),
                ArtifactKind.LANTERN to Point(0.86f, 0.56f),
                ArtifactKind.MUSHROOM to Point(0.16f, 0.46f),
                ArtifactKind.SCROLL to Point(0.62f, 0.70f),
                ArtifactKind.KEY to Point(0.40f, 0.24f),
                ArtifactKind.GNOME_WISE to Point(0.80f, 0.30f),
                ArtifactKind.GNOME_CYBER to Point(0.48f, 0.52f),
            ),
            batteryDrainPerSecond = 1f / 28f,
        ),
    )

    val count: Int get() = layouts.size

    fun artifacts(level: Int = 0, collected: Set<ArtifactKind> = emptySet()): List<Artifact> =
        layout(level).artifacts.map { (kind, position) ->
            Artifact(
                kind = kind,
                position = position,
                visibility = if (kind in uvOnly) Visibility.UV else Visibility.NORMAL,
                collected = kind in collected,
            )
        }

    fun batteryDrainPerSecond(level: Int): Float = layout(level).batteryDrainPerSecond

    fun next(level: Int): Int = (level + 1) % count

    private fun layout(level: Int) = layouts[level.coerceIn(0, count - 1)]
}
