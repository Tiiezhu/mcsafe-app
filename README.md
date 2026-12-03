# muse.ai clone app

**muse.ai clone app** (`com.museai.safecontainer`) adalah pengganti
clean-room untuk Muse Multi — container multi-akun Android (Kotlin +
Jetpack Compose) untuk `https://muse.ai`, dengan isolasi sesi penuh
per profil via `androidx.webkit` (`ProfileStore` &
`WebViewCompat.setProfile`).

> **Versi:** `1.1.0-safe` (`versionCode 3`)
>
> **Pernyataan jujur: TIDAK ADA jaminan keamanan 100%.** Yang
> dijamin di sini adalah **transparansi**: source lengkap bisa
> diaudit, build bisa diulang dari source ini, tidak ada server
> pihak ketiga, tidak ada data yang dikirim keluar dari HP selain
> ke `muse.ai` itu sendiri, dan semua batasan dicatat di
> `SECURITY.md`. Jangan percaya klaim "aman" dari siapa pun —
> termasuk dari repo ini — tanpa membaca kodenya.

## Kenapa dibuat

Source repo `gustitriprayoga/muse-multi` v1.3.1 dibaca dan dinilai
relatif bersih, tetapi APK yang beredar
(`MuseMulti-v1.3.1-release_7_enh5.apk`, SHA-256
`c039e85a…b37`) **tidak terbukti dibangun dari source itu**: revisi
git di APK (`10a0630d…`) berbeda dari HEAD GitHub (`b458c1c2…`) dan
semua fitur baru v1.3.1 tidak ada di binary (setara v1.3.0).
Laporan lengkap: `~/workspace/apk-analysis/LAPORAN-MuseMulti-v1.3.1-release_7_enh5.md`.

Repo ini ditulis ulang dari **spesifikasi fitur README-nya saja** —
bukan copy-paste kode repo tersebut — dengan hardening di bawah.

## Fitur

- **Multi-profil terisolasi**: tiap akun punya cookie, localStorage,
  dan storage WebView sendiri. Tambah, rename, reset sesi, hapus akun.
- **3 tab**: Akun, Monitor (telemetri lokal + probe HEAD ke
  `muse.ai` saja), Sesi (WebView hangat di RAM, maks. 3).
- **Workspace WebView** hanya ke `https://muse.ai`: file chooser,
  DownloadManager, tombol back, floating switcher akun, quick-bar
  Chats / Search / Settings (hanya memicu klik elemen web).
- **Sinkronisasi kuota Weekly + Additional Tokens — opt-in**:
  hanya saat kamu menekan "Sync Kuota" (atau sekali saat halaman
  selesai dimuat). JS hanya jalan bila hostname persis `muse.ai`,
  hanya membaca data subscription, dan **tanpa fallback action ID
  hardcoded** — kalau id `fetchSubscriptionAction` tidak ditemukan
  secara dinamis di chunk Next.js halaman itu sendiri, sync gagal
  secara terlihat, bukan diam-diam memakai id lama.
- **Notifikasi generik saja**: "Ada pesan baru di \<label\>".
  Isi pesan asisten **tidak pernah dibaca, disimpan, atau
  ditampilkan** (preview 140 karakter di versi asli dihapus).
  Badge unread/approval hanya dari hitungan elemen, bukan isi.
- **Status VM / session expired** dari `/api/session` (hanya
  status, bukan isi chat), dan scheduled tasks hanya judulnya.
- **Bilah alamat + Logout (v1.0.7)**: host halaman yang sedang
  dibuka selalu terlihat; tombol "muse.ai" kembali ke beranda dan
  "Logout" mengeluarkan akun itu saja (cookie + data web profilnya).
- **Kunci aplikasi (v1.0.8, opt-in di tab Monitor)**: sidik jari /
  PIN perangkat setiap dibuka dan setelah dijeda > 30 detik.
  Verifikasi dilakukan sistem Android; tidak ada data biometrik
  yang dibaca aplikasi.
- **Peringatan kuota menipis (v1.0.8)**: notifikasi saat kuota
  Weekly/Additional terpakai ≥ 80% (sekali per angka, naik lagi
  tiap +5%), plus tulisan "Kuota menipis!" di kartu akun.
- **Ekspor/impor daftar akun (v1.0.8, tab Monitor)**: file JSON
  berisi nama + warna aksen saja; sesi login tidak ikut, akun impor
  harus login ulang dan mendapat id profil baru.
- **Hapus Semua Data (v1.0.8, tab Monitor)**: menghapus semua akun,
  profil WebView, dan pengaturan setelah konfirmasi.

## Hardening (perbedaan dari versi asli)

| Aspek | Asli | Safe |
|---|---|---|
| `allowBackup` | `true` | **`false`** |
| `POST_NOTIFICATIONS` di manifest | ada di source, hilang di APK rilis | **dideklarasikan** |
| `allowFileAccess` / `allowContentAccess` | `true` | **`false`** |
| Third-party cookies | diterima | **diterima (v1.0.1: login OAuth butuh ini)** |
| `mediaPlaybackRequiresUserGesture` | `false` | **`true`** |
| `window.fetch` di-override | ya | **tidak** |
| Hook `Notification` web | ya | **tidak** |
| Baca isi pesan (preview 140 karakter) | ya | **tidak pernah** |
| Fallback action ID hardcoded | `406cd44…` | **tidak ada** |
| Cookie download ke host lain | dikirim | **hanya ke `muse.ai`** |
| Host selain `muse.ai` | tetap di WebView | **tetap di WebView (v1.0.6: allowlist memecahkan login)** |
| Subdomain `*.muse.ai` di WebView | diizinkan | **hanya host persis `muse.ai`** |
| ProGuard `-keep` paket aplikasi | diklaim, tapi APK berisi class satu huruf | **`-keep com.museai.safecontainer.**` |
| Download | http/https | **https saja** |

