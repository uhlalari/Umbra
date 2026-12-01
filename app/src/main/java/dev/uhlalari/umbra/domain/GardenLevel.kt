package dev.uhlalari.umbra.domain

object GardenLevel {

    fun artifacts(collected: Set<ArtifactKind> = emptySet()): List<Artifact> = listOf(
        Artifact(ArtifactKind.HAT, Point(0.22f, 0.34f), Visibility.NORMAL),
        Artifact(ArtifactKind.LANTERN, Point(0.80f, 0.26f), Visibility.NORMAL),
        Artifact(ArtifactKind.MUSHROOM, Point(0.76f, 0.64f), Visibility.UV),
        Artifact(ArtifactKind.SCROLL, Point(0.20f, 0.74f), Visibility.UV),
        Artifact(ArtifactKind.KEY, Point(0.84f, 0.86f), Visibility.NORMAL),
        Artifact(ArtifactKind.CHEST, Point(0.50f, 0.54f), Visibility.NORMAL),
    ).map { it.copy(collected = it.kind in collected && it.kind != ArtifactKind.CHEST) }

    fun gnomes(): List<Gnome> = listOf(
        Gnome(GnomeKind.WISE, Point(0.34f, 0.46f)),
        Gnome(GnomeKind.CYBER, Point(0.66f, 0.40f)),
    )
}
