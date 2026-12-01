package dev.uhlalari.umbra.core.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IntegrityPolicyTest {

    private val hash = "ab12cd34"
    private val clean = IntegritySignals(
        debuggable = false,
        debuggerAttached = false,
        emulator = false,
        hookingFramework = false,
        signatureSha256 = hash,
    )

    @Test
    fun `not enforced always trusts`() {
        assertTrue(IntegrityPolicy.isTrusted(clean.copy(emulator = true, signatureSha256 = null), "", enforce = false))
    }

    @Test
    fun `clean signals with matching signature are trusted`() {
        assertTrue(IntegrityPolicy.isTrusted(clean, "AB:12:CD:34", enforce = true))
    }

    @Test
    fun `any hostile signal blocks`() {
        listOf(
            clean.copy(debuggable = true),
            clean.copy(debuggerAttached = true),
            clean.copy(emulator = true),
            clean.copy(hookingFramework = true),
        ).forEach { assertFalse(IntegrityPolicy.isTrusted(it, hash, enforce = true)) }
    }

    @Test
    fun `wrong or missing signature blocks`() {
        assertFalse(IntegrityPolicy.isTrusted(clean.copy(signatureSha256 = "ffff"), hash, enforce = true))
        assertFalse(IntegrityPolicy.isTrusted(clean.copy(signatureSha256 = null), hash, enforce = true))
    }

    @Test
    fun `missing expected signature fails closed`() {
        assertFalse(IntegrityPolicy.isTrusted(clean, "", enforce = true))
        assertFalse(IntegrityPolicy.isTrusted(clean.copy(signatureSha256 = ""), " ", enforce = true))
    }
}
