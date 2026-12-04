package com.mca.app

import android.os.Build
import android.os.Debug
import java.io.File

/**
 * Best-effort anti-reversing / environment checks (v1.4.0).
 *
 * These are deterrents, not guarantees: any check shipped in public
 * source can be patched out by a determined attacker, and rooted or
 * emulated devices are common among legitimate users. That is why
 * the results are used as follows:
 * - debugger attached (release builds only) -> refuse to run, because
 *   a debugger attached to a release build is never normal use;
 * - rooted / emulator -> shown as a warning in Monitor and Settings,
 *   never a block.
 */
data class SecurityStatus(
    val debuggerAttached: Boolean = false,
    val rooted: Boolean = false,
    val emulator: Boolean = false
)

object SecurityChecks {
    fun collect(): SecurityStatus = SecurityStatus(
        debuggerAttached = isDebuggerAttached(),
        rooted = isRooted(),
        emulator = isEmulator()
    )

    fun isDebuggerAttached(): Boolean {
        if (Debug.isDebuggerConnected() || Debug.waitingForDebugger()) return true
        // /proc/self/status TracerPid != 0 means something traces us
        // (Linux ptrace check; works on Android the same way).
        return runCatching {
            File("/proc/self/status").useLines { lines ->
                lines.firstOrNull { it.startsWith("TracerPid:") }
                    ?.substringAfter(":")?.trim()?.toIntOrNull() ?: 0
            } != 0
        }.getOrDefault(false)
    }

    fun isRooted(): Boolean {
        if (Build.TAGS?.contains("test-keys") == true) return true
        val suPaths = listOf(
            "/system/bin/su", "/system/xbin/su", "/sbin/su",
            "/system/sd/xbin/su", "/data/local/xbin/su",
            "/data/local/bin/su", "/system/bin/.ext/.su"
        )
        if (suPaths.any { File(it).exists() }) return true
        return runCatching {
            Runtime.getRuntime().exec(arrayOf("which", "su"))
                .inputStream.bufferedReader().readLine() != null
        }.getOrDefault(false)
    }

    fun isEmulator(): Boolean {
        val fp = Build.FINGERPRINT ?: ""
        val model = Build.MODEL ?: ""
        val manufacturer = Build.MANUFACTURER ?: ""
        val product = Build.PRODUCT ?: ""
        return fp.startsWith("generic") ||
            fp.startsWith("unknown") ||
            model.contains("google_sdk") ||
            model.contains("Emulator") ||
            model.contains("Android SDK") ||
            manufacturer.contains("Genymotion") ||
            product.contains("sdk") ||
            product.contains("google_sdk") ||
            product.contains("sdk_google") ||
            product.contains("vbox86p")
    }
}
