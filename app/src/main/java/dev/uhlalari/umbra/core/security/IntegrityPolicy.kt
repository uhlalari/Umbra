package dev.uhlalari.umbra.core.security

data class IntegritySignals(
    val debuggable: Boolean,
    val debuggerAttached: Boolean,
    val emulator: Boolean,
    val hookingFramework: Boolean,
    val signatureSha256: String?,
)

object IntegrityPolicy {

    fun isTrusted(signals: IntegritySignals, expectedSignatureSha256: String, enforce: Boolean): Boolean {
        if (!enforce) return true
        val expected = expectedSignatureSha256.normalizedHash()
        val actual = signals.signatureSha256?.normalizedHash()
        return !signals.debuggable &&
            !signals.debuggerAttached &&
            !signals.emulator &&
            !signals.hookingFramework &&
            expected.isNotEmpty() &&
            actual == expected
    }

    private fun String.normalizedHash() = replace(":", "").trim().lowercase()
}
