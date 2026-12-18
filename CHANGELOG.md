# Changelog

All notable changes to MCSafe App. Format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [1.7.2] - 2026-12-18

### Added

- Fallback pengunduh HTTPS dalam aplikasi (`HttpsURLConnection` di thread
  daemon latar menggunakan `applicationContext`) saat Android
  `DownloadManager` melempar pengecualian atau tidak tersedia di perangkat
  (mis. Android 15 / OEM ROM): menulis streaming (buffer 64 KB, batas 2 GB,
  timeout connect 15 dtk / read 60 dtk) ke sink `Downloads` yang sama dengan
  jalur `blob:` (`MediaStore.Downloads` `IS_PENDING` API 29+, fallback API
  26–28) dengan nama unik tanpa menimpa dan pembersihan parsial otomatis
  bila gagal.
- Penanganan redirect manual (`instanceFollowRedirects = false`) untuk
  301/302/303/307/308 maks 5 hop, HTTPS-only di setiap hop (`http://` gagal
  `REDIRECT-HTTP`, batas hop gagal `REDIRECT-LIMIT`, `Location` kosong/tidak
  valid gagal `REDIRECT-LOCATION`), serta `Referer: https://muse.ai/` hanya
  untuk request ke `muse.ai`.
- Kode diagnostik ringkas tanpa URL/host/nama file/cookie pada semua toast
  gagal unduhan (mis. `HTTP-403`, `REDIRECT-HTTP`, `REDIRECT-LIMIT`,
  `NET:SocketTimeoutException`, `SINK:IOException`, `BLOB-FETCH`,
  `BLOB-SINK`, `TOO-LARGE`, `EXPIRED`, `SEQ`, `B64`, dan `DM:<kelas>` hanya
  bila fallback tidak bisa dimulai).
- Fungsi murni baru di `DownloadLogic.kt` (nol import Android):
  `sanitizeHeaderValue`, validasi ketat RFC token/token di
  `normalizeMimeType`, `isRedirectStatus`, `nextCookieAttached`,
  `decideRedirect`, `sanitizeJsErrorCode`, dan pembentuk kode diagnostik.

### Changed

- Jalur `DownloadManager` kini menormalisasi MIME sebelum `setMimeType`
  (MIME kosong/tidak valid tidak dipasang) dan mensanitasi karakter
  CR/LF/kontrol dari header `Cookie` dan `User-Agent` sebelum
  `addRequestHeader`.
- Jalur unduhan `blob:`/`data:` (`buildBlobDownloadJs`) kini otomatis
  mencoba fallback `XMLHttpRequest` (`responseType = 'arraybuffer'`,
  menerima status `200`/`0`) bila `fetch(url)` gagal; bila keduanya gagal,
  bridge melaporkan kode `BLOB-FETCH` (divalidasi whitelist
  `[A-Z0-9-]{1,24}` di native melalui `failWithCode`).

### Security

- Cookie sesi tetap HANYA dibaca dan dikirim ke host persis `muse.ai` dan
  dicabut permanen saat redirect keluar dari `muse.ai` (tidak pernah
  dikirim ulang walau hop berikutnya kembali ke `muse.ai`). `http://`,
  cleartext traffic, dan mixed content tetap diblokir; nol logging URL atau
  cookie; nol dependensi atau izin baru.

## [1.7.1] - 2026-12-18

### Added

- Dukungan unduhan `blob:` dan `data:` (termasuk lampiran yang dibuat di
  halaman `muse.ai`) lewat bridge JS sekali-pakai ber-nonce
  (`MCSafeDownloadBridge`): nonce acak `SecureRandom` 32 byte terikat ke
  akun WebView pemicu, kedaluwarsa 5 menit, verifikasi urutan potongan
  (`seq`), batas potongan 512 KB, batas total 200 MB, penulisan streaming
  (`MediaStore.Downloads` `IS_PENDING` di Android 10+, fallback direktori
  Downloads publik / eksternal aplikasi di Android 8–9), nama file unik
  tanpa menimpa diam-diam (`" (1)"`, `" (2)"`), dan pembersihan file
  parsial otomatis bila gagal/batal/kedaluwarsa.
- Modul logika unduhan murni (`DownloadLogic.kt`, tanpa import Android)
  untuk parsing `Content-Disposition` (`filename*=` RFC 5987 UTF-8 dulu,
  lalu `filename=`), ekstensi dari MIME, sanitasi nama file (maks 120
  karakter), keputusan skema/host/cookie, dan state machine sesi nonce.

