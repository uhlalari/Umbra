package dev.uhlalari.umbra.data

import dev.uhlalari.umbra.core.security.PayloadCipher
import dev.uhlalari.umbra.domain.ArtifactKind
import dev.uhlalari.umbra.domain.Progress
import dev.uhlalari.umbra.domain.ProgressStore
import java.io.File

class EncryptedProgressStore(
    private val file: File,
    private val cipher: PayloadCipher,
) : ProgressStore {

    @Synchronized
    override fun load(): Progress {
        if (!file.exists()) return Progress()
        return try {
            decode(cipher.decrypt(file.readBytes()).toString(Charsets.UTF_8))
        } catch (corrupted: Exception) {
            file.delete()
            Progress()
        }
    }

    @Synchronized
    override fun save(progress: Progress) {
        val temp = File(file.parentFile, "${file.name}.tmp")
        temp.writeBytes(cipher.encrypt(encode(progress).toByteArray(Charsets.UTF_8)))
        if (!temp.renameTo(file)) {
            temp.delete()
            error("Could not persist progress")
        }
    }

    private fun encode(progress: Progress): String {
        val muted = if (progress.muted) "1" else "0"
        val collected = progress.collected.sorted().joinToString(",") { it.name }
        val best = progress.bestTimes.toSortedMap().entries.joinToString(",") { (level, ms) -> "$level:$ms" }
        return "$VERSION;$muted;${progress.level};$collected;$best"
    }

    private fun decode(raw: String): Progress {
        val parts = raw.split(";")
        require(parts.size == 5 && parts[0] == VERSION) { "Unknown save format" }
        require(parts[1] == "0" || parts[1] == "1") { "Invalid mute flag" }
        val level = parts[2].toInt()
        require(level >= 0) { "Invalid level" }
        val collected = parts[3]
            .split(",")
            .filter { it.isNotEmpty() }
            .map { ArtifactKind.valueOf(it) }
            .toSet()
        val bestTimes = parts[4]
            .split(",")
            .filter { it.isNotEmpty() }
            .associate { entry ->
                val (savedLevel, millis) = entry.split(":").also { require(it.size == 2) { "Invalid record" } }
                savedLevel.toInt() to millis.toLong().also { require(it > 0) { "Invalid time" } }
            }
        return Progress(collected = collected, muted = parts[1] == "1", level = level, bestTimes = bestTimes)
    }

    private companion object {
        const val VERSION = "v2"
    }
}
