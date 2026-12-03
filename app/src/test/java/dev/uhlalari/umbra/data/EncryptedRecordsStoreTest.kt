package dev.uhlalari.umbra.data

import dev.uhlalari.umbra.core.security.PayloadCipher
import dev.uhlalari.umbra.domain.Records
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.security.GeneralSecurityException

class EncryptedRecordsStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val cipher = object : PayloadCipher {
        override fun encrypt(plain: ByteArray) = byteArrayOf(MAGIC) + plain.map { (it.toInt() xor 0x5A).toByte() }
        override fun decrypt(sealed: ByteArray): ByteArray {
            if (sealed.firstOrNull() != MAGIC) throw GeneralSecurityException("tampered")
            return sealed.drop(1).map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
        }
    }

    private val file get() = folder.root.resolve("save.bin")

    private fun store() = EncryptedRecordsStore(file, cipher)

    private fun writeRaw(raw: String) = file.writeBytes(cipher.encrypt(raw.toByteArray()))

    @Test
    fun `missing file loads empty records`() {
        assertEquals(Records(), store().load())
    }

    @Test
    fun `save and load round trip`() {
        val records = Records(muted = true, bestSurvivalMs = 183_400L, bestCageCombo = 7, bestWave = 9)
        store().save(records)
        assertEquals(records, store().load())
    }

    @Test
    fun `file on disk is not plain text`() {
        store().save(Records(bestSurvivalMs = 123_456L))
        val raw = file.readBytes().toString(Charsets.UTF_8)
        assertFalse(raw.contains("123456"))
        assertFalse(folder.root.resolve("save.bin.tmp").exists())
    }

    @Test
    fun `tampered file resets and is deleted`() {
        store().save(Records(bestWave = 3))
        file.writeBytes(byteArrayOf(9, 9, 9))
        assertEquals(Records(), store().load())
        assertFalse(file.exists())
    }

    @Test
    fun `garden save keeps only the sound preference`() {
        writeRaw("v2;1;2;KEY,HAT;0:42000")
        assertEquals(Records(muted = true), store().load())
    }

    @Test
    fun `invalid content resets`() {
        listOf("v9;0;1;1;1", "v3;2;1;1;1", "v3;0;-1;0;0", "v3;0;0;x;0", "v3;0;0;0", "v3", "v2;x").forEach { raw ->
            writeRaw(raw)
            assertEquals(raw, Records(), store().load())
            assertFalse(raw, file.exists())
        }
    }

    @Test
    fun `save overwrites previous records`() {
        val store = store()
        store.save(Records(bestWave = 1))
        val first = file.readBytes()
        store.save(Records(bestWave = 2))
        assertNotEquals(first.toList(), file.readBytes().toList())
        assertEquals(2, store.load().bestWave)
    }

    private companion object {
        const val MAGIC: Byte = 0x7F
    }
}