### Changed

- Unduhan `https` dari host mana pun yang terpicu `DownloadListener` di
  WebView kini diteruskan ke Android `DownloadManager` (folder `Downloads`
  publik dengan notifikasi sistem terlihat, meneruskan MIME & User-Agent)
  sehingga tautan URL bertanda tangan / penyimpanan eksternal tidak lagi
  ditolak. `http://`, cleartext traffic, dan mixed content tetap diblokir.
- Cookie sesi HANYA dibaca dan dikirim bila host unduhan persis `muse.ai`;
  untuk host lain `getCookie` tidak pernah dipanggil dan header `Cookie`
  tidak ditambahkan.
- Kunci toast lama khusus pembatasan host unduhan dihapus;
  ditambahkan `toastDownloadDone` dan `toastDownloadTooLarge`.

### Security

- Audit `shouldOverrideUrlLoading`: hanya skema eksternal aman (`tel`,
  `mailto`, `sms`, `smsto`, `geo`) yang diteruskan ke `ACTION_VIEW`;
  navigasi `http://` ditolak dengan toast HTTPS-only; `intent://`,
  `market://`, `file://`, `content://`, `javascript:`, `data:`, `blob:`,
  dan `about:` diblokir tanpa membuka aplikasi lain. File chooser tetap
  khusus `muse.ai` dan Safe Browsing tetap aktif.
- Trade-off dicatat di `SECURITY.md` dan `README.md`: situs HTTPS yang
  dibuka di WebView kini bisa memicu unduhan yang terlihat notifikasinya
  seperti browser biasa; tidak ada buka/instal otomatis; cookie hanya ke
  `muse.ai`; `blob:`/`data:` lewat bridge ber-nonce batas 200 MB.

## [1.7.0] - 2026-12-18

### Changed

- Redesign antarmuka bergaya neumorphism + claymorphism di seluruh layar
  aplikasi: permukaan lembut timbul/cekung (`NeoCard`, `SolidCard`,
  `NeoIconButton`, `ClayAvatar`, `SecondaryButton`, `RadioIndicator`,
  `NeoToggle`, `NeoTextField`) tanpa menambah dependensi baru.
- Gaya tema baru **Lembut** menjadi bawaan (mengikuti mode terang/gelap)
  dengan migrasi satu kali bagi pengguna lama dari bawaan **Terang**;
  gaya lama (Midnight, Material You, Terang, Grafit) tetap tersedia di
  Kostumisasi.
- Navigasi beranda diperbarui: tab bawah mengambang (`BottomTabBar`:
  Akun, Aktivitas, Ruang, Pengaturan), kartu akun aktif/terakhir
  bergradasi, sheet ganti akun cepat dari avatar header, serta drawer
  samping baru dengan toggle Mode gelap dan tombol Kunci aplikasi saat
  fitur kunci aktif.
- Layar sekunder (`SubScreenScaffold`, Profil, Aktivitas, Bantuan,
  Statistik, Jadwal Agentic, Pengaturan, Kostumisasi, Bahasa, Tentang,
  Layar Kunci, dan sheet Tambah Akun) mengikuti skala tipografi token
  (`MuseTypography`) dan komponen neumorphism baru. Semua fitur v1.6.x
  dipertahankan (wallpaper kustom, banner profil + zoom, transparansi
  kartu, Grid/Daftar, Jadwal Agentic, Kantor).

### Fixed

- Layar Pengaturan (`SettingsScreen`) tidak lagi mengalami padding
  horizontal ganda di dalam `SubScreenScaffold` (sebelumnya 32dp karena
  scaffold dan layar sama-sama memberi padding horizontal; kini seragam
  20dp dari scaffold).
- Kepadatan daftar (Padat/Nyaman di Kostumisasi) kini benar-benar
  berpengaruh ke jarak kartu beranda — sebelumnya tersimpan tetapi tidak
  dibaca layar mana pun. Pemilih warna aksen juga berlaku di gaya
  Lembut (bawaan Blue tetap token persis), dan toggle "Gelapkan
  halaman" langsung diterapkan ke WebView hangat tanpa menunggu
  aplikasi dijeda/dilanjutkan.

## [1.6.3] - 2026-12-07

### Fixed

