package com.mca.app.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.SurfaceTexture
import android.graphics.drawable.AnimatedImageDrawable
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.io.SequenceInputStream

/**
 * Wallpaper beranda ala Musang (v1.6.0): 4 preset gradasi Compose
 * bawaan + satu wallpaper kustom dari perangkat (foto / GIF /
 * video). Tanpa dependensi baru: foto/GIF lewat ImageDecoder +
 * BitmapFactory, video lewat VideoView framework.
 *
 * Kustom disimpan sebagai SALINAN di internal storage aplikasi
 * (filesDir), bukan URI SAF — URI pilihan bisa kehilangan izin
 * setelah restart, salinan tidak. Pilihan (preset + kustom)
 * disimpan di UiPrefs, file prefs yang sama dengan akun.
 * Tidak ada konten chat, token, atau cookie yang disentuh di sini.
 */
enum class HomeWallpaper(val id: String, val label: String) {
    NONE("none", ""),
    SUNSET("sunset", "Senja"),
    FOREST("forest", "Hutan"),
    OCEAN("ocean", "Laut"),
    NIGHT("night", "Malam");

    companion object {
        fun fromId(id: String): HomeWallpaper =
            entries.firstOrNull { it.id == id } ?: NONE
    }

    /** Dua warna gradasi vertikal preset (NONE tidak dipakai). */
    val gradient: Pair<Color, Color>
        get() = when (this) {
            SUNSET -> Color(0xFF3B2F6B) to Color(0xFFE2725B)
            FOREST -> Color(0xFF0F3D2E) to Color(0xFF7FB069)
            OCEAN -> Color(0xFF0B3954) to Color(0xFF4EA8DE)
            NIGHT -> Color(0xFF0A1424) to Color(0xFF2B3A55)
            NONE -> Color.Transparent to Color.Transparent
        }
}

/** Wallpaper kustom: kind "image" | "gif" | "video", file di filesDir. */
data class CustomWallpaper(val kind: String, val fileName: String)

object WallpaperStore {
    const val MAX_WALLPAPER_BYTES = 50L * 1024L * 1024L
    private const val FILE_PREFIX = "wallpaper_custom"
    // v1.6.1: prefix media lain — foto profil banner, latar
    // banner, dan foto per anggota Kantor ("office_avatar_<id>").
    const val BANNER_PROFILE_PREFIX = "banner_profile"
    const val BANNER_BG_PREFIX = "banner_bg"

    class TooBig : Exception("wallpaper too big")
    // reason = token mentah yang tidak dikenali (".xyz" atau MIME),
    // ditampilkan di toast supaya user tahu kenapa ditolak.
    class Unsupported(val reason: String? = null) : Exception("wallpaper type unsupported")

    fun customFile(context: Context, fileName: String): File =
        File(context.filesDir, fileName)

    /** Prefix file avatar Kantor untuk satu akun (id dibersihkan). */
    fun officeAvatarPrefix(accountId: String): String =
        "office_avatar_" + accountId.filter { it.isLetterOrDigit() || it == '-' || it == '_' }

    // Ekstensi gambar/video yang diterima (v1.6.2). "jpeg"
    // dinormalisasi ke "jpg" supaya nama file salinan konsisten.
    private val EXT_TO_TYPE: Map<String, Pair<String, String>> = mapOf(
        "jpg" to ("image" to "jpg"),
        "jpeg" to ("image" to "jpg"),
        "png" to ("image" to "png"),
        "webp" to ("image" to "webp"),
        "gif" to ("gif" to "gif"),
        "bmp" to ("image" to "bmp"),
        "heic" to ("image" to "heic"),
        "heif" to ("image" to "heif"),
        "avif" to ("image" to "avif"),
        "mp4" to ("video" to "mp4"),
        "mov" to ("video" to "mov"),
        "webm" to ("video" to "webm"),
        "3gp" to ("video" to "3gp"),
        "mkv" to ("video" to "mkv")
    )

