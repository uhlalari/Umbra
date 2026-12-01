package dev.uhlalari.umbra.data

import dev.uhlalari.umbra.core.security.PayloadCipher
import dev.uhlalari.umbra.domain.ArtifactKind
import dev.uhlalari.umbra.domain.Progress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.security.GeneralSecurityException

class EncryptedProgressStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val cipher = object : PayloadCipher {
        override fun encrypt(plain: ByteArray) = byteArrayOf(MAGIC) + plain.map { (it.toInt() xor 0x5A).toByte() }
        override fun decrypt(sealed: ByteArray): ByteArray {
            if (sealed.firstOrNull() != MAGIC) throw GeneralSecurityException("tampered")
            return sealed.drop(1).map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
        }
    }

    private fun store() = EncryptedProgressStore(folder.root.resolve("save.bin"), cipher)

    @Test
    fun `missing file loads empty progress`() {
        assertEquals(Progress(), store().load())
    }

    @Test
    fun `save and load round trip`() {
        val progress = Progress(
            collected = setOf(ArtifactKind.KEY, ArtifactKind.HAT),
            muted = true,
            level = 2,
            bestTimes = mapOf(0 to 42_000L, 1 to 65_500L),
        )
        store().save(progress)
        assertEquals(progress, store().load())
    }

    @Test
    fun `empty collection round trip`() {
        store().save(Progress(muted = false))
        assertEquals(Progress(), store().load())
    }

    @Test
    fun `file on disk is not plain text`() {
        store().save(Progress(setOf(ArtifactKind.KEY)))
        val raw = folder.root.resolve("save.bin").readBytes().toString(Charsets.UTF_8)
        assertFalse(raw.contains("KEY"))
        assertFalse(folder.root.resolve("save.bin.tmp").exists())
    }

    @Test
    fun `tampered file resets and is deleted`() {
        val file = folder.root.resolve("save.bin")
        store().save(Progress(setOf(ArtifactKind.KEY)))
        file.writeBytes(byteArrayOf(9, 9, 9))
        assertEquals(Progress(), store().load())
        assertFalse(file.exists())
    }

    @Test
    fun `unknown format resets`() {
        val file = folder.root.resolve("save.bin")
        file.writeBytes(cipher.encrypt("v1;1;KEY".toByteArray()))
        assertEquals(Progress(), store().load())
        assertFalse(file.exists())
    }

    @Test
    fun `unknown artifact resets`() {
        val file = folder.root.resolve("save.bin")
        file.writeBytes(cipher.encrypt("v2;0;0;DRAGON;".toByteArray()))
        assertEquals(Progress(), store().load())
    }

    @Test
    fun `invalid mute flag resets`() {
        val file = folder.root.resolve("save.bin")
        file.writeBytes(cipher.encrypt("v2;2;0;;".toByteArray()))
        assertEquals(Progress(), store().load())
    }

    @Test
    fun `invalid level or record resets`() {
        val file = folder.root.resolve("save.bin")
        listOf("v2;0;-1;;", "v2;0;0;;0:0", "v2;0;0;;0", "v2;0;x;;").forEach { raw ->
            file.writeBytes(cipher.encrypt(raw.toByteArray()))
            assertEquals(Progress(), store().load())
        }
    }

    @Test
    fun `save overwrites previous progress`() {
        val store = store()
        store.save(Progress(setOf(ArtifactKind.HAT)))
        val first = folder.root.resolve("save.bin").readBytes()
        store.save(Progress(setOf(ArtifactKind.HAT, ArtifactKind.KEY)))
        assertNotEquals(first.toList(), folder.root.resolve("save.bin").readBytes().toList())
        assertTrue(store.load().collected.contains(ArtifactKind.KEY))
    }

    private companion object {
        const val MAGIC: Byte = 0x7F
    }
}
