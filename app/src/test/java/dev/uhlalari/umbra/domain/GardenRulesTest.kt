package dev.uhlalari.umbra.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GardenRulesTest {

    private val viewport = Viewport(1000f, 2000f)
    private val artifacts = GardenLevel.artifacts()

    private fun at(kind: ArtifactKind) = viewport.toPx(artifacts.first { it.kind == kind }.position)

    @Test
    fun `focus picks artifact under stylus`() {
        assertEquals(ArtifactKind.HAT, GardenRules.focusedArtifact(artifacts, at(ArtifactKind.HAT), viewport, false))
    }

    @Test
    fun `focus ignores far artifacts`() {
        assertNull(GardenRules.focusedArtifact(artifacts, Point(0f, 0f), viewport, false))
    }

    @Test
    fun `uv artifact needs uv light`() {
        val mushroom = at(ArtifactKind.MUSHROOM)
        assertNull(GardenRules.focusedArtifact(artifacts, mushroom, viewport, uvActive = false))
        assertEquals(ArtifactKind.MUSHROOM, GardenRules.focusedArtifact(artifacts, mushroom, viewport, uvActive = true))
    }

    @Test
    fun `collected artifact is not focused`() {
        val collected = GardenLevel.artifacts(collected = setOf(ArtifactKind.HAT))
        assertNull(GardenRules.focusedArtifact(collected, at(ArtifactKind.HAT), viewport, false))
    }

    @Test
    fun `proximity is one on top of gnome and zero far away`() {
        val wise = at(ArtifactKind.GNOME_WISE)
        assertEquals(1f, GardenRules.gnomeProximity(artifacts, wise, viewport), 0.001f)
        assertEquals(0f, GardenRules.gnomeProximity(artifacts, Point(0f, 2000f), viewport), 0.001f)
        assertEquals(0f, GardenRules.gnomeProximity(emptyList(), wise, viewport), 0.001f)
    }

    @Test
    fun `found gnomes stop the heartbeat`() {
        val found = GardenLevel.artifacts(collected = setOf(ArtifactKind.GNOME_WISE, ArtifactKind.GNOME_CYBER))
        assertEquals(0f, GardenRules.gnomeProximity(found, at(ArtifactKind.GNOME_WISE), viewport), 0.001f)
    }

    @Test
    fun `items do not trigger heartbeat`() {
        val itemsOnly = artifacts.filterNot { it.kind.isGnome }
        assertEquals(0f, GardenRules.gnomeProximity(itemsOnly, at(ArtifactKind.HAT), viewport), 0.001f)
    }

    @Test
    fun `gnome can be focused`() {
        assertEquals(ArtifactKind.GNOME_CYBER, GardenRules.focusedArtifact(artifacts, at(ArtifactKind.GNOME_CYBER), viewport, false))
    }

    @Test
    fun `last artifact clears level`() {
        val almost = GardenLevel.artifacts(collected = ArtifactKind.entries.toSet() - ArtifactKind.KEY)
        val result = GardenRules.collect(almost, ArtifactKind.KEY)
        assertTrue(result is CollectResult.LevelCleared)
        assertTrue(result.artifacts.all { it.collected })
    }

    @Test
    fun `collect marks only target`() {
        val result = GardenRules.collect(artifacts, ArtifactKind.KEY) as CollectResult.Collected
        assertEquals(listOf(ArtifactKind.KEY), result.artifacts.filter { it.collected }.map { it.kind })
    }

    @Test
    fun `uv hint only near hidden uv artifact`() {
        val mushroom = at(ArtifactKind.MUSHROOM)
        assertTrue(GardenRules.hiddenUvNearby(artifacts, mushroom, viewport))
        assertFalse(GardenRules.hiddenUvNearby(artifacts, Point(0f, 0f), viewport))
        val collected = GardenLevel.artifacts(collected = setOf(ArtifactKind.MUSHROOM, ArtifactKind.SCROLL))
        assertFalse(GardenRules.hiddenUvNearby(collected, mushroom, viewport))
    }

    @Test
    fun `beam radius reacts to uv and boost`() {
        assertEquals(34f, GardenRules.beamRadius(100f, uvActive = false, boosted = false), 0.01f)
        assertEquals(28f, GardenRules.beamRadius(100f, uvActive = true, boosted = false), 0.01f)
        assertEquals(42.5f, GardenRules.beamRadius(100f, uvActive = false, boosted = true), 0.01f)
    }

    @Test
    fun `upright stylus keeps round beam on tip`() {
        val beam = GardenRules.beamShape(Point(100f, 100f), radius = 50f, tilt = 0f, orientation = 1f)
        assertEquals(Point(100f, 100f), beam.center)
        assertEquals(50f, beam.radiusAlong, 0.001f)
        assertEquals(50f, beam.radiusAcross, 0.001f)
    }

    @Test
    fun `tilted stylus stretches beam toward orientation`() {
        val flat = (Math.PI / 2).toFloat()
        val up = GardenRules.beamShape(Point(100f, 100f), radius = 50f, tilt = flat, orientation = 0f)
        assertEquals(100f, up.center.x, 0.001f)
        assertEquals(55f, up.center.y, 0.001f)
        assertEquals(120f, up.radiusAlong, 0.001f)
        assertEquals(72.5f, up.radiusAcross, 0.001f)
        assertEquals(0f, up.rotationDegrees, 0.001f)

        val right = GardenRules.beamShape(Point(100f, 100f), radius = 50f, tilt = flat, orientation = flat)
        assertEquals(145f, right.center.x, 0.001f)
        assertEquals(100f, right.center.y, 0.001f)
        assertEquals(90f, right.rotationDegrees, 0.001f)
    }

    @Test
    fun `tilt beyond flat is clamped`() {
        val beam = GardenRules.beamShape(Point(0f, 0f), radius = 50f, tilt = 10f, orientation = 0f)
        assertEquals(120f, beam.radiusAlong, 0.001f)
    }

    @Test
    fun `battery drains faster with uv`() {
        assertEquals(0.9f, GardenRules.drainBattery(1f, 0.1f, uvActive = false, elapsedMs = 1_000L), 0.0001f)
        assertEquals(0.8f, GardenRules.drainBattery(1f, 0.1f, uvActive = true, elapsedMs = 1_000L), 0.0001f)
        assertEquals(0f, GardenRules.drainBattery(0.05f, 0.1f, uvActive = true, elapsedMs = 1_000L), 0.0001f)
    }

    @Test
    fun `battery recharges up to full`() {
        assertEquals(0.12f, GardenRules.rechargeBattery(0f, 1_000L), 0.0001f)
        assertEquals(1f, GardenRules.rechargeBattery(0.95f, 1_000L), 0.0001f)
    }

    @Test
    fun `levels cycle and get harder`() {
        assertEquals(3, GardenLevel.count)
        assertEquals(1, GardenLevel.next(0))
        assertEquals(0, GardenLevel.next(GardenLevel.count - 1))
        assertTrue(GardenLevel.batteryDrainPerSecond(2) > GardenLevel.batteryDrainPerSecond(0))
        assertNotEquals(GardenLevel.artifacts(0), GardenLevel.artifacts(1))
        assertEquals(GardenLevel.artifacts(2), GardenLevel.artifacts(99))
    }

    @Test
    fun `every level hides all artifacts and gnomes`() {
        repeat(GardenLevel.count) { level ->
            assertEquals(ArtifactKind.entries.toSet(), GardenLevel.artifacts(level).map { it.kind }.toSet())
            val uv = GardenLevel.artifacts(level).filter { it.visibility == Visibility.UV }.map { it.kind }
            assertEquals(setOf(ArtifactKind.MUSHROOM, ArtifactKind.SCROLL), uv.toSet())
        }
    }

    @Test
    fun `heartbeat speeds up near gnome`() {
        assertEquals(700L, GardenRules.heartbeatIntervalMs(0f))
        assertEquals(250L, GardenRules.heartbeatIntervalMs(1f))
        assertEquals(250L, GardenRules.heartbeatIntervalMs(5f))
    }

    @Test
    fun `level restores collected artifacts`() {
        val restored = GardenLevel.artifacts(collected = setOf(ArtifactKind.HAT))
        assertEquals(listOf(ArtifactKind.HAT), restored.filter { it.collected }.map { it.kind })
    }
}
