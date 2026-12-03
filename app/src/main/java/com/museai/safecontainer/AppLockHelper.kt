package com.museai.safecontainer

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Kunci aplikasi (v1.0.8). Verifikasi dilakukan sepenuhnya oleh
 * sistem Android (BiometricPrompt): sidik jari, wajah, atau
 * PIN/pola/password perangkat. Aplikasi ini tidak pernah membaca,
 * menyimpan, atau mengirim data biometrik apa pun — yang diterima
 * hanyalah hasil "berhasil / gagal" dari sistem.
 */
object AppLockHelper {
    private val ALLOWED_AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

    /** True bila perangkat bisa memverifikasi (biometrik terdaftar ATAU PIN/pola/password aktif). */
    fun canAuthenticate(context: Context): Boolean {
        return BiometricManager.from(context)
            .canAuthenticate(ALLOWED_AUTHENTICATORS) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    /**
     * Tampilkan prompt sistem. onResult(true) = terverifikasi,
     * onResult(false) = gagal / dibatalkan pengguna.
     * Catatan: dengan DEVICE_CREDENTIAL, setNegativeButtonText tidak
     * boleh diisi — sistem menyediakan tombol batalnya sendiri.
     */
    fun prompt(
        activity: FragmentActivity,
        onResult: (Boolean) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(
                    result: BiometricPrompt.AuthenticationResult
                ) {
                    onResult(true)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onResult(false)
                }

                override fun onAuthenticationFailed() {
                    // Tetap di prompt: pengguna boleh mencoba lagi.
                }
            }
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Buka muse.ai clone app")
            .setSubtitle("Verifikasi sidik jari atau PIN perangkat")
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            .build()
        prompt.authenticate(promptInfo)
    }
}