- Foto profil video/GIF kini benar-benar terpotong lingkaran:
  clip Compose tidak memotong AndroidView, jadi video di bentuk
  tertutup kini memakai TextureView + MediaPlayer dan GIF dipotong
  native (clipToOutline + outlineProvider). Foto statis sudah aman
  sebelumnya karena ikut clip Compose. Avatar foto Kantor dan latar
  banner (sudut 20dp) ikut diperbaiki dengan cara yang sama.
- Dialog Catatan Perubahan: pemisah paragraf terakhir yang masih
  menampilkan teks "\\n" mentah (di sekitar entri 1.6.2) kini
  baris baru asli.

### Added

- Zoom foto profil banner 1x–2x (slider di Kostumisasi, default
  1x): zoom diterapkan di dalam lingkaran, jadi tidak meluber
  keluar batas. Berlaku untuk foto, GIF, dan video (juga maskot
  default).
- Transparansi kartu beranda (slider di Kostumisasi, 0% = pekat
  seperti dulu … 80% = hampir tembus): kartu akun Grid/Daftar, sel
  Tambah Akun, dan kartu Ruang memakai warna surface yang sama
  dengan alpha slider; border 1dp tetap supaya kartu terbaca di
  atas wallpaper.

## [1.6.2] - 2026-12-07

### Fixed

- Ganti latar banner dan ganti foto profil kini berfungsi untuk
  file .jpg/.png biasa: deteksi jenis file di `saveCustom`
  tidak lagi hanya mengandalkan MIME resolver. Jenis kini
  ditentukan berlapis — MIME bila ada, ekstensi nama file
  (case-insensitive), lalu sniffing magic byte (JPEG, PNG,
  GIF, WebP, BMP, HEIC/HEIF, AVIF, MP4, MOV, WebM, 3GP,
  MKV) — jadi MIME null, `image/jpg`, atau
  `application/octet-stream` dari galeri/file manager tidak
  lagi langsung ditolak. Berlaku untuk semua pemakaian
  `saveCustom` (wallpaper beranda, foto profil banner, latar
  banner, avatar Kantor) karena satu jalur simpan. Penyebab
  kedua di fungsi yang sama juga diperbaiki: `deleteCustom`
  ikut menghapus file sementara "$prefix.tmp" (namanya cocok
  dengan prefix), sehingga rename salinan baru selalu gagal
  walau MIME-nya valid — kini file `.tmp` dikecualikan. Batas
  50 MB dan salinan ke filesDir tidak berubah. Toast gagal
  kini menyebutkan alasannya bila diketahui (mis. ekstensi
  yang tidak dikenali).
- Warna teks kini mengubah warna teks UTAMA (nama akun di
  kartu Grid/Daftar, judul seksi "Akun", baris hitungan
  status), bukan lagi teks banner — teks banner kembali
  selalu putih supaya terbaca di atas scrim/latar. Pilihan:
  Ikuti tema (default), Ikuti aksen, Hitam, Putih. Hitam
  dan Putih menyesuaikan tema supaya tidak pernah hilang:
  hitam jadi abu terang di tema gelap, putih jadi abu gelap
  di tema terang (putih murni di Terang / hitam murni di
  Midnight akan membuat teks lenyap). Nilai lama yang
  tersimpan ikut migrasi ("Tema" jadi "Ikuti tema").

## [1.6.1] - 2026-12-06

### Added

- Banner beranda kini beberapa bagian: foto/video profil 1:1
  yang bisa diganti dari perangkat (ketuk foto, default maskot),
  jam + tanggal live zona waktu perangkat, info versi aplikasi,
  latar banner bisa diganti foto/GIF/video dari perangkat, dan
  baris status Aktif/Idle/Sleep dari data nyata dengan dot
  berdenyut. Media kustom disalin ke internal storage (maks
  50 MB, pola yang sama dengan wallpaper v1.6.0); tanpa
  dependensi baru.
- Gaya teks di Kostumisasi: font sistem Sans/Serif/Monospace
  dan warna teks banner (Ikuti aksen / Putih / Tema), diterapkan
  ke teks banner dan judul seksi beranda. WebView muse.ai tidak
  diubah.
