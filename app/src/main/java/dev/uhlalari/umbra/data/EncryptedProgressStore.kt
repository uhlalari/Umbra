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
        return "$VERSION;$muted;$collected"
    }

    private fun decode(raw: String): Progress {
        val parts = raw.split(";")
        require(parts.size == 3 && parts[0] == VERSION) { "Unknown save format" }
        require(parts[1] == "0" || parts[1] == "1") { "Invalid mute flag" }
        val collected = parts[2]
            .split(",")
            .filter { it.isNotEmpty() }
            .map { ArtifactKind.valueOf(it) }
            .toSet()
        return Progress(collected = collected, muted = parts[1] == "1")
    }

    private companion object {
        const val VERSION = "v1"
    }
}
