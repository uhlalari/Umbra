package dev.uhlalari.umbra.core.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import java.io.File
import java.security.MessageDigest

object IntegrityGuard {

    private val hookMarkers = listOf("frida", "xposed", "lsposed", "substrate")

    fun collect(context: Context): IntegritySignals = IntegritySignals(
        debuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0,
        debuggerAttached = Debug.isDebuggerConnected() || Debug.waitingForDebugger(),
        emulator = looksLikeEmulator(),
        hookingFramework = hasHookingFramework(),
        signatureSha256 = signatureSha256(context),
    )

    private fun signatureSha256(context: Context): String? = runCatching {
        val info = packageInfo(context)
        val signingInfo = info.signingInfo ?: return null
        if (signingInfo.hasMultipleSigners()) return null
        val certificate = signingInfo.apkContentsSigners.singleOrNull() ?: return null
        MessageDigest.getInstance("SHA-256")
            .digest(certificate.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }.getOrNull()

    private fun packageInfo(context: Context): PackageInfo {
        val manager = context.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            manager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
            )
        } else {
            manager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        }
    }

    private fun looksLikeEmulator(): Boolean =
        Build.FINGERPRINT.startsWith("generic") ||
            Build.FINGERPRINT.startsWith("unknown") ||
            Build.MODEL.contains("google_sdk") ||
            Build.MODEL.contains("Emulator") ||
            Build.MODEL.contains("Android SDK built for") ||
            Build.HARDWARE.contains("goldfish") ||
            Build.HARDWARE.contains("ranchu") ||
            Build.PRODUCT.contains("sdk_gphone")

    private fun hasHookingFramework(): Boolean = runCatching {
        File("/proc/self/maps").useLines { lines ->
            lines.any { line -> hookMarkers.any { line.contains(it, ignoreCase = true) } }
        }
    }.getOrDefault(false)
}
