package dev.uhlalari.umbra.data

import dev.uhlalari.umbra.core.security.PayloadCipher
import dev.uhlalari.umbra.domain.Records
import dev.uhlalari.umbra.domain.RecordsStore
import java.io.File

class EncryptedRecordsStore(
    private val file: File,
    private val cipher: PayloadCipher,
) : RecordsStore {

    @Synchronized
    override fun load(): Records {
        if (!file.exists()) return Records()
        return try {
            decode(cipher.decrypt(file.readBytes()).toString(Charsets.UTF_8))
        } catch (corrupted: Exception) {
            file.delete()
            Records()
        }
    }

    @Synchronized
    override fun save(records: Records) {
        val temp = File(file.parentFile, "${file.name}.tmp")
        temp.writeBytes(cipher.encrypt(encode(records).toByteArray(Charsets.UTF_8)))
        if (!temp.renameTo(file)) {
            temp.delete()
            error("Could not persist records")
        }
    }

    private fun encode(records: Records): String {
        val muted = if (records.muted) "1" else "0"
        return "$VERSION;$muted;${records.bestSurvivalMs};${records.bestCageCombo};${records.bestWave}"
    }

    private fun decode(raw: String): Records {
        val parts = raw.split(";")
        require(parts.size >= 2) { "Unknown save format" }
        val muted = when (parts[1]) {
            "0" -> false
            "1" -> true
            else -> throw IllegalArgumentException("Invalid mute flag")
        }
        if (parts[0] == LEGACY_VERSION) return Records(muted = muted)
        require(parts.size == 5 && parts[0] == VERSION) { "Unknown save format" }
        val survival = parts[2].toLong()
        val combo = parts[3].toInt()
        val wave = parts[4].toInt()
        require(survival >= 0 && combo >= 0 && wave >= 0) { "Invalid record" }
        return Records(muted = muted, bestSurvivalMs = survival, bestCageCombo = combo, bestWave = wave)
    }

    private companion object {
        const val VERSION = "v3"
        const val LEGACY_VERSION = "v2"
    }
}