- Kantor kini punya figur pseudo-3D yang bisa dipilih
  (Robot/Maskot/Foto, Compose-native: rotationX/rotationY +
  bayangan, tanpa engine 3D) plus foto/video per anggota dari
  perangkat (fallback inisial bila belum ada foto). Status meja
  tetap dari relay; pinch zoom + drag pan + ketuk meja tetap
  jalan.

### Fixed

- Catatan Perubahan menampilkan "\n\n" mentah (bug dari
  screenshot user): entri 1.6.0–1.5.6 memakai backslash-n
  literal, sementara 1.5.5 ke bawah newline asli. Semua entri
  kini memakai newline asli, dialog bisa di-scroll, dan ada
  spasi antar paragraf yang rapi. Grep repo memastikan tidak
  ada lagi backslash-n literal di string UI.

## [1.6.0] - 2026-12-06

### Added

- Home ala Musang (video referensi): wallpaper beranda — 4 preset
  gradasi Compose bawaan (Senja, Hutan, Laut, Malam) plus wallpaper
  kustom dari perangkat (foto / GIF / video) lewat picker sistem.
  Pilihan kustom disalin ke internal storage aplikasi (maks 50 MB,
  foto diperkecil ke ~1080px) supaya tidak bergantung pada izin URI
  SAF; video loop tanpa suara dan berhenti saat beranda ditinggalkan.
  Latar selalu ditutup scrim gelap supaya teks tetap terbaca.
  Tanpa dependensi baru (ImageDecoder/BitmapFactory/VideoView saja).
- Toggle tata letak beranda Grid / Daftar (tersimpan, default Grid
  seperti sebelumnya). Daftar = kartu besar ala Musang: avatar,
  nama + terakhir dibuka, pill status, bilah kuota + %, tombol Buka.
- Pill status di kartu (grid + daftar) dari data nyata saja: Aktif
  (WebView hangat), Idle, Sleep, Sesi habis. Tidak ada pill STUCK —
  MCSafe tidak melacak macet tidaknya agen, jadi status itu tidak
  dipalsukan. Kartu tetap tidak menampilkan isi chat apa pun.
- Layar Jadwal Agentic (Profil > Jadwal Agentic): satu kartu per
  akun yang punya tugas terjadwal — judul tugas saja, tidak pernah
  isi prompt. Memakai field scheduledTasks yang sudah ada.
- String baru ID + EN (Grid/Daftar, Idle, Sesi habis, Jadwal
  Agentic, wallpaper, toast wallpaper); 6 bahasa lain memakai
  fallback Inggris sementara.

### Changed

- Sel grid tidak lagi menampilkan angka % kuota di samping bilah
  (tempatnya dipakai pill status); % tetap terlihat di tampilan
  Daftar, Statistik, dan Monitor. Kuota habis tetap menempati
  baris status sel seperti sebelumnya.

## [1.5.15] - 2026-12-05

### Fixed

- New-chat fallback: navigate to /thread/new. A live Brave
  screenshot (13:40) shows the new-chat control is the "+"
  beside the side-chat list, and tapping it opens /thread/new
  on the same origin — but that "+" label never appeared in
  any diagnostics list, so no needle can aim at it. After the
  four click passes fail in an attempt, the relay now assigns
  the relative path /thread/new (no new URL guessed), polls
  the URL for up to 10 s, and only succeeds once the composer
  is ready — otherwise the fail-hard still stops the run
  instead of typing into the wrong page. A successful
  navigation logs "New-chat navigate — /thread/new" so the
  log shows which path opened the chat. Retry 3x, the 3 s
  panel wait, and the 1.5 s retry delay stay unchanged.

## [1.5.14] - 2026-12-05

### Fixed

- New-chat search now also looks inside shadow roots: after
  the button/link, [data-testid], and clickable div/span
  passes find nothing, a fourth pass repeats the same 7
  needles inside every shadow root (plain querySelectorAll
  cannot see into shadow DOM). The live 13:22 button list is
  complete (48 items) with no needle label anywhere, and the
  page has no <main> element — so the button must hide in a
  shadow root or an iframe. Retry 3x, the 3 s panel wait, and
  the fail-hard stay unchanged.
- New diagnostics line (hidden): when the new-chat button
  still isn't found, the Room log now also records up to 20
  shadow hosts and up to 10 iframes on the page (tag plus
  label/src only — never textContent, so private chat
  content never enters the log). The Room log now records
  four lines per failure.

## [1.5.13] - 2026-12-05

### Fixed

