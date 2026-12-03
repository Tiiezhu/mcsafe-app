# SECURITY-AUDIT.md — Muse Multi Safe 1.0.0-safe

Tanggal audit: 2026-12-03 (WIB). Metode: pemindaian statis source
dengan pola yang sama seperti audit APK sebelumnya
(`apk-redteam-pipeline` Stage 3: grep URL/secret, manifest, izin).
Tidak ada APK yang diaudit — tidak ada build yang berhasil di VM
ini (lihat §4).

## 1. Hasil grep (perintah persis, output diringkas)

### URL

```
grep -rnoE "https?://[A-Za-z0-9./_-]+" app/src/main --include="*.kt"
```

Hanya 3 kemunculan, semuanya `https://muse.ai`:

- `SafeWebViewManager.kt` (target URL WebView)
- `TelemetryCollector.kt` (komentar probe HEAD)
- `Models.kt` (`MUSE_BASE_URL`)

Tidak ada URL lain, tidak ada IP, tidak ada domain pihak ketiga.

### `http://` (cleartext)

```
grep -rn "http://" app/src/main
```

5 kemunculan — **semuanya deklarasi namespace XML**
`xmlns:android="http://schemas.android.com/apk/res/android"` di
manifest dan file drawable/mipmap. Bukan URL yang di-fetch.
Tidak ada pemanggilan jaringan `http://` di kode Kotlin.

### Secret / API key

```
grep -rnE "AIza|AKIA|ghp_|ghs_|glpat-|xox[baprs]-|sk-live|sk-ant-|eyJ[A-Za-z0-9_-]+\.|client_secret|api_key|406cd44" app/src/main build.gradle.kts app/build.gradle.kts
```

**Tidak ada temuan.** Khususnya: tidak ada fallback action ID
`406cd44…` dari versi asli di mana pun di source ini.

### Tracker / library jaringan

```
grep -rniE "firebase|crashlytics|sentry|mixpanel|amplitude|okhttp|retrofit|facebook|exoplayer" app/src/main app/build.gradle.kts
```

Satu-satunya hit adalah **komentar** di `app/build.gradle.kts`
yang menjelaskan dependensi tersebut sengaja TIDAK dipakai.
Tidak ada dependensi semacam itu di `dependencies {}`.
Satu-satunya API jaringan: `HttpURLConnection` (probe HEAD ke
`muse.ai`) + WebView.

### JavascriptInterface

6 method, semuanya generik:

| Method | Argumen | Mengembalikan |
|---|---|---|
| `onUsageParsed` | JSON kuota + `isManual` | — (menyimpan persentase) |
| `onSyncFailed` | — | — |
| `onSessionStatus` | `vmState`, `vmName`, `expired` | — |
| `onIncomingMessage` | — (tanpa argumen) | — |
| `onApprovalsUpdated` | `count: Int` (di-clamp 0–99) | — |
| `onScheduledTasksUpdated` | JSON judul tugas | — |

Tidak ada method yang mengembalikan cookie/token/isi chat.

### Pola terlarang dari versi asli

```
grep -n "window.fetch =|window.Notification|406cd44|__museSyncUsageNow|MuseContainerBridge" SafeWebViewManager.kt
```

**Tidak ada temuan.** Bridge bernama `SafeContainerBridge`,
JS bernama `__safeSyncUsageNow`.

## 2. Manifest & hardening — terverifikasi di source

- Izin: `INTERNET`, `POST_NOTIFICATIONS` saja.
- `allowBackup=false`, `usesCleartextTraffic=false`.
- Exported: hanya `MainActivity` (launcher).
- WebView: `allowFileAccess=false`, `allowContentAccess=false`,
  third-party cookies `false`, `mediaPlaybackRequiresUserGesture=true`,
  `mixedContentMode=MIXED_CONTENT_NEVER_ALLOW`, `databaseEnabled=false`.
- Download: skema `https` saja; header `Cookie` hanya bila host
  persis `muse.ai`.
