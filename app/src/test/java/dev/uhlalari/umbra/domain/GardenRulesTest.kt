package dev.uhlalari.umbra.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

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
        val collected = GardenLevel.artifacts(setOf(ArtifactKind.HAT))
        assertNull(GardenRules.focusedArtifact(collected, at(ArtifactKind.HAT), viewport, false))
    }

    @Test
    fun `proximity is one on top of gnome and zero far away`() {
        val gnomes = GardenLevel.gnomes()
        val wise = viewport.toPx(gnomes.first { it.kind == GnomeKind.WISE }.position)
        assertEquals(1f, GardenRules.gnomeProximity(gnomes, wise, viewport), 0.001f)
        assertEquals(0f, GardenRules.gnomeProximity(gnomes, Point(0f, 2000f), viewport), 0.001f)
        assertEquals(0f, GardenRules.gnomeProximity(emptyList(), wise, viewport), 0.001f)
    }

    @Test
    fun `lit gnome only inside lit radius`() {
        val gnomes = GardenLevel.gnomes()
        val cyber = viewport.toPx(gnomes.first { it.kind == GnomeKind.CYBER }.position)
        assertEquals(GnomeKind.CYBER, GardenRules.litGnome(gnomes, cyber, viewport)?.kind)
        assertNull(GardenRules.litGnome(gnomes, Point(cyber.x + 200f, cyber.y), viewport))
    }

    @Test
    fun `chest stays locked without key`() {
        assertEquals(CollectResult.ChestLocked, GardenRules.collect(artifacts, ArtifactKind.CHEST))
    }

    @Test
    fun `chest opens with key`() {
        val withKey = GardenLevel.artifacts(setOf(ArtifactKind.KEY))
        val result = GardenRules.collect(withKey, ArtifactKind.CHEST)
        assertTrue(result is CollectResult.ChestOpened)
        assertTrue((result as CollectResult.ChestOpened).artifacts.first { it.kind == ArtifactKind.CHEST }.collected)
    }

    @Test
    fun `collect marks only target`() {
        val result = GardenRules.collect(artifacts, ArtifactKind.KEY) as CollectResult.Collected
        assertEquals(listOf(ArtifactKind.KEY), result.artifacts.filter { it.collected }.map { it.kind })
    }

    @Test
    fun `flee spot stays in garden and away from light`() {
        val random = Random(42)
        val avoid = Point(0.5f, 0.5f)
        repeat(200) {
            val spot = GardenRules.fleeSpot(random, avoid)
            assertTrue(spot.x in 0.12f..0.88f && spot.y in 0.22f..0.85f)
            assertTrue(spot.distanceTo(avoid) >= 0.3f)
        }
    }

    @Test
    fun `flee falls back to mirrored spot`() {
        val alwaysSameSpot = object : Random() {
            override fun nextBits(bitCount: Int) = 0
            override fun nextFloat() = 0.5f
        }
        val avoid = Point(0.5f, 0.535f)
        val spot = GardenRules.fleeSpot(alwaysSameSpot, avoid)
        assertEquals(0.5f, spot.x, 0.001f)
        assertEquals(0.465f, spot.y, 0.001f)
    }

    @Test
    fun `beam radius reacts to uv boost and drain`() {
        assertEquals(34f, GardenRules.beamRadius(100f, uvActive = false, boosted = false, drained = false), 0.01f)
        assertEquals(28f, GardenRules.beamRadius(100f, uvActive = true, boosted = false, drained = false), 0.01f)
        assertEquals(42.5f, GardenRules.beamRadius(100f, uvActive = false, boosted = true, drained = false), 0.01f)
        assertEquals(18.7f, GardenRules.beamRadius(100f, uvActive = false, boosted = false, drained = true), 0.01f)
    }

    @Test
    fun `heartbeat speeds up near gnome`() {
        assertEquals(700L, GardenRules.heartbeatIntervalMs(0f))
        assertEquals(250L, GardenRules.heartbeatIntervalMs(1f))
        assertEquals(250L, GardenRules.heartbeatIntervalMs(5f))
    }

    @Test
    fun `level restores collected except chest`() {
        val restored = GardenLevel.artifacts(setOf(ArtifactKind.HAT, ArtifactKind.CHEST))
        assertEquals(listOf(ArtifactKind.HAT), restored.filter { it.collected }.map { it.kind })
    }
}