- Diagnostics cap raised from 40 to 80 items: the live 13:02
  button list hit the cap and hid its tail (the composer area).
  The 2000-character per-entry log cap is unchanged — a full
  80-item line may be cut when saved; accepted for this version.
- New diagnostics line (v4-main): when the new-chat button
  still isn't found, the Room log now also records the
  structure of the main content area (`main, [role="main"]`,
  same filter as the header/sidebar dump — never textContent,
  so private chat content never enters the log). The 13:02
  header/sidebar dump holds navigation only, so the button
  must live in the main area.
- New-chat search now also checks clickable div/span elements
  (pointer cursor or onclick) whose trimmed text, aria-label,
  or title (at most 60 characters) contains one of the same 7
  needles — only after the button/link search finds nothing.
  Needles (7), retry 3x, the 3 s panel wait, and the fail-hard
  stay unchanged.

## [1.5.12] - 2026-12-05

### Fixed

- After opening the chat-list panel, the relay now waits 3 s
  for the panel content to finish loading before retrying the
  new-chat search (the live 12:11 diagnostics list still
  showed "Memuat..." entries when the search ran). The
  regular 1.5 s retry pause is unchanged.
- New diagnostics line (v4): when the new-chat button still
  isn't found, the Room log now also records the structure of
  the page header/sidebar (`tag[role]:label` for each
  descendant, labels from aria-label/title/data-testid only —
  never textContent, so private chat titles never enter the
  log). Clickable div/span controls without a label are
  recorded as `(klik)`.

## [1.5.11] - 2026-12-05

### Fixed

- Room new-chat opening is now two steps: the complete live
  diagnostics list (32 buttons, 11:47 WIB) has no "(ikon …)"
  entry and no "obrolan baru" label, so the new-chat button is
  most likely inside the chat-list panel, which is currently
  closed. On the first failed needle attempt, the relay clicks
  the panel opener ("Buka obrolan dan obrolan selingan") ONCE,
  waits 1.5 s, then retries the needle search on the changed
  DOM. "Buka obrolan" is NOT a new-chat needle — it only opens
  the panel; "Pesan obrolan" is not a needle either. Needles
  (7), retry 3x, and the fail-hard stay unchanged.
- Diagnostics v3: the button dump now also covers `[title]`,
  so div/span controls that only have a tooltip are recorded
  too.

## [1.5.10] - 2026-12-05

### Fixed

- Room log entries are no longer cut off at 500 characters when
  saved: the "New-chat diagnostics" line (32 buttons, ~700+
  characters) was truncated mid-list at "Kabar |", so its last
  8 buttons were never visible and the new-chat button could
  not be identified. The per-entry cap is now 2000 characters
  (enough for 40 items x 40 chars + header); the total size
  guard is unchanged (max 300 entries per room).

## [1.5.9] - 2026-12-05

### Fixed