- `shouldOverrideUrlLoading`: hanya host persis `muse.ai` yang
  tinggal di WebView; host lain dibuka di browser luar.
- `proguard-rules.pro` memuat `-keep class com.museai.safecontainer.**`.
- `.gitignore` mengecualikan `keystore/`, `keystore.properties`,
  `*.jks`, `*.apk`, `*.aab`. Tidak ada file kredensial di repo
  (dicek: `find` tidak menunjukkan file `.jks` / `.apk` /
  `keystore.properties` — hanya `keystore.properties.example`).

## 3. Review model uncensored (Inferway)

- **Inferway `inferway/qwen3.8-27b-uncensored`**, 1 panggilan,
  781 token total, 2026-12-03. Review desain keamanan, 7 temuan:
  1. Discovery action id tanpa fallback = single point of failure
     → **diterima sebagai trade-off yang disengaja**; kegagalan
     sync terlihat via `onSyncFailed`, dicatat di SECURITY.md.
  2. Race injeksi JS sebelum hydrasi → dicatat sebagai
     keterbatasan; mitigasi: injeksi di `onPageFinished` +
     injeksi ulang saat sync manual, guard `window.SafeContainerBridge`.
  3. `vmName` membocorkan info infra → **risiko rendah**:
     nama VM hanya tampil untuk pemilik akun sendiri, tidak
     dikirim ke mana pun.
  4. Validasi hostname kurang ketat (subdomain) →
     **DIPERBAIKI**: `isMuseHost` sekarang hanya host persis
     `muse.ai`; JS sudah memeriksa `hostname === 'muse.ai'`.
  5. Third-party cookies off bisa mengganggu state Next.js →
     dicatat; cookie sesi adalah first-party sehingga login
     tidak terpengaruh.
  6. Tanpa certificate pinning → dicatat sebagai keterbatasan
     di SECURITY.md; pinning opsional via
     `network_security_config.xml`.
  7. Isolasi profil via ProfileStore → bridge hanya menyimpan
     `accountId` (string) dan callback per akun; tidak ada data
     antar-profil yang dibagikan.

- **MegaSeek `deepseek-v4.1-flash`**: diminta 2x untuk menulis
  `SafeWebViewManager` / JS kuota. **Keduanya timeout setelah
  120 detik tanpa jawaban (exit 1)** — output-nya TIDAK dipakai.
  Kode di repo ini ditulis clean-room oleh Muse Spark dari
  spesifikasi fitur, bukan dari output model tersebut.

## 4. Status build — GAGAL DI VM INI (bukan karena kode)

```
$ ls gradlew            → No such file or directory
$ java -version         → java: command not found
$ echo $ANDROID_HOME    → (kosong)
```

VM ini tidak punya JDK, Android SDK, `sdkmanager`, maupun
`gradle`. Karena itu `./gradlew assembleDebug` **tidak bisa
dijalankan di sini dan TIDAK diklaim berhasil**. Selain itu repo
ini sengaja tidak menyertakan `gradlew` / `gradle-wrapper.jar`
(binary yang tidak bisa diaudit); cara membuatnya ada di README
(`gradle wrapper --gradle-version 8.10.2` atau sync Android Studio).

**Tidak ada APK yang dihasilkan, tidak ada APK yang di-scan, dan
tidak ada perbandingan APK-vs-source yang bisa dilakukan sampai
ada build yang berhasil.** Langkah selanjutnya ada di README
("Cara build" dan "Cara verifikasi").

## 5. Yang belum diaudit

- Kompilasi Kotlin / Compose (butuh JDK + SDK) — kode ditulis
  mengikuti pola versi asli yang sudah terkompilasi, tetapi
  belum pernah dikompilasi. Kemungkinan masih ada kesalahan
  kecil (mis. API Compose) yang hanya terlihat saat build.
- Perilaku runtime (WebView nyata, Next.js `muse.ai` yang live,
  discovery action id) — hanya bisa diuji di perangkat.
- Tidak ada pemindaian eksternal (VirusTotal dsb.) — tidak ada
  artefak untuk dipindai.
