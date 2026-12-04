package com.mca.app

import android.content.Context
import com.mca.app.ui.AppLanguage
import com.mca.app.ui.AppStrings
import com.mca.app.ui.appStringsFor
import java.util.Locale
import com.mca.app.ui.AccentPreset
import com.mca.app.ui.AccountStats
import com.mca.app.ui.AccountStatus
import com.mca.app.ui.AppAccent
import com.mca.app.ui.AppLanguage
import com.mca.app.ui.DailyActivityPoint
import com.mca.app.ui.MuseAccount
import com.mca.app.ui.MuseUsageQuota
import com.mca.app.ui.ThemeMode
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Local persistence only. Stored fields are limited to label, status,
 * quota percentages and generic counts. Chat content, message text,
 * tokens and cookies are never written here.
 */
class AccountRepository(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // v1.5.0 — pass 2: stored "Belum dibuka" default follows the app
    // language. (The field itself is legacy: nothing renders it — the
    // UI shows lastOpenedAt via s.lastOpened instead.)
    private fun stringsFor(): AppStrings {
        val language = AppLanguage.fromCode(getLanguageCode())
        val resolved = when (language) {
            AppLanguage.AUTO ->
                AppLanguage.fromDeviceLocale(Locale.getDefault().toLanguageTag())
                    ?: AppLanguage.ID
            else -> language
        }
        return appStringsFor(resolved)
    }

    fun loadAccounts(): List<MuseAccount> {
        if (!prefs.contains(KEY_ACCOUNTS)) {
            val initial = listOf(
                MuseAccount(
                    id = "muse_profile_1",
                    label = "Muse 1",
                    status = AccountStatus.NEW,
                    accentId = AccentPreset.TEAL.id,
                    lastOpenedText = stringsFor().neverOpened
                )
            )
            saveAccounts(initial)
            return initial
        }
        // S3: bila JSON utama korup, JANGAN kembalikan list kosong yang
        // lalu tertimpa saat save berikutnya (daftar akun hilang).
        // Coba cadangan terakhir yang baik, lalu pulihkan yang utama.
        parseAccounts(prefs.getString(KEY_ACCOUNTS, null))?.let { return it }
        parseAccounts(prefs.getString(KEY_ACCOUNTS_BACKUP, null))?.let { good ->
            saveAccounts(good)
            return good
        }
        return emptyList()
    }

    // Mengurai JSON akun; null bila korup (bukan list kosong).
    private fun parseAccounts(raw: String?): List<MuseAccount>? {
        if (raw == null) return null
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val status = AccountStatus.entries
                        .firstOrNull { it.name == obj.optString("status", AccountStatus.NEW.name) }
                        ?: AccountStatus.NEW
                    add(
                        MuseAccount(
                            id = obj.getString("id"),
                            label = obj.getString("label"),
                            status = status,
                            accentId = obj.optString("accentId", AccentPreset.TEAL.id),
                            lastOpenedText = obj.optString("lastOpenedText", stringsFor().neverOpened),
                            // v1.5.0: field baru — akun lama tanpanya memakai default.
                            note = obj.optString("note", "").take(80),
                            sleeping = obj.optBoolean("sleeping", false),
                            // R2: targetUrl selalu muse.ai — nilai tersimpan
                            // diabaikan supaya prefs yang dirusak tidak bisa
                            // mengarahkan WebView sesi ke host phishing.
                            targetUrl = MuseAccount.MUSE_BASE_URL,
                            openCount = obj.optInt("openCount", 0),
                            totalSessionSeconds = obj.optLong("totalSessionSeconds", 0L),
                            lastOpenedEpochMs = obj.optLong("lastOpenedEpochMs", 0L),
                            vmState = obj.optString("vmState", "").takeIf { it.isNotBlank() },
                            vmName = obj.optString("vmName", "").takeIf { it.isNotBlank() },
                            sessionExpired = obj.optBoolean("sessionExpired", false),
                            unreadCount = obj.optInt("unreadCount", 0).coerceIn(0, 99),
                            pendingApprovalsCount = obj.optInt("pendingApprovalsCount", 0).coerceIn(0, 99),
                            scheduledTasks = obj.optJSONArray("scheduledTasks")?.let { arr ->
                                buildList(arr.length()) {
                                    for (j in 0 until arr.length()) {
                                        val item = arr.optString(j, "").trim().take(80)
                                        if (item.isNotEmpty()) add(item)
                                    }
                                }
                            } ?: emptyList(),
                            usageQuota = obj.optJSONObject("usageQuota")?.let { q ->
                                MuseUsageQuota(
                                    planName = q.optString("planName", "").take(40),
                                    weeklyUsedPercent = q.optInt("weeklyUsedPercent", -1)
                                        .takeIf { it in 0..100 },
                                    weeklyResetText = q.optString("weeklyResetText", "").take(40),
                                    additionalUsedPercent = q.optInt("additionalUsedPercent", -1)
                                        .takeIf { it in 0..100 },
                                    additionalLeftText = q.optString("additionalLeftText", "").take(40),
                                    additionalPermanent = q.optBoolean("additionalPermanent", false),
                                    syncedAtEpochMs = q.optLong("syncedAtEpochMs", 0L),
                                    syncedAtText = q.optString("syncedAtText", "").take(40)
                                )
                            }
                        )
                    )
                }
            }
        }.getOrNull()
    }

    fun saveAccounts(accounts: List<MuseAccount>) {
        // S3: simpan salinan terakhir yang baik sebagai cadangan SEBELUM
        // menimpa — tapi hanya bila isi sekarang masih bisa diurai,
        // supaya cadangan tidak ikut tertimpa data korup.
        prefs.getString(KEY_ACCOUNTS, null)?.let { current ->
            if (parseAccounts(current) != null) {
                prefs.edit().putString(KEY_ACCOUNTS_BACKUP, current).apply()
            }
        }
        val array = JSONArray()
        accounts.forEach { account ->
            array.put(
                JSONObject().apply {
                    put("id", account.id)
                    put("label", account.label.take(40))
                    put("status", account.status.name)
                    put("accentId", account.accentId)
                    put("lastOpenedText", account.lastOpenedText)
                    if (account.note.isNotBlank()) put("note", account.note.take(80))
                    if (account.sleeping) put("sleeping", true)
                    put("targetUrl", account.targetUrl)
                    put("openCount", account.openCount)
                    put("totalSessionSeconds", account.totalSessionSeconds)
                    put("lastOpenedEpochMs", account.lastOpenedEpochMs)
                    if (!account.vmState.isNullOrBlank()) put("vmState", account.vmState)
                    if (!account.vmName.isNullOrBlank()) put("vmName", account.vmName)
                    put("sessionExpired", account.sessionExpired)
                    put("unreadCount", account.unreadCount)
                    put("pendingApprovalsCount", account.pendingApprovalsCount)
                    if (account.scheduledTasks.isNotEmpty()) {
                        put("scheduledTasks", JSONArray(account.scheduledTasks))
                    }
                    account.usageQuota?.let { quota ->
                        put(
                            "usageQuota",
                            JSONObject().apply {
                                put("planName", quota.planName)
                                quota.weeklyUsedPercent?.let { put("weeklyUsedPercent", it) }
                                put("weeklyResetText", quota.weeklyResetText)
                                quota.additionalUsedPercent?.let { put("additionalUsedPercent", it) }
                                put("additionalLeftText", quota.additionalLeftText)
                                put("additionalPermanent", quota.additionalPermanent)
                                put("syncedAtEpochMs", quota.syncedAtEpochMs)
                                put("syncedAtText", quota.syncedAtText)
                            }
                        )
                    }
                }
            )
        }
        prefs.edit().putString(KEY_ACCOUNTS, array.toString()).apply()
    }

    fun recordDailyOpen() {
        val keyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val todayKey = keyFormat.format(Date())
        val map = loadDailyMap().toMutableMap()
        map[todayKey] = (map[todayKey] ?: 0) + 1
        val validKeys = recentDayKeys(14).toSet()
        val trimmed = JSONObject()
        map.filterKeys { it in validKeys }.forEach { (k, v) -> trimmed.put(k, v) }
        prefs.edit().putString(KEY_DAILY_OPENS, trimmed.toString()).apply()
    }

    fun loadRecentDailyActivity(days: Int = 7): List<DailyActivityPoint> {
        val map = loadDailyMap()
        val keyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val labelFormat = SimpleDateFormat("EE", Locale("id", "ID"))
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -(days - 1))
        return buildList(days) {
            repeat(days) {
                val date = cal.time
                add(
                    DailyActivityPoint(
                        dayLabel = labelFormat.format(date).replace(".", "").take(3),
                        count = map[keyFormat.format(date)] ?: 0
                    )
                )
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
        }
    }

    private fun loadDailyMap(): Map<String, Int> {
        val raw = prefs.getString(KEY_DAILY_OPENS, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    put(key, obj.optInt(key, 0))
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun recentDayKeys(days: Int): List<String> {
        val keyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -(days - 1))
        return buildList(days) {
            repeat(days) {
                add(keyFormat.format(cal.time))
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
        }
    }

    fun nextSuggestedLabel(accounts: List<MuseAccount>): String {
        val existing = accounts.map { it.label.trim().lowercase(Locale.ROOT) }.toSet()
        var index = 1
        while (existing.contains("muse $index")) index++
        return "Muse $index"
    }

    fun newProfileId(): String =
        "muse_${UUID.randomUUID().toString().replace("-", "").take(12)}"

    fun formatOpenedTimestamp(): String {
        val formatter = SimpleDateFormat("dd MMM, HH:mm", Locale("id", "ID"))
        return "Dibuka ${formatter.format(Date())}"
    }

    fun formatSyncTimestamp(): String {
        val formatter = SimpleDateFormat("dd MMM, HH:mm", Locale("id", "ID"))
        return formatter.format(Date())
    }

    // ---- Kunci aplikasi (v1.0.8) ----
    // Hanya flag on/off. Sidik jari / PIN tidak pernah disimpan di sini;
    // verifikasi dilakukan sistem Android (BiometricPrompt).
    fun isAppLockEnabled(): Boolean = prefs.getBoolean(KEY_APP_LOCK, false)

    fun setAppLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_APP_LOCK, enabled).apply()
    }

    // ---- Peringatan kuota menipis (v1.0.8) ----
    // Persen terakhir yang sudah diperingatkan, per akun dan per jenis
    // kuota ("weekly"/"additional"). Dipakai agar notifikasi tidak
    // berulang pada angka yang sama; naik lagi tiap +5%.
    fun lastQuotaWarnedPercent(accountId: String, kind: String): Int? {
        val value = prefs.getInt(KEY_QUOTA_WARNED_PREFIX + accountId + "_" + kind, -1)
        return value.takeIf { it in 0..100 }
    }

    fun setQuotaWarnedPercent(accountId: String, kind: String, percent: Int) {
        prefs.edit()
            .putInt(KEY_QUOTA_WARNED_PREFIX + accountId + "_" + kind, percent.coerceIn(0, 100))
            .apply()
    }

    // ---- Ekspor / impor daftar akun (v1.0.8) ----
    // HANYA nama + warna aksen yang diekspor. Id profil dibuat baru
    // saat impor, dan sesi login TIDAK ikut — akun impor harus login
    // ulang. Tidak ada cookie, token, kuota, atau isi chat di file ini.
    fun exportAccountsJson(accounts: List<MuseAccount>): String {
        val array = JSONArray()
        accounts.forEach { account ->
            array.put(
                JSONObject().apply {
                    put("label", account.label.take(40))
                    put("accentId", account.accentId)
                }
            )
        }
        return array.toString()
    }

    fun parseImportedAccounts(json: String): List<Pair<String, String>> {
        return runCatching {
            val array = JSONArray(json)
            // S3: maks 100 akun per impor.
            buildList(minOf(array.length(), 100)) {
                for (i in 0 until minOf(array.length(), 100)) {
                    val obj = array.getJSONObject(i)
                    val label = obj.optString("label", "").trim().take(40)
                    if (label.isEmpty()) continue
                    val accentId = obj.optString("accentId", AccentPreset.TEAL.id)
                        .takeIf { id -> AccentPreset.entries.any { it.id == id } }
                        ?: AccentPreset.TEAL.id
                    add(label to accentId)
                }
            }
        }.getOrDefault(emptyList())
    }

    // ---- Hapus semua data (v1.0.8) ----
    // Menghapus SELURUH isi SharedPreferences aplikasi ini: akun,
    // aktivitas harian, flag kunci, dan catatan peringatan kuota.
    // Profil WebView (cookie/storage) dihapus terpisah oleh pemanggil.
    fun clearAll() {
        prefs.edit().clear().apply()
    }

    // ---- Statistik per akun & Sleep (v1.5.0) ----
    // Kunci stats_<id>_opens / stats_<id>_last terpisah dari JSON akun,
    // supaya daftar akun lama (tanpa statistik) tetap terbaca.
    fun recordAccountOpen(id: String) {
        val opensKey = "stats_${id}_opens"
        val lastKey = "stats_${id}_last"
        prefs.edit()
            .putInt(opensKey, prefs.getInt(opensKey, 0) + 1)
            .putLong(lastKey, System.currentTimeMillis())
            .apply()
    }

    fun getAccountStats(id: String): AccountStats? {
        val opens = prefs.getInt("stats_${id}_opens", 0)
        val lastOpenedAt = prefs.getLong("stats_${id}_last", 0L)
        return if (opens == 0 && lastOpenedAt == 0L) null
        else AccountStats(opens = opens, lastOpenedAt = lastOpenedAt)
    }

    fun setAccountSleeping(id: String, sleeping: Boolean) {
        val updated = loadAccounts().map { account ->
            if (account.id == id) account.copy(sleeping = sleeping) else account
        }
        saveAccounts(updated)
    }

    // ---- Pengaturan (v1.4.0) ----
    // Disimpan di file prefs YANG SAMA dengan akun (PREFS_NAME tidak
    // pernah diubah — mengganti nama file akan menghapus akun user).
    fun getThemeMode(): String =
        prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.code) ?: ThemeMode.SYSTEM.code

    fun setThemeMode(code: String) {
        prefs.edit().putString(KEY_THEME_MODE, code).apply()
    }

    fun getLanguageCode(): String =
        prefs.getString(KEY_LANGUAGE, AppLanguage.AUTO.code) ?: AppLanguage.AUTO.code

    fun setLanguageCode(code: String) {
        prefs.edit().putString(KEY_LANGUAGE, code).apply()
    }

    fun getAppAccentId(): String =
        prefs.getString(KEY_APP_ACCENT, AppAccent.BLUE.id) ?: AppAccent.BLUE.id

    fun setAppAccentId(id: String) {
        prefs.edit().putString(KEY_APP_ACCENT, id).apply()
    }

    fun isCompactDensity(): Boolean = prefs.getBoolean(KEY_COMPACT_DENSITY, true)

    fun setCompactDensity(compact: Boolean) {
        prefs.edit().putBoolean(KEY_COMPACT_DENSITY, compact).apply()
    }

    fun isMascotAnimationEnabled(): Boolean =
        prefs.getBoolean(KEY_MASCOT_ANIMATION, true)

    fun setMascotAnimationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MASCOT_ANIMATION, enabled).apply()
    }

    companion object {
        private const val PREFS_NAME = "muse_multi_safe_accounts"
        private const val KEY_ACCOUNTS = "accounts_json"
        private const val KEY_ACCOUNTS_BACKUP = "accounts_json_backup"
        private const val KEY_DAILY_OPENS = "daily_opens_json"
        private const val KEY_APP_LOCK = "app_lock_enabled"
        private const val KEY_QUOTA_WARNED_PREFIX = "quota_warned_"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_APP_ACCENT = "app_accent"
        private const val KEY_COMPACT_DENSITY = "compact_density"
        private const val KEY_MASCOT_ANIMATION = "mascot_animation"
    }
}
