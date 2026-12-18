package com.mca.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mca.app.BuildConfig

const val MCSAFE_GITHUB_URL = "https://github.com/Tiiezhu/mcsafe-app"

/**
 * About screen (v1.5.3, brief §5): version, GitHub, update check,
 * auto-update switch, changelog and privacy policy. Reached from
 * drawer item 7.
 */
@Composable
fun AboutScreen(
    updateState: UpdateState,
    onCheckUpdate: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    var autoUpdate by remember { mutableStateOf(UiPrefs.isAutoUpdateCheck(context)) }
    var showChangelog by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        SettingsCard {
            InfoRowText(s.settings.aboutVersion, BuildConfig.VERSION_NAME)
            NavRow(s.settings.aboutGithub) { onOpenUrl(MCSAFE_GITHUB_URL) }
            NavRow(s.settings.aboutCheckUpdate) { onCheckUpdate() }
            Column(modifier = Modifier.padding(16.dp)) {
                when (val state = updateState) {
                    UpdateState.Checking -> Text(
                        s.settings.updateChecking,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    UpdateState.Latest -> Text(
                        s.settings.updateLatest,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    is UpdateState.Available -> {
                        Text(
                            "${s.settings.updateAvailable} ${state.tag}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        SecondaryButton(
                            text = s.settings.updateOpenReleases,
                            onClick = { onOpenUrl(state.url) },
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    UpdateState.Failed -> Text(
                        s.settings.updateFailed,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    else -> Unit
                }
            }
            SwitchRow(
                label = s.settings.autoUpdate,
                hint = s.misc.autoUpdateDesc,
                checked = autoUpdate,
                onCheckedChange = {
                    autoUpdate = it
                    UiPrefs.setAutoUpdateCheck(context, it)
                }
            )
        }
        SettingsCard {
            NavRow(s.settings.aboutChangelog) { showChangelog = true }
            NavRow(s.settings.aboutPrivacy) { showPrivacy = true }
        }
    }
    if (showChangelog) {
        AlertDialog(
            onDismissRequest = { showChangelog = false },
            title = { Text(s.settings.changelogTitle) },
            text = {
                // v1.6.1: dialog bisa di-scroll (dulu teks panjang
                // terpotong) + spasi paragraf rapi via lineHeight.
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                        .heightIn(max = 480.dp)
                ) {
                    Text(
                        "1.7.2 (baru): Fallback pengunduh HTTPS dalam aplikasi saat " +
                            "DownloadManager gagal di Android 15 / OEM ROM — file diunduh " +
                            "langsung di latar belakang ke folder Downloads (streaming 64 KB, " +
                            "batas 2 GB, nama unik tanpa menimpa, parsial dihapus bila gagal). " +
                            "Redirect diikuti manual khusus HTTPS maks 5 hop; cookie sesi " +
                            "hanya untuk muse.ai dan dicabut permanen saat redirect lintas host. " +
                            "Jalur DownloadManager diperketat (normalisasi MIME + sanitasi " +
                            "header), jalur blob:/data: kini punya fallback XMLHttpRequest, " +
                            "dan toast gagal menampilkan kode diagnostik singkat tanpa URL/cookie.\n\n" +
                            "1.7.1: Unduhan HTTPS kini benar-benar berjalan untuk tautan " +
                            "penyimpanan bertanda tangan dan situs HTTPS mana pun di WebView " +
                            "(masuk folder Downloads dengan notifikasi sistem, tanpa buka/instal " +
                            "otomatis; HTTP/cleartext tetap diblokir). Cookie sesi tetap HANYA " +
                            "dikirim ke muse.ai dan tidak pernah ke host lain. Lampiran blob:/data: " +
                            "kini terunduh lewat bridge JS sekali-pakai ber-nonce (batas 200 MB, " +
                            "nama file disanitasi & unik tanpa menimpa, parsial dihapus bila gagal). " +
                            "Navigasi non-HTTPS juga diperketat: hanya tel/mailto/sms/smsto/geo " +
                            "yang boleh keluar, skema seperti intent/file/javascript diblokir. " +
                            "Trade-off: situs HTTPS di WebView bisa memicu unduhan yang terlihat " +
                            "notifikasinya seperti browser, tanpa buka/instal otomatis.\n\n" +
                            "1.7.0: Tampilan dibuat ulang neumorphism + claymorphism — " +
                            "permukaan lembut timbul/cekung, gaya tema baru Lembut jadi bawaan " +
                            "(gaya lama tetap bisa dipilih di Kostumisasi), kartu akun aktif " +
                            "gradasi, tab bawah Akun/Aktivitas/Ruang/Pengaturan, drawer baru " +
                            "dengan mode gelap + kunci aplikasi, sheet ganti akun cepat dari " +
                            "avatar header, toggle dan kolom teks cekung. Semua fitur lama tetap " +
                            "ada: wallpaper kustom, banner profil + zoom, transparansi kartu, " +
                            "Grid/Daftar, Jadwal Agentic, Kantor.\n\n" +
                            "1.6.3: Foto profil video/GIF kini " +
                            "benar-benar terpotong lingkaran — clip " +
                            "Compose tidak memotong AndroidView, jadi " +
                            "video kini memakai TextureView + MediaPlayer " +
                            "dan GIF dipotong native, dengan zoom foto " +
                            "profil 1x-2x di Kostumisasi. Kartu beranda " +
                            "(akun, Tambah Akun, Ruang) kini bisa dibuat " +
                            "transparan sampai 80% lewat slider di " +
                            "Kostumisasi, supaya wallpaper terlihat; " +
                            "border kartu tetap 1dp. Catatan Perubahan " +
                            "kini tampil rapi, semua pemisah paragraf " +
                            "sudah baris baru asli.\n\n" +
                            "1.6.2: Ganti latar banner dan ganti " +
                            "foto profil kini berfungsi untuk file " +
                            ".jpg/.png biasa — deteksi jenis file " +
                            "tidak lagi hanya mengandalkan MIME: " +
                            "MIME, ekstensi nama file, lalu magic " +
                            "byte (JPEG, PNG, GIF, WebP, BMP, " +
                            "HEIC/HEIF, AVIF, MP4, MOV, WebM, 3GP, " +
                            "MKV). Juga diperbaiki: file sementara " +
                            "salinan sempat ikut terhapus sebelum " +
                            "rename, sehingga simpan selalu gagal. " +
                            "Toast gagal kini menyebutkan " +
                            "alasannya. Warna teks kini mengubah " +
                            "warna teks UTAMA (nama akun, judul " +
                            "\"Akun\", baris hitungan) — teks banner " +
                            "kembali selalu putih. Pilihan: Ikuti " +
                            "tema, Ikuti aksen, Hitam, Putih " +
                            "(Hitam/Putih menyesuaikan tema supaya " +
                            "tidak pernah hilang).\n\n" +
                            "1.6.1: Banner beranda kini beberapa " +
                            "bagian — foto/video profil 1:1 yang bisa " +
                            "diganti dari perangkat (default maskot), " +
                            "jam + tanggal live zona waktu perangkat, " +
                            "info versi aplikasi, latar banner bisa " +
                            "diganti foto/video, dan baris status " +
                            "Aktif/Idle/Sleep dengan dot berdenyut. " +
                            "Catatan Perubahan kini tampil rapi " +
                            "(paragraf terpisah dan bisa di-scroll). " +
                            "Kostumisasi kini punya Gaya teks — font " +
                            "sistem (Sans/Serif/Monospace) dan warna " +
                            "teks banner. Kantor kini punya figur " +
                            "pseudo-3D yang bisa dipilih " +
                            "(Robot/Maskot/Foto) plus foto/video per " +
                            "anggota.\n\n" +
                            "1.6.0: Beranda ala Musang — wallpaper " +
                        "(4 preset gradasi atau foto/GIF/video dari " +
                        "perangkat), toggle Grid/Daftar, pill status " +
                        "akun dari data nyata (Aktif/Idle/Sleep/Sesi " +
                        "habis), dan layar Jadwal Agentic di Profil.\n\n" +
                        "1.5.15: Bila tombol obrolan baru " +
                        "tetap tidak ketemu, Room kini mencoba " +
                        "pindah ke halaman thread baru (/thread/new) " +
                        "— jalur yang sama seperti mengetuk tombol " +
                        "'+' di samping daftar obrolan. Room hanya " +
                        "mengirim pesan bila halaman baru sudah " +
                        "terbuka DAN kolom ketik sudah siap; bila " +
                        "tidak, Room tetap berhenti dengan aman " +
                        "tanpa mengetik ke chat lamamu. Log mencatat " +
                        "\"New-chat navigate — /thread/new\" bila " +
                        "jalur ini berhasil.\n\n" +
                        "1.5.14: Pencarian tombol obrolan " +
                        "baru kini juga mengintip ke dalam shadow " +
                        "root — tempat yang tidak bisa dilihat " +
                        "pencarian biasa. Bila tombol tetap tidak " +
                        "ketemu, Log kini mencatat empat baris: " +
                        "daftar tombol, struktur header/sidebar, " +
                        "struktur area konten utama, plus daftar " +
                        "shadow host dan iframe di halaman (tanpa " +
                        "isi chat pribadi).\n\n" +
                        "1.5.13: Batas daftar diagnostik naik " +
                        "dari 40 jadi 80 butir — daftar sebelumnya " +
                        "terpotong di tengah dan menyembunyikan " +
                        "ujungnya. Log kini mencatat tiga baris bila " +
                        "tombol tetap tidak ketemu: daftar tombol, " +
                        "struktur header/sidebar, plus struktur area " +
                        "konten utama (tanpa isi chat pribadi). " +
                        "Pencarian tombol juga kini memeriksa kotak " +
                        "div/span yang bisa diklik dan berlabel " +
                        "pendek.\n\n" +
                        "1.5.12: Setelah membuka panel daftar " +
                        "obrolan, Ruang kini menunggu 3 detik supaya " +
                        "isi panel selesai dimuat sebelum mencari " +
                        "tombol obrolan baru — daftar sebelumnya masih " +
                        "menunjukkan 'Memuat...' saat dicari. Bila " +
                        "tetap tidak ketemu, Log kini mencatat dua " +
                        "baris: daftar tombol plus struktur " +
                        "header/sidebar (tanpa isi chat pribadi).\n\n" +
                        "1.5.11: Ruang kini membuka panel daftar " +
                        "obrolan dulu sebelum mencari tombol obrolan " +
                        "baru — daftar lengkap 32 tombol tidak memuat " +
                        "tombol itu, jadi kemungkinan besar ia berada " +
                        "di dalam panel yang masih tertutup. Diagnostik " +
                        "juga kini mencatat elemen yang hanya punya " +
                        "tooltip.\n\n" +
                        "1.5.10: Baris diagnostik di tab Log tidak " +
                        "lagi terpotong di tengah — sebelumnya teks tiap " +
                        "entri dipangkas 500 karakter saat disimpan, jadi " +
                        "daftar tombol yang panjang berhenti di 'Kabar |' " +
                        "dan 8 tombol terakhir tidak pernah terlihat. " +
                        "Kini batasnya 2000 karakter, cukup untuk seluruh " +
                        "daftar tombol.\n\n" +
                        "1.5.9: Latar layar kini dicat dari tema " +
                        "yang aktif — sebelumnya tidak ada yang mengecat " +
                        "latar, jadi yang terlihat adalah latar gelap " +
                        "bawaan dan Terang terasa 'masih gelap' walau " +
                        "tombol dan teksnya sudah terang. Kini Terang " +
                        "menampilkan kertas hangat di seluruh layar dan " +
                        "bilah sistem mengikuti tema. Diagnostik new-chat " +
                        "juga ditingkatkan: tombol tanpa nama kini " +
                        "tercatat sebagai tombol ikon, dan elemen apa " +
                        "pun yang punya aria-label ikut terdaftar.\n\n" +
                        "1.5.8: Pengguna lama yang masih tersimpan " +
                        "Midnight (default lama v1.5.6, bukan pilihanmu) " +
                        "otomatis pindah ke Terang sekali saja saat " +
                        "pertama buka — kalau kamu memang memilih " +
                        "Midnight di Kostumisasi setelah ini, pilihanmu " +
                        "tetap bertahan. Teks Log juga lebih terbaca di " +
                        "mode gelap: baris peringatan kini hijau terang " +
                        "yang kontras, bukan biru redup.\n\n" +
                        "1.5.7 (baru): Deteksi tombol new-chat dicoba 3x " +
                        "dengan label yang lebih luas, dan bila tetap " +
                        "tidak ketemu, run mencatat tombol apa saja yang " +
                        "ada di halaman sebelum berhenti — supaya " +
                        "perbaikan berikutnya tepat sasaran. Terang kini " +
                        "jadi tema default (tetap terang walau HP mode " +
                        "gelap) dengan permukaan kertas hangat yang lebih " +
                        "lembut di mata.\n\n" +
                        "1.5.6 (baru): Ruang tidak lagi langsung selesai bila " +
                        "anggotanya menunjuk peran yang sudah dihapus — run " +
                        "berhenti dengan pesan yang jelas, dan menerapkan " +
                        "template juga memperbaiki ruang lama. Tiap anggota " +
                        "di tampilan run kini punya tombol Chat. Kostumisasi " +
                        "kini punya 4 gaya tema: Midnight, Material You " +
                        "(warna mengikuti wallpaper, Android 12+), Terang, " +
                        "dan Grafit — Terang menjawab layout yang terlalu " +
                        "gelap, dan hijau dot Aktif dilunakkan. Form Ruang " +
                        "lebih lega dan peran tiap anggota selalu terlihat.\n\n" +
                        "1.5.5 — Template peran kini MENGGANTI, bukan " +
                        "menggabung — peran lama dihapus dulu sebelum template " +
                        "diterapkan, dan \"Kosong\" berarti jangan terapkan " +
                        "template. Tombol kembali Ruang kini selalu bisa keluar " +
                        "ke dashboard, termasuk tombol back sistem. Relay tidak " +
                        "lagi mengetik ke chat privat bila tombol new-chat " +
                        "tidak ketemu — run berhenti dengan pesan yang jelas. " +
                        "Anggota yang sehat tapi belum pernah dibuka tidak lagi " +
                        "tampil tidur di Kantor. Instruksi peran Tim Konten " +
                        "mengikuti bahasa aplikasi (Indonesia bila aplikasinya " +
                        "Indonesia).\n\n" +
                        "1.5.4 — Layar Kantor untuk melihat tim ruang " +
                        "bekerja: meja tiap anggota dengan status asli dari " +
                        "relay, cubit untuk zoom, ketuk meja untuk fokus. " +
                        "Template peran Tim Konten dengan 8 peran, dan batas " +
                        "anggota ruang naik dari 6 menjadi 8.\n\n" +
                        "1.5.3 — Banner maskot kini beranimasi (bergerak " +
                        "pelan, partikel, orbit) dan bisa disentuh untuk " +
                        "berputar. Menu samping kini berisi 7 layar terpisah: " +
                        "Beranda, Profil, Kostumisasi, Bahasa, Pengaturan, " +
                        "Bantuan, Tentang. Penambahan akun kedua tidak lagi " +
                        "diblokir. Nama akun kini bisa diubah (catatan akun " +
                        "dihapus). Daftar akun kembali 1:1 agar lebih banyak " +
                        "muat berdampingan. Layar loading tidak lagi menahan " +
                        "900 ms. Warna aplikasi diganti ke palet Midnight " +
                        "ledger yang lebih tenang. Fitur yang tidak terpakai " +
                        "dan kode mati dibersihkan.\n\n" +
                        "1.5.2 — Glassmorphism home (glass side menu + " +
                        "floating navigation, aurora buttons, mascot banner, " +
                        "loading screen), performance tools moved to Home, " +
                        "4:3 account grid, Help screen.\n\n" +
                        "1.5.1 — Fix release crash on launch (VerifyError): " +
                        "strings table split into small per-feature groups; " +
                        "no text changed.\n\n" +
                        "1.5.0 — Minimalist 1:1 account grid with Sleep, " +
                        "separate Monitor / Sessions / Activity / Stats " +
                        "screens, account shortcuts, auto quota sync, " +
                        "performance tools (clear cache, memory boost, " +
                        "sleep all), text size, experimental page darkening, " +
                        "data saver.",
                    lineHeight = 20.sp
                )
                }
            },
            confirmButton = {
                TextButton(onClick = { showChangelog = false }) { Text("OK") }
            }
        )
    }
    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false },
            title = { Text(s.settings.privacyTitle) },
            text = { Text(s.settings.privacyBody) },
            confirmButton = {
                TextButton(onClick = { showPrivacy = false }) { Text("OK") }
            }
        )
    }
}