    // MIME yang dikenali. MIME generik (null,
    // "application/octet-stream") TIDAK ada di sini — ia jatuh ke
    // jalur ekstensi / magic byte, bukan langsung ditolak (v1.6.2:
    // galeri/file manager di HP sering mengirim MIME null,
    // "image/jpg", atau octet-stream untuk .jpg/.png biasa).
    private val MIME_TO_TYPE: Map<String, Pair<String, String>> = mapOf(
        "image/jpeg" to ("image" to "jpg"),
        "image/jpg" to ("image" to "jpg"),
        "image/png" to ("image" to "png"),
        "image/x-png" to ("image" to "png"),
        "image/webp" to ("image" to "webp"),
        "image/gif" to ("gif" to "gif"),
        "image/bmp" to ("image" to "bmp"),
        "image/x-ms-bmp" to ("image" to "bmp"),
        "image/heic" to ("image" to "heic"),
        "image/heif" to ("image" to "heif"),
        "image/avif" to ("image" to "avif"),
        "video/mp4" to ("video" to "mp4"),
        "video/quicktime" to ("video" to "mov"),
        "video/x-quicktime" to ("video" to "mov"),
        "video/webm" to ("video" to "webm"),
        "video/3gpp" to ("video" to "3gp"),
        "video/3gpp2" to ("video" to "3gp"),
        "video/x-matroska" to ("video" to "mkv")
    )

