package com.mca.app

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.mca.app.ui.AppLanguage
import com.mca.app.ui.AppStrings
import com.mca.app.ui.appStringsFor
import java.util.Locale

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

    // v1.5.0 — pass 2: prompt strings from the same AppStrings
    // table as the UI (language pref, AUTO = device locale, fallback
    // Indonesian) — never hardcoded here.
    private fun stringsFor(context: Context): AppStrings {
        val code = runCatching { AccountRepository(context).getLanguageCode() }
            .getOrDefault(AppLanguage.AUTO.code)
        val language = AppLanguage.fromCode(code)
        val resolved = when (language) {
            AppLanguage.AUTO ->
                AppLanguage.fromDeviceLocale(Locale.getDefault().toLanguageTag())
                    ?: AppLanguage.ID
            else -> language
        }
        return appStringsFor(resolved)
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
        val s = stringsFor(activity)
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(s.lock.lockPromptTitle)
            .setSubtitle(s.lock.lockPromptSubtitle)
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            .build()
        prompt.authenticate(promptInfo)
    }
}