## Cara build

Prasyarat: JDK 17, Android SDK (`platforms;android-34`,
`build-tools;34.0.0`), Gradle 8.10.2 / AGP 8.7.3.

```bash
# Di Android Studio: File > Open > folder ini, tunggu sync, Run.
# Atau lewat terminal (butuh gradle wrapper; lihat catatan di bawah):
./gradlew assembleDebug
```

Catatan: repo ini **tidak menyertakan `gradlew` / `gradle-wrapper.jar`**
agar tidak ada binary yang tidak bisa diaudit. Di Android Studio,
wrapper dibuat otomatis saat sync. Untuk terminal, buat wrapper
sekali dengan Gradle yang sudah terpasang:

```bash
gradle wrapper --gradle-version 8.10.2
./gradlew assembleDebug
```

### Release (signed, dengan keystore SENDIRI)

```bash
cp keystore.properties.example keystore.properties
# isi storeFile/storePassword/keyAlias/keyPassword dengan keystore
# yang kamu buat sendiri (keytool -genkeypair ...), JANGAN pakai
# keystore orang lain dan JANGAN commit file ini.
./gradlew assembleRelease
# Output: app/build/outputs/apk/release/app-release.apk
```

**Status build di VM ini: BELUM BERHASIL — tidak ada JDK maupun
Android SDK di VM** (`java: command not found`, tidak ada
`$ANDROID_HOME`, tidak ada `sdkmanager`/`gradle`). Build harus
dilakukan di mesin kamu (Android Studio) atau di CI. Jangan klaim
APK dari repo ini sudah terverifikasi sebelum ada build yang
berhasil dan dibandingkan dengan source.

## Cara verifikasi

1. Baca `SECURITY.md` dan `SECURITY-AUDIT.md`.
2. `grep -r "http://" app/src/main --include="*.kt"` — harus kosong
   kecuali komentar (tidak ada URL http).
3. `grep -rE "AIza|AKIA|ghp_|sk-|eyJ" app/src/main` — harus kosong.
4. Bandingkan APK hasil build sendiri dengan source: package
   `com.museai.safecontainer`, versionCode 1, izin hanya
   `INTERNET` + `POST_NOTIFICATIONS`, dan class di paket aplikasi
   tidak boleh satu huruf (ProGuard `-keep`).
5. Jangan pernah pasang APK dari pihak ketiga yang mengaku
   "muse.ai clone app" — build sendiri dari source ini.

## Model yang dipakai saat membangun repo ini

- **Coding utama — MegaSeek `deepseek-v4.1-flash`**: diminta 2x
  untuk menulis `SafeWebViewManager` / JS kuota. **Keduanya
  timeout (120 detik, tanpa jawaban, exit 1)** — output-nya
  TIDAK dipakai. Kode di repo ini ditulis clean-room oleh
  Muse Spark dari spesifikasi fitur, lalu dicek terhadap
  hardening di atas.
- **Review keamanan — Inferway `inferway/qwen3.8-27b-uncensored`**:
  1 panggilan, 781 token total, berhasil. 7 temuan review;
  yang ditindaklanjuti: host check diperketat ke persis
  `muse.ai` (subdomain tidak lagi tinggal di WebView).
  Temuan lain dicatat sebagai keterbatasan di `SECURITY.md`
  (kegagalan sync yang terlihat bila discovery id gagal,
  tanpa certificate pinning, `vmName` hanya tampil untuk
  pemilik akun sendiri).
- Tidak dipakai: `agy` (kuota habis sampai ~7–8 Des 2026),
  Codex Relay, WeizeRouter.
- Tidak ada data pribadi yang dikirim ke model-model di atas —
  hanya spesifikasi kode.

## Struktur proyek

```text
app/src/main/
├── AndroidManifest.xml
├── proguard-rules.pro
├── java/com/museai/safecontainer/
│   ├── MainActivity.kt
│   ├── SafeWebViewManager.kt      # WebView pool + quota JS + bridge
│   ├── MuseNotificationHelper.kt  # notifikasi generik saja
│   ├── AccountRepository.kt       # label/status/kuota saja
│   ├── TelemetryCollector.kt      # telemetri lokal + probe HEAD
│   └── ui/
│       ├── AccountSwitcherScreen.kt  # tab Akun + Monitor + Sesi
│       ├── AddAccountSheet.kt
│       ├── WebViewWorkspaceScreen.kt
│       ├── Models.kt
│       └── Theme.kt
└── res/                           # ikon launcher + tema
```

## Lisensi / catatan

Proyek ini bukan produk resmi Muse / Meta. Menggunakan wrapper
pihak ketiga untuk `muse.ai` dapat melanggar ketentuan layanan
muse.ai — pakai atas risiko sendiri, dan jangan gunakan untuk
akun yang tidak boleh hilang.
