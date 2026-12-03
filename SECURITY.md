# SECURITY.md — MCA App

## Model ancaman

Aplikasi ini adalah WebView yang login ke `muse.ai`. Ancaman yang
dipertimbangkan:

1. **Builder jahat / update jahat.** Siapa pun yang memegang
   keystore rilis bisa membangun ulang aplikasi dengan kode apa
   pun. Mitigasi di repo ini: source terbuka dan bisa diaudit,
   build bisa diulang, dan pengguna didorong build sendiri.
   Tidak ada mekanisme teknis yang bisa mencegah builder yang
   memegang keystore untuk merilis update jahat — itu sebabnya
   "jaminan 100%" tidak pernah diklaim.
2. **Halaman web berbahaya.** v1.0.6: semua navigasi https kini
   tetap di WebView (seperti aplikasi aslinya), karena allowlist
   host v1.0.0/v1.0.1 memecahkan login — alur login muse.ai saat
   belum login me-redirect ke host di luar daftar, sehingga
   "Buka" malah membuka browser luar dan WebView kosong. Yang
   tetap dijaga: JS kuota hanya disuntik di host persis `muse.ai`,
   bridge tidak punya method yang mengembalikan cookie/token/isi
   chat, dan Cookie unduhan hanya dikirim ke `muse.ai`. Risiko
   sisa: tautan di dalam chat ke situs lain terbuka di WebView
   yang sama — jangan login ke layanan lain dari tautan chat.
   v1.2.1: bilah alamat menampilkan peringatan merah saat host
   bukan `muse.ai`, dan Safe Browsing diaktifkan eksplisit.
3. **Pencurian sesi via JavaScript.** Bridge `SafeContainerBridge`
   hanya punya method yang mengembalikan angka/status generik.
   Tidak ada method yang mengembalikan cookie, token, atau isi
   chat. JS yang disuntikkan hanya jalan di host persis `muse.ai`.
   v1.2.1: setiap method bridge memeriksa dulu apakah WebView
   sedang di host `muse.ai` — panggilan dari halaman lain
   diabaikan (sebelumnya `addJavascriptInterface` bisa dipanggil
   origin mana pun).
4. **Kebocoran via download / backup.** Download hanya HTTPS dan
   v1.2.1 hanya dari `muse.ai`; header `Cookie` hanya dikirim ke
   `muse.ai` sendiri. File chooser juga hanya dari halaman
   `muse.ai`. `allowBackup=false` sehingga data WebView tidak
   ikut backup.
5. **Pihak ketiga yang mengintip.** Tidak ada Firebase, analytics,
   ads, crash reporting, atau library jaringan selain
   `HttpURLConnection` (probe HEAD) dan WebView itu sendiri.
   Tidak ada data yang dikirim ke host selain `muse.ai`.

## Apa yang TIDAK dilakukan aplikasi ini

- Tidak membaca, menyimpan, atau menampilkan isi chat / pesan
  asisten (tidak ada preview 140 karakter).
- Tidak meng-override `window.fetch` dan tidak meng-hook
  `Notification` web.
- Tidak mengirim data apa pun ke server pihak ketiga.
- Tidak menyimpan token, cookie, atau isi chat di
  SharedPreferences — hanya label, status, persentase kuota,
  dan hitungan generik.
- **Kunci aplikasi (v1.0.8, opt-in)** memakai BiometricPrompt
  sistem: sidik jari / PIN diverifikasi Android, aplikasi tidak
  pernah menerima atau menyimpan data biometrik. Kunci ini
  melindungi dari orang yang memegang HP, bukan dari pemilik
  HP yang dipaksa membuka — itu di luar jangkauan aplikasi mana pun.
  v1.2.1: mematikan kunci juga wajib autentikasi dulu. Kunci
  adalah penghalang kasual, bukan enkripsi — cookie/sesi tetap
  plaintext di direktori data aplikasi.
- **Mode satu akun (v1.2.1).** Bila WebView perangkat tidak
  mendukung Multi-Profile, tambah akun ke-2 dan impor akun
  diblokir — kalau tidak, semua akun berbagi cookie yang sama
  dan sesi bisa ketukar.
- **Anti-repackaging (v1.2.1).** Build rilis memeriksa sidik jari
  SHA-256 sertifikat penandatangan saat dibuka; bila tidak cocok
  dengan keystore resmi, aplikasi memberi peringatan dan keluar.
  Jujur saja: cek di source publik mudah di-patch penyerang
  serius — ini hanya menghentikan repackaging kasual.
- **Impor akun (v1.2.1).** File impor dibatasi 1 MB dan maks 100
  akun; bila data akun di penyimpanan korup, aplikasi mencoba
  cadangan terakhir yang baik sebelum mengosongkan daftar.
