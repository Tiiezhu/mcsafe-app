package com.mca.app.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.net.Uri
import android.os.Build
import android.widget.ImageView
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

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
    class Unsupported : Exception("wallpaper type unsupported")

    fun customFile(context: Context, fileName: String): File =
        File(context.filesDir, fileName)

    /** Prefix file avatar Kantor untuk satu akun (id dibersihkan). */
    fun officeAvatarPrefix(accountId: String): String =
        "office_avatar_" + accountId.filter { it.isLetterOrDigit() || it == '-' || it == '_' }

    /**
     * Salin pilihan user ke internal storage. Blokir (panggil dari
     * Dispatchers.IO): baca dengan batas seperti impor akun — file
     * raksasa ditolak sebelum memenuhi memori. Hanya gambar dan
     * video; GIF dikenali dari mime image/gif. File lama dihapus
     * hanya bila salinan baru berhasil. [filePrefix] memilih
     * keluarga media (default wallpaper beranda).
     */
    fun saveCustom(
        context: Context,
        uri: Uri,
        filePrefix: String = FILE_PREFIX
    ): Result<CustomWallpaper> {
        val mime = context.contentResolver.getType(uri) ?: return Result.failure(Unsupported())
        val (kind, ext) = when {
            mime == "image/gif" -> "gif" to "gif"
            mime == "image/jpeg" -> "image" to "jpg"
            mime == "image/png" -> "image" to "png"
            mime == "image/webp" -> "image" to "webp"
            mime == "video/mp4" -> "video" to "mp4"
            mime == "video/quicktime" -> "video" to "mov"
            mime == "video/webm" -> "video" to "webm"
            mime == "video/3gpp" -> "video" to "3gp"
            mime == "video/x-matroska" -> "video" to "mkv"
            else -> return Result.failure(Unsupported())
        }
        val fileName = "$filePrefix.$ext"
        val tmp = File(context.filesDir, "$filePrefix.tmp")
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                tmp.outputStream().use { out ->
                    val buffer = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        if (total > MAX_WALLPAPER_BYTES) throw TooBig()
                        out.write(buffer, 0, n)
                    }
                }
            } ?: throw Unsupported()
            // Salinan baru utuh: hapus file lama, lalu pakai nama final.
            deleteCustom(context, filePrefix)
            if (!tmp.renameTo(File(context.filesDir, fileName))) throw Unsupported()
            // Izin baca persisten tidak diperlukan lagi (sudah salinan),
            // tapi lepaskan bila ada supaya tidak menumpuk.
            runCatching {
                context.contentResolver.releasePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            CustomWallpaper(kind, fileName)
        }.onFailure {
            tmp.delete()
            if (it !is TooBig && it !is Unsupported) return Result.failure(Unsupported())
        }
    }

    fun deleteCustom(context: Context, filePrefix: String = FILE_PREFIX) {
        context.filesDir.listFiles()
            ?.filter { it.name.startsWith(filePrefix) }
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
 */
@Composable
fun CustomMediaBox(
    kind: String?,
    fileName: String?,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val file = remember(fileName) {
        fileName?.let { WallpaperStore.customFile(context, it) }?.takeIf { it.exists() }
    }
    if (file == null) return
    when (kind) {
        "video" -> {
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
        "gif" -> {
            AndroidView(
                factory = { ctx ->
                    ImageView(ctx).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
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
                modifier = modifier,
                onRelease = { (it.drawable as? AnimatedImageDrawable)?.stop() }
            )
        }
        else -> {
            var bitmap by remember(fileName) { mutableStateOf<Bitmap?>(null) }
            LaunchedEffect(fileName) {
                bitmap = withContext(Dispatchers.IO) {
                    WallpaperStore.decodeBitmap(file)
                }
            }
            bitmap?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = modifier
                )
            }
        }
    }
}