    /** Nama tampilan file dari provider, atau segmen terakhir URI. */
    private fun displayName(context: Context, uri: Uri): String? {
        runCatching {
            context.contentResolver.query(
                uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
            ?.takeIf { it.isNotBlank() }
    }

    /**
     * Sniffing magic byte (16 byte pertama). Mengembalikan
     * (kind, ekstensi) — ekstensi null untuk EBML, karena WebM
     * dan MKV memakai magic yang sama dan hanya bisa dibedakan
     * dari ekstensi/MIME. Magic adalah kebenaran dasar: bila ia
     * ada dan bertentangan dengan MIME/ekstensi, magic yang menang.
     */
    private fun sniffMagic(header: ByteArray, len: Int): Pair<String, String?>? {
        fun bytesAt(offset: Int, text: String): Boolean {
            if (len < offset + text.length) return false
            return text.indices.all {
                header[offset + it] == text[it].code.toByte()
            }
        }
        if (len >= 3 && header[0] == 0xFF.toByte() &&
            header[1] == 0xD8.toByte() && header[2] == 0xFF.toByte()
        ) return "image" to "jpg" // JPEG
        if (len >= 8 && header[0] == 0x89.toByte() &&
            header[1] == 0x50.toByte() && header[2] == 0x4E.toByte() &&
            header[3] == 0x47.toByte()
        ) return "image" to "png" // PNG
        if (len >= 6 && bytesAt(0, "GIF8")) return "gif" to "gif"
        if (len >= 12 && bytesAt(0, "RIFF") && bytesAt(8, "WEBP")) {
            return "image" to "webp"
        }
        if (len >= 2 && header[0] == 0x42.toByte() &&
            header[1] == 0x4D.toByte()
        ) return "image" to "bmp" // "BM"
        if (len >= 12 && bytesAt(4, "ftyp")) {
            val brand = String(header, 8, 4, Charsets.US_ASCII)
            return when (brand) {
                "heic", "heix", "hevc", "hevx" -> "image" to "heic"
                "mif1", "msf1" -> "image" to "heif"
                "avif", "avis" -> "image" to "avif"
                "isom", "iso2", "mp41", "mp42", "M4V ", "M4A ",
                "dash", "avc1" -> "video" to "mp4"
                "qt  " -> "video" to "mov"
                "3gp4", "3gp5", "3gpp", "3gg6" -> "video" to "3gp"
                else -> null
            }
        }
        if (len >= 4 && header[0] == 0x1A.toByte() &&
            header[1] == 0x45.toByte() && header[2] == 0xDF.toByte() &&
            header[3] == 0xA3.toByte()
        ) return "video" to null // EBML: WebM atau MKV
        return null
    }

    /**
     * Salin pilihan user ke internal storage. Blokir (panggil dari
     * Dispatchers.IO): baca dengan batas seperti impor akun — file
     * raksasa ditolak sebelum memenuhi memori. Jenis file
     * ditentukan berlapis (v1.6.2): (a) MIME resolver bila ada,
     * (b) ekstensi nama file (case-insensitive), (c) sniffing
     * magic byte — MIME null/generik tidak lagi langsung ditolak.
     * File lama dihapus hanya bila salinan baru berhasil.
     * [filePrefix] memilih keluarga media (default wallpaper
     * beranda).
     */
    fun saveCustom(
        context: Context,
        uri: Uri,
        filePrefix: String = FILE_PREFIX
    ): Result<CustomWallpaper> {
        val mime = context.contentResolver.getType(uri)
            ?.lowercase()?.trim()
        val mimeType = mime?.let { MIME_TO_TYPE[it] }
        val name = displayName(context, uri)
        val ext = name?.substringAfterLast('.', "")
            ?.lowercase()?.takeIf { it.isNotEmpty() && it != name?.lowercase() }
        val extType = ext?.let { EXT_TO_TYPE[it] }
        val tmp = File(context.filesDir, "$filePrefix.tmp")
        return runCatching {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw Unsupported()
            input.use { stream ->
                // Baca 16 byte pertama untuk sniffing, lalu salin
                // semuanya (header + sisa) lewat SequenceInputStream
                // supaya tidak ada byte yang hilang.
                val header = ByteArray(16)
                var headerLen = 0
                while (headerLen < 16) {
                    val n = stream.read(header, headerLen, 16 - headerLen)
                    if (n < 0) break
                    headerLen += n
                }
                val magic = sniffMagic(header, headerLen)
                val (kind, fileExt) = when {
                    magic != null -> magic.first to
                        (magic.second ?: extType?.second ?: mimeType?.second ?: "webm")
                    mimeType != null -> mimeType
                    extType != null -> extType
                    else -> {
                        val reason = when {
                            ext != null -> ".$ext"
                            mime != null -> mime
                            else -> null
                        }
                        throw Unsupported(reason)
                    }
                }
                val fileName = "$filePrefix.$fileExt"
                SequenceInputStream(
                    ByteArrayInputStream(header, 0, headerLen), stream
                ).use { all ->
                    tmp.outputStream().use { out ->
                        val buffer = ByteArray(8192)
                        var total = 0L
                        while (true) {
                            val n = all.read(buffer)
                            if (n < 0) break
                            total += n
                            if (total > MAX_WALLPAPER_BYTES) throw TooBig()
                            out.write(buffer, 0, n)
                        }
                        if (total == 0L) throw Unsupported()
                    }
                }
                // Salinan baru utuh: hapus file lama, lalu pakai nama final.
                deleteCustom(context, filePrefix)
                if (!tmp.renameTo(File(context.filesDir, fileName))) {
                    throw Unsupported()
                }
                // Izin baca persisten tidak diperlukan lagi (sudah salinan),
                // tapi lepaskan bila ada supaya tidak menumpuk.
                runCatching {
                    context.contentResolver.releasePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                CustomWallpaper(kind, fileName)
            }
        }.onFailure {
            tmp.delete()
            if (it !is TooBig && it !is Unsupported) return Result.failure(Unsupported())
        }
    }

    fun deleteCustom(context: Context, filePrefix: String = FILE_PREFIX) {
        // v1.6.2: JANGAN hapus file ".tmp" — saveCustom menulis
        // salinan baru ke "$filePrefix.tmp" DULU, lalu memanggil
        // deleteCustom untuk menghapus file lama SEBELUM rename.
        // Tanpa pengecualian ini, tmp ikut terhapus dan rename
        // selalu gagal (semua simpan media gagal walau MIME-nya
        // valid — penyebab kedua di balik laporan user v1.6.1).
        context.filesDir.listFiles()
            ?.filter { it.name.startsWith(filePrefix) && !it.name.endsWith(".tmp") }
            ?.forEach { it.delete() }
    }

    /** Foto diperkecil ke sisi terpanjang ~1080px supaya hemat RAM. */
    fun decodeBitmap(file: File, maxDim: Int = 1080): Bitmap? {
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val largest = maxOf(bounds.outWidth, bounds.outHeight)
        if (largest <= 0) return null
        var sample = 1
        while (largest / sample > maxDim) sample *= 2
        return BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample }
        )
    }
}

/**
 * Latar beranda: wallpaper kustom (bila ada) menang atas preset;
 * preset gradasi bila tidak ada kustom; tanpa wallpaper bila
 * preset NONE. Selalu ditutup scrim gelap tipis supaya teks dan
 * kartu di atasnya tetap terbaca. Video loop + bisu, berhenti
 * saat komposisi dilepas (pindah layar / aplikasi ditutup).
 */
@Composable
fun HomeWallpaperBackground(
    preset: HomeWallpaper,
    customKind: String?,
    customFileName: String?,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val customFile = remember(customFileName) {
        customFileName?.let { WallpaperStore.customFile(context, it) }
            ?.takeIf { it.exists() }
    }
    if (customFile == null && preset == HomeWallpaper.NONE) return
    Box(modifier = modifier.fillMaxSize()) {
        when {
            customFile != null && customKind == "video" -> {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setVideoPath(customFile.absolutePath)
                            setOnPreparedListener { mp ->
                                mp.isLooping = true
                                mp.setVolume(0f, 0f)
                                start()
                            }
                            // File rusak: diam saja, skema warna
                            // di belakang tetap jadi latar.
                            setOnErrorListener { _, _, _ -> true }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    onRelease = { it.stopPlayback() }
                )
            }
            customFile != null && customKind == "gif" -> {
                AndroidView(
                    factory = { ctx ->
                        ImageView(ctx).apply {
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            val drawable = runCatching {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                    ImageDecoder.decodeDrawable(
                                        ImageDecoder.createSource(customFile)
                                    ).also {
                                        (it as? AnimatedImageDrawable)?.start()
                                    }
                                } else null
                            }.getOrNull()
                            if (drawable != null) setImageDrawable(drawable)
                            else setImageBitmap(WallpaperStore.decodeBitmap(customFile))
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    onRelease = { (it.drawable as? AnimatedImageDrawable)?.stop() }
                )
            }
            customFile != null -> {
                var bitmap by remember(customFileName) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(customFileName) {
                    bitmap = withContext(Dispatchers.IO) {
                        WallpaperStore.decodeBitmap(customFile)
                    }
                }
                bitmap?.let {
                    Image(
                        bitmap = it.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            else -> {
                val (top, bottom) = preset.gradient
                Box(
                    modifier = Modifier.fillMaxSize()
                        .background(Brush.verticalGradient(listOf(top, bottom)))
                )
            }
        }
        // Scrim: teks beranda harus terbaca di atas foto/video terang.
        Box(
            modifier = Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = 0.25f))
        )
    }
}

/**
 * Satu media kustom (foto / GIF / video) mengisi batas yang
 * diberikan, center-crop (v1.6.1 — dipakai foto profil banner
 * 1:1 dan avatar anggota Kantor). Foto/GIF lewat ImageDecoder +
 * BitmapFactory, video lewat VideoView framework (loop + bisu,
 * berhenti saat komposisi dilepas). File rusak: tidak menggambar
 * apa-apa, pemanggil menampilkan fallback-nya sendiri.
 *
 * v1.6.3: [clip] + [zoom]. Clip Compose TIDAK memotong platform
 * view — VideoView/ImageView di dalam AndroidView menggambar
 * menembus `.clip()` pemanggil, jadi foto profil video/GIF
 * meluber keluar lingkaran. Bentuk diteruskan ke sini dan
 * diterapkan native (clipToOutline + outlineProvider). Video di
 * bentuk tertutup memakai TextureView + MediaPlayer (view biasa,
 * jadi clip + scale berlaku); VideoView adalah SurfaceView yang
 * lapisannya tidak bisa dipotong. [zoom] (1x–2x) diterapkan di
 * DALAM bentuk, jadi tidak meluber.
 */
enum class MediaClip { NONE, CIRCLE, ROUNDED }

@Composable
fun CustomMediaBox(
    kind: String?,
    fileName: String?,
    modifier: Modifier = Modifier,
    clip: MediaClip = MediaClip.NONE,
    cornerRadiusDp: Float = 20f,
    zoom: Float = 1f
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val file = remember(fileName) {
        fileName?.let { WallpaperStore.customFile(context, it) }?.takeIf { it.exists() }
    }
    if (file == null) return
    // Player + Surface video TextureView — dideklarasi di sini
    // (bukan di branch) supaya hook tidak kondisional.
    var videoPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var videoSurface by remember { mutableStateOf<Surface?>(null) }
    when (kind) {
        "video" -> {
            if (clip == MediaClip.NONE) {
                // Tanpa bentuk tertutup: VideoView seperti sebelumnya.
                // key() supaya ganti file benar-benar memuat ulang.
                key(fileName) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setVideoPath(file.absolutePath)
                                setOnPreparedListener { mp ->
                                    mp.isLooping = true
                                    mp.setVolume(0f, 0f)
                                    start()
                                }
                                setOnErrorListener { _, _, _ -> true }
                            }
                        },
                        modifier = modifier,
                        onRelease = { it.stopPlayback() }
                    )
                }
            } else {
                // Bentuk tertutup: TextureView + MediaPlayer.
                key(fileName) {
                    AndroidView(
                        factory = { ctx ->
                            TextureView(ctx).also { textureView ->
                                textureView.clipToOutline = true
                                textureView.outlineProvider =
                                    mediaOutlineProvider(clip, cornerRadiusDp)
                                textureView.scaleX = zoom
                                textureView.scaleY = zoom
                                textureView.surfaceTextureListener =
                                    object : TextureView.SurfaceTextureListener {
                                        override fun onSurfaceTextureAvailable(
                                            surface: SurfaceTexture,
                                            width: Int,
                                            height: Int
                                        ) {
                                            videoPlayer?.release()
                                            videoSurface?.release()
                                            videoSurface = Surface(surface)
                                            videoPlayer = MediaPlayer().apply {
                                                setDataSource(file.absolutePath)
                                                setSurface(videoSurface)
                                                isLooping = true
                                                setVolume(0f, 0f)
                                                setOnPreparedListener { mp ->
                                                    applyCenterCrop(
                                                        textureView,
                                                        mp.videoWidth,
                                                        mp.videoHeight
                                                    )
                                                    mp.start()
                                                }
                                                setOnVideoSizeChangedListener { _, vw, vh ->
                                                    applyCenterCrop(textureView, vw, vh)
                                                }
                                                setOnErrorListener { _, _, _ -> true }
                                                prepareAsync()
                                            }
                                        }

                                        override fun onSurfaceTextureSizeChanged(
                                            surface: SurfaceTexture,
                                            width: Int,
                                            height: Int
                                        ) {
                                            videoPlayer?.let {
                                                applyCenterCrop(
                                                    textureView,
                                                    it.videoWidth,
                                                    it.videoHeight
                                                )
                                            }
                                        }

                                        override fun onSurfaceTextureDestroyed(
                                            surface: SurfaceTexture
                                        ): Boolean {
                                            videoPlayer?.release()
                                            videoPlayer = null
                                            videoSurface?.release()
                                            videoSurface = null
                                            return true
                                        }

                                        override fun onSurfaceTextureUpdated(
                                            surface: SurfaceTexture
                                        ) = Unit
                                    }
                            }
                        },
                        update = { view ->
                            view.scaleX = zoom
                            view.scaleY = zoom
                        },
                        modifier = modifier,
                        onRelease = {
                            videoPlayer?.release()
                            videoPlayer = null
                            videoSurface?.release()
                            videoSurface = null
                        }
                    )
                }
            }
        }
        "gif" -> {
            key(fileName) {
                AndroidView(
                    factory = { ctx ->
                        ImageView(ctx).apply {
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            if (clip != MediaClip.NONE) {
                                clipToOutline = true
                                outlineProvider =
                                    mediaOutlineProvider(clip, cornerRadiusDp)
                            }
                            scaleX = zoom
                            scaleY = zoom
                            val drawable = runCatching {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                    ImageDecoder.decodeDrawable(
                                        ImageDecoder.createSource(file)
                                    ).also {
                                        (it as? AnimatedImageDrawable)?.start()
                                    }
                                } else null
                            }.getOrNull()
                            if (drawable != null) setImageDrawable(drawable)
                            else setImageBitmap(WallpaperStore.decodeBitmap(file))
                        }
                    },
                    update = { view ->
                        view.scaleX = zoom
                        view.scaleY = zoom
                    },
                    modifier = modifier,
                    onRelease = { (it.drawable as? AnimatedImageDrawable)?.stop() }
                )
            }
        }
        else -> {
            var bitmap by remember(fileName) { mutableStateOf<Bitmap?>(null) }
            LaunchedEffect(fileName) {
                bitmap = withContext(Dispatchers.IO) {
                    WallpaperStore.decodeBitmap(file)
                }
            }
            bitmap?.let {
                // Zoom diterapkan pada Image (anak) — clip pemanggil
                // ada di modifier Box ini, jadi zoom tidak meluber.
                Box(modifier = modifier) {
                    Image(
                        bitmap = it.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                            .graphicsLayer {
                                scaleX = zoom
                                scaleY = zoom
                            }
                    )
                }
            }
        }
    }
}