- Full-screen background now painted from the active color
  scheme (root Cause of "still dark"): no composable painted
  the background, so the dark window background showed through
  and Terang looked dark even though buttons, cards and text
  already followed the light scheme (v1.5.8 migration and the
  Kostumisasi radio were working — the proof was the royal-blue
  "Mulai" button and white tab strip on the user's screenshot).
  The root Column in MainActivity plus LoadingScreen and
  LockScreen now paint `colorScheme.background`; system bars
  follow the scheme too (light scheme = light bars with dark
  icons, dark scheme = dark bars with light icons) instead of
  the hardcoded accent/navy. Palettes and the v1.5.8 migration
  are untouched: Terang shows warm paper #FBF9F4 everywhere,
  Midnight stays navy #0A1424.
- New-chat diagnostics v2: the 23-button dump from the user's
  live test contained no "new chat" label, so the button may be
  an unlabeled icon or a plain div. The dump now also covers
  any element with an aria-label (any tag) and records a
  label-less control as "(ikon <tag>)" instead of skipping it
  (max 40 items, 40 chars each). No new matching needle was
  added — "Buka obrolan" is deliberately NOT a needle, since
  it most likely opens the chat list and typing into it could
  pollute an existing chat. Fail-hard behaviour is unchanged.

## [1.5.8] - 2026-12-05

### Fixed

- One-time migration Midnight -> Terang for existing users:
  v1.5.7 only changed the default, so phones that already stored
  "midnight" (the v1.5.6 default, saved implicitly — never an
  explicit choice) stayed dark. On the first v1.5.8 start a stored
  "midnight" moves to Terang once and a migration flag is set, so
  a Midnight picked explicitly in Kostumisasi afterwards sticks
  across restarts. New users are unaffected (default is Terang).
- Room log readability in the dark theme: WARN lines now use the
  tertiary token instead of the muted secondary blue — about
  twice the contrast on dark (~11.9:1 vs ~6.0:1) and still
  ~6.4:1 on light, so error and diagnostic lines stay legible.
  ERROR, INFO, and timestamps are unchanged.

## [1.5.7] - 2026-12-05

### Fixed

- New-chat detection retried and widened: the relay now tries 3
  times (1.5 s apart) and matches more labels ("new conversation",
  "start new chat", "obrolan baru", "percakapan baru",
  "buat chat baru") by containment in the button text, aria-label,
  or title — the v1.5.6 live test still could not find the button
  on muse.ai. When it still is not found, the run logs what
  buttons ARE on the page (up to 30 labels + page URL) before
  failing loud as NEEDS_ATTENTION, so the next fix can aim at the
  real label. Still never types into the active (private) chat.

### Changed

- Terang is now the default theme style for users who never
  picked one (stored choices are untouched), and Terang is
  always bright warm paper even when the phone is in dark mode.
  Its surface is warm near-white instead of pure white, so it
  stays gentle on the eyes. Midnight, Grafit, and Material You
  are unchanged.

## [1.5.6] - 2026-12-05

### Fixed

- Room no longer finishes instantly when its members point at deleted
  roles (e.g. roles replaced by the Tim Konten template): the relay
  now fails loud with NEEDS_ATTENTION and an actionable message
  instead of silently skipping every member until the run ends as
  DONE. Applying a template also repairs dangling members of all
  stored rooms, and the room form shows each checked member's role.
- Each member in the Room run view now has a Chat button that opens
  that account's workspace, so every role can be talked to directly.

### Added

- Material You: dynamic color from the wallpaper on Android 12+,
  with the Midnight palette as fallback below Android 12.
- Theme styles in Kostumisasi: Midnight, Material You, Terang, and
  Grafit. Terang answers the "too dark" layout; the "Aktif" status
  green is softened from neon to a calmer green. The Room form is
  roomier (template chips in a flow row, member cards padded,
  steppers grouped in one card).

## [1.5.5] - 2026-12-05

### Fixed

- Role templates now REPLACE instead of merging: picking a template
  deletes all previous roles first, then saves exactly the
  template's roles — roles are one template group, never mixed.
  "Kosong" means "don't apply a template" (roles stay as they are,
  manual mode). The form remaps the selected members to the
  template's first role, since their old role ids no longer exist.
- Room navigation trap fixed: after opening a room from Kantor, the
  run view's back button did nothing (MainActivity re-selected the
  same room from `Screen.Room`), and stopping the run didn't help
  either. Back now always drops to the room list, and the Android
  system back button mirrors the header back in every Room state
  (form -> cancel, run view -> list, list -> dashboard).
- The relay no longer types the room prompt into the user's active
  (private) chat when the new-chat button is not found: it now
  fails hard with a clear log, toast and notification, ending the
  run as NEEDS_ATTENTION. The new-chat search also matches icon-only
  buttons by `aria-label`/`title` ("new chat" / "chat baru").
- Office status: a healthy account that was simply never opened by
  hand no longer shows as asleep ("Tidak siap"). `openCount` only
  counts manual opens while the relay warms the member's WebView on
  its turn, so never-opened now reads as idle. Sleeping (deliberate)
  and expired sessions still show as not ready.
- Content Team role instructions now follow the app language:
  Indonesian when the app runs in Indonesian, English otherwise
  (other languages fall back to English). Role names stay the
  English job titles the user wrote.

## [1.5.4] - 2026-12-05

### Added