- **Ekspor akun (v1.0.8)** hanya berisi nama + warna aksen.
  File ekspor tidak berisi sesi login, cookie, atau token; akun
  impor mendapat id profil baru dan harus login ulang.
- Tidak memakai fallback action ID hardcoded untuk
  `fetchSubscriptionAction`. Kalau discovery dinamis gagal,
  sync gagal secara terlihat (`onSyncFailed`).
- Tidak ada secret, API key, URL, atau IP hardcoded.
- Tidak ada certificate pinning (lihat keterbatasan).
- Tidak ada kode native selain library Compose
  (`libandroidx.graphics.path.so`).

## Permukaan serangan yang tersisa (diketahui)

- **WebView yang login tetap punya akses penuh ke halaman
  `muse.ai`.** Ini melekat pada konsep container WebView:
  aplikasi (dan update-nya) secara teknis bisa membaca apa
  yang tampil di halaman. Kepercayaan pada builder tetap
  diperlukan; audit source sebelum tiap update.
- **Tanpa certificate pinning.** MITM masih mungkin bila ada
  root CA yang dipercaya perangkat (mis. perangkat rooted atau
  profil MDM) yang memasang sertifikat. Pinning sengaja tidak
  dipakai karena sertifikat `muse.ai` bisa berganti dan pinning
  yang salah akan mematikan aplikasi; pengguna yang butuh
  pinning bisa menambahkannya di `network_security_config.xml`.
- **Kegagalan sync yang terlihat.** Bila `muse.ai` mengubah
  struktur chunk Next.js-nya, discovery action id gagal dan
  sync kuota berhenti sampai kode diperbarui. Ini disengaja:
  gagal terlihat lebih aman daripada diam-diam memakai id lama.
- **Race injeksi JS.** JS disuntikkan di `onPageFinished` dan
  diulang saat sync manual; bila halaman belum selesai hydrasi,
  discovery bisa gagal dan sync harus diulang manual.
- **`vmName` ditampilkan ke pemilik akun sendiri.** Nama VM
  berasal dari `/api/session` dan hanya tampil di UI pemilik
  akun itu; tidak dikirim ke mana pun.
- **File chooser / download.** File yang di-upload atau
  di-download adalah pilihan pengguna sendiri; DownloadManager
  sistem yang menanganinya.

## Checklist audit (untuk pengaudit independen)

- [ ] `grep -r "http://" app/src/main` — tidak ada URL http
      (kecuali di komentar / skema XML).
- [ ] `grep -rE "AIza|AKIA|ghp_|ghs_|glpat-|xox|sk-|sk-ant-|eyJ|client_secret|api_key" app/src/main` — kosong.
- [ ] `grep -ri "firebase\|crashlytics\|sentry\|mixpanel\|amplitude\|facebook\|okhttp\|retrofit" app/src/main app/build.gradle.kts` — kosong.
- [ ] Manifest: izin hanya `INTERNET`, `POST_NOTIFICATIONS`;
      `allowBackup=false`; `usesCleartextTraffic=false`;
      exported hanya `MainActivity`.
- [ ] `SafeWebViewManager`: `allowFileAccess=false`,
      `allowContentAccess=false`,
      `mediaPlaybackRequiresUserGesture=true`,
      `MIXED_CONTENT_NEVER_ALLOW`.
      v1.0.1: third-party cookies `true` dan `databaseEnabled=true`
      — keduanya dibutuhkan login OAuth Google/Apple/Meta
      (trade-off: host login ikut berbagi cookie selama login;
      JS kuota tetap hanya di muse.ai).
- [ ] Bridge: hanya method di `SafeUsageBridge`; tidak ada
      method yang mengembalikan cookie/token.
- [ ] JS: tidak ada `window.fetch =`, tidak ada
      `window.Notification =`, tidak ada `innerText` untuk
      pesan, tidak ada string `406cd44` (fallback id asli).
- [ ] Download: hanya HTTPS dan hanya dari host persis `muse.ai`;
      `Cookie` hanya bila host persis `muse.ai`.
- [ ] `proguard-rules.pro` memuat
      `-keep class com.mca.app.**`.
- [ ] Build dari source ini dan bandingkan: package, version,
      izin, dan daftar class dengan source.
- [ ] Tidak ada file `.jks`, `keystore.properties`, `.apk`,
      atau `.aab` di repo.

## Melaporkan kerentanan

Jangan buka issue publik berisi detail eksploitasi. Sampaikan
secara privat ke pemilik repo ini beserta langkah reproduksi
dan versi (`1.2.1-safe`) yang terpengaruh.