/** Outline native untuk bentuk potongan (v1.6.3). */
private fun mediaOutlineProvider(
    clip: MediaClip,
    cornerRadiusDp: Float
): ViewOutlineProvider =
    object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            when (clip) {
                MediaClip.CIRCLE ->
                    outline.setOval(0, 0, view.width, view.height)
                MediaClip.ROUNDED ->
                    outline.setRoundRect(
                        0, 0, view.width, view.height,
                        cornerRadiusDp * view.resources.displayMetrics.density
                    )
                MediaClip.NONE ->
                    outline.setRect(0, 0, view.width, view.height)
            }
        }
    }

/**
 * Center-crop untuk TextureView (v1.6.3): video diskalakan seragam
 * supaya sisi terpendeknya mengisi view (bukan diregang).
 * Transform tambahan = skala terbesar / terkecil, di tengah view.
 */
private fun applyCenterCrop(view: TextureView, videoW: Int, videoH: Int) {
    val vw = view.width.toFloat()
    val vh = view.height.toFloat()
    if (vw <= 0f || vh <= 0f || videoW <= 0 || videoH <= 0) return
    val sx = vw / videoW
    val sy = vh / videoH
    val extra = maxOf(sx, sy) / minOf(sx, sy)
    val matrix = Matrix()
    matrix.setScale(extra, extra, vw / 2f, vh / 2f)
    view.setTransform(matrix)
}