- Office screen ("Kantor", drawer item 8, or from a room's header):
  a 2.5D Compose-native office floor for one room — one desk per
  member with its real relay-derived status (working, recently
  active, not ready, idle), pinch to zoom (1-2x), drag to pan, tap
  a desk to focus it and see its latest reply, quota, and an Open
  button. No 3D engine, no new image assets, no fake "online" dot.
- Content Team role template: in the create/edit room form, pick
  "Tim Konten" to add the 8 roles of a content-production team
  (Content Manager, Creative Strategist, Scriptwriter, Talent,
  Videographer, Video Editor, Graphic Designer, Social Media &
  Community Specialist). Existing roles are kept; applying the
  template twice adds nothing.

### Changed

- Room member limit raised from 6 to 8 accounts per room, so the
  Content Team fits in one room. The 9th member checkbox is
  disabled (not hidden), same as before.

## [1.5.3] - 2026-12-04

### Added

- Animated mascot banner (native Compose, same banner art): drifting
  color blobs, 14 rising particles, an orbit ellipse with three dots,
  and the mascot bobbing/breathing with a shadow that shrinks as it
  rises; tap the mascot for a 650 ms spin. Parallax on home scroll.
  The mascot-animation setting now gates the banner animation.
- Seven separate side-menu screens: Home, Profile, Customize,
  Language, Settings, Help, About — each its own screen with its own
  content (no more merged Settings scroll). Drawer rows stagger in
  on open; the selected row has a solid fill + 3dp primary bar.
- Rename account (long-press a card, "Ubah nama akun"): edits the
  account label, saved immediately; empty names are rejected and
  duplicates fall back to the next suggested label.

### Changed

- Palette "Midnight ledger": quiet light (#F7F8FA) and dark (#0A1424)
  neutrals, safir blue primary, retuned 6 accents (800/300 pairs).
  Glassmorphism and aurora elements are gone (solid surfaces, 1dp
  outline borders, no glow); primary actions use one solid button.
- Account grid back to 1:1 (3 columns on a 360dp phone, ~104dp cells).
- Performance tools back to Settings only (removed from Home).
- Loading screen: same animated banner + 48dp progress ring; the
  cold-start delay is now 250 ms (was 900 ms).
- Monitor latency row is labeled as network latency (muse.ai), not
  app speed; the 200-500 ms HEAD latency from Indonesia is normal.
- Update check runs at most once per 24 h (was every cold start);
  telemetry loop is 15 s (was 5 s).

### Fixed

- Add-account "+" cell and account cells now respond to taps
  (pressScale was consuming the tap before clickable).
- The multi-profile gate, warning toast and red card are deleted:
  the user's phone supports multi-profile, so the gate was the
  wrong diagnosis; the shared-profile fallback stays for phones
  that do not support it.
- Account note removed (it was saved but never shown anywhere);
  rename replaces it.
- Room review verdict: "tidak setuju" no longer counts as approval.
- Room summary quota row shows the account label, not the raw id.
- destroyWebView now clears all 9 callback maps (was 4 of 9).
- Data-saver Wi-Fi check works (ACCESS_NETWORK_STATE added).

### Removed

- Dead code: HeroMascot.kt, GlassComponents.kt, QuotaBar, StatCard,
  tapHint/tapAction, SecurityChecks root/emulator checks,
  showApprovalAlert + approvals channel, RoomSummary payload,
  RoomStatus.PAUSED, RoomStage.DONE, RoomRepository.newId,
  the guaranteed-no-op maybeAutoSync call, the duplicate shortcut
  publish at onCreate, and 50 unused i18n keys.

## [1.5.2] - 2026-12-04

### Added

- Glassmorphism home: glass side menu (Home, Profile, Customize,
  Language, Settings, Help, About) + floating glass pill navigation
  (Home, Rooms, Settings) replacing the 2-tab bar; aurora blobs
  behind the home content.
- Mascot banner card on Home (user-supplied banner, shown as-is)
  and the same banner as the cold-start loading screen with an
  animated progress ring and pseudo-3D mascot motion (rotation
  wobble + breathing scale + aurora glow pulse; static when mascot
  animation is off). The loading screen always hides after a short
  fixed delay and can never trap the user.
- Aurora glow button style (gradient following the accent, pill
  shape, soft glow, press scale) for primary actions: Add Account,
  the note-dialog save action, the add-account sheet, and the
  memory-boost action.
- Performance tools (clear cache, memory boost, sleep all) moved
  from Settings to Home; they still work the same way and remain
  available in Settings.
- Account grid cells are now 4:3 (was 1:1), glass style.
- Help screen (adding accounts, using Rooms, sleeping accounts),
  reached from the side menu; the Rooms pre-start hint
  ("open the account and log in first") is now a proper i18n key.

### Fixed

- Cannot add an account on devices without multi-profile WebView
  support: the hard block is now a warning + the sheet still opens
  (shared-profile fallback; sessions can mix — the red warning
  card stays visible).
- Cannot use Rooms: the relay now waits for the member WebView to
  reach muse.ai (up to 20 s) before checking the host, instead of
  failing on a cold WebView; the UI also warns when a member was
  never opened/logged in.
- Text size did nothing: font scale is now Compose state
  (UiSettings.fontScale) and applies immediately.

## [1.5.1] - 2026-12-04

### Fixed

- Release crash on launch (`VerifyError: Rejecting invocation, expected
  15 argument registers`): the `AppStrings` data class had 279
  constructor parameters, needing 280 Dalvik registers — over Android's
  255-register limit. It is now split into 9 small data classes per
  feature (at most 67 parameters each) held by a plain `AppStrings`
  container class, with all call sites updated to `s.<group>.<key>`.
  No string text changed in any of the 8 languages, and no other
  constructor or function in the app takes more than 100 parameters.

## [1.5.0] - 2026-12-04

### Added

- Rooms: up to 6 Muse accounts work as a team (roles: Ide/Riset,
  Scripter, Reviewer, Editor, Admin Posting, user-editable), with
  a relay that passes the transcript between them, a live
  timeline, log, results, and summary.
- Minimalist 1:1 account grid with Sleep (frees RAM by destroying
  the account's WebView; login survives), account search, notes,
  "last opened" and "quota exhausted" badges.
- Monitor / Sessions / Activity / Stats as separate screens from
  Settings > Profile; the security list is removed from Settings.
- Account shortcuts (long-press the launcher icon), home-screen
  widget with weekly quota, automatic quota sync (toggle in
  Settings > Data), weekly quota-reset reminder, session-expired
  notification, stale-WebView warning.
- Performance tools in Settings: clear cache, memory boost, sleep
  all accounts; text size, experimental page darkening, data
  saver, battery-saver mascot pause.
- Compatibility: adaptive grid columns on wide screens and
  tablets.

### Fixed

- Room relay now verifies the WebView is on muse.ai before every
  JavaScript call (a member's WebView can sit on any site opened
  from a chat link), and every call has a 15 s timeout.
- Per-turn WebView warm-up for rooms, so rooms with 4-6 members no
  longer lose members to the 3-WebView LRU limit.
- Automatic quota sync actually fires (it only ran at cold start,
  when no WebView was warm yet).
- Room timeline/log compile errors, duplicate log keys, dead press
  animation, widget refresh broadcast, double account-open from
  shortcut intents, unbounded import read, file chooser broken
  after room warm-up.
- "Erase all data" now also clears rooms and roles; deleting an
  account removes it from its rooms; roles gain a backup.

## [1.4.0] - 2026-12-04

### Added

- Rebrand to MCSafe App.
- Minimalist home layout: compact account list, more accounts
  visible at a glance.
- Settings screen: theme (Dark / Light / Device), 8 languages
  (ID, EN, JP, TH, FIL, ZH, KO, ES), accent color and density
  customization, mascot animation settings, micro-interactions.
- Anti-reversing: R8 full obfuscation, anti-debug check in release
  builds, root/emulator warnings in Monitor.
- GitHub Release publishing for release APKs.

## [1.3.0] - 2026-12-04

### Added

- Home redesign: 3D mascot hero, stats row, 7-day activity chart,
  structured account cards.
- Workspace header cleanup: rounded address bar, outlined
  quick-bar buttons.

### Fixed

- Build failure from an unresolvable animation easing symbol.

## [1.2.1] - 2026-12-04

### Fixed

- Security hardening from the audit: JS bridge host check,
  app-lock authentication, single-account mode, release signature
  check, import limits with backup restore, Safe Browsing,
  address-bar warning, muse.ai-only downloads and file chooser.
- GitHub Actions pinned to commit SHAs.

## [1.2.0] - 2026-12-04

### Added

- App rebrand with new mascot logo; package renamed to
  `com.mca.app`.

## [1.0.8] - 2026-12-04

### Added

- App lock (biometric / PIN), low-quota warning at 80% usage,
  account export/import, wipe all data, version shown in Monitor.

## [1.0.7] - 2026-12-04

### Added

- Address bar with host display and per-account Logout button.

## [1.0.6] - 2026-12-04

### Fixed

- Login and multi-account: all https navigation stays in the
  WebView; new WebViews now load their URL on creation.
