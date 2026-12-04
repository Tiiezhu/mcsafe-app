package com.mca.app

import android.os.Debug
import java.io.File

/**
 * Best-effort anti-reversing check (v1.4.0, trimmed v1.5.3).
 *
 * This is a deterrent, not a guarantee: any check shipped in public
 * source can be patched out by a determined attacker. The audit
 * (v1.5.3, R5) removed the root/emulator checks — rooted or emulated
 * devices are common among legitimate users, and the results were
 * only ever shown as a warning nobody acted on.
 *
 * Kept: debugger attached (release builds only) -> refuse to run,
 * because a debugger attached to a release build is never normal use.
 */
object SecurityChecks {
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
}
