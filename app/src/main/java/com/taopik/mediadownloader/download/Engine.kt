package com.taopik.mediadownloader.download

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.taopik.mediadownloader.data.BatchItem
import com.taopik.mediadownloader.data.MediaInfo
import com.taopik.mediadownloader.data.MediaKind
import com.taopik.mediadownloader.data.mediaKindOf
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import com.taopik.mediadownloader.data.Platform
import com.taopik.mediadownloader.data.Quality
import com.taopik.mediadownloader.data.UrlTools
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * yt-dlp engine via youtubedl-android (GPL-3.0, see README).
 * Public content only: no DRM/paywall bypass, no credential harvesting.
 */
object YtDlpEngine {
    @Volatile private var initialized = false

    @Synchronized
    fun init(context: Context) {
        if (initialized) return
        YoutubeDL.getInstance().init(context.applicationContext)
        FFmpeg.getInstance().init(context.applicationContext)
        initialized = true
    }

    fun version(context: Context): String = runCatching {
        init(context); YoutubeDL.getInstance().version(context) ?: "?"
    }.getOrDefault("?")

    /**
     * Downloads the newest yt-dlp build from [channel] ("NIGHTLY" = newest,
     * default; "STABLE" = monthly stable). youtubedl-android 0.18.1 bundles
     * yt-dlp 2025.11.12; Downly overrides res/raw/ytdlp with the official
     * nightly 2026.12.14.235905 zipapp and still auto-updates on first
     * launch and from Settings. Returns status text.
     */
    suspend fun update(context: Context, channel: String = "NIGHTLY"): String =
        withContext(Dispatchers.IO) {
            init(context)
            val ch = when (channel.uppercase()) {
                "STABLE" -> YoutubeDL.UpdateChannel.STABLE
                "MASTER" -> YoutubeDL.UpdateChannel.MASTER
                else -> YoutubeDL.UpdateChannel.NIGHTLY
            }
            val status = YoutubeDL.getInstance().updateYoutubeDL(context, ch)
            status?.name ?: "UNKNOWN"
        }

    suspend fun fetchInfo(context: Context, url: String): MediaInfo =
        withContext(Dispatchers.IO) {
            init(context)
            if (UrlTools.isDirectFile(url)) {
                return@withContext MediaInfo(
                    url = url,
                    title = url.substringBefore('?').substringAfterLast('/')
                        .ifBlank { "File langsung" },
                    thumbnail = null, durationSec = null, uploader = null,
                    platform = Platform.DIRECT, formatsSummary = "File langsung",
                )
            }
            val request = YoutubeDLRequest(url).apply {
                addOption("--dump-single-json")
                addOption("--no-playlist")
                addOption("--no-warnings")
            }
            val response = YoutubeDL.getInstance().execute(request)
            val json = JSONObject(response.out.substringAfter('{').let { "{$it" })
            val formats = json.optJSONArray("formats")
            val heights = sortedSetOf<Int>()
            if (formats != null) for (i in 0 until formats.length()) {
                val h = formats.optJSONObject(i)?.optInt("height", 0) ?: 0
                if (h > 0) heights += h
            }
            MediaInfo(
                url = url,
                title = json.optString("title", "Tanpa judul"),
                thumbnail = json.optString("thumbnail").ifBlank { null },
                durationSec = json.optLong("duration", -1).takeIf { it > 0 },
                uploader = json.optString("uploader").ifBlank {
                    json.optString("channel").ifBlank { null }
                },
                platform = UrlTools.detectPlatform(url),
                formatsSummary = if (heights.isEmpty()) "Format tersedia"
                    else heights.joinToString(", ") { "${it}p" },
            )
        }

    /**
     * Lists public media from a profile/channel/playlist URL using yt-dlp
     * flat extraction (no media downloaded). Throws with a clear message when
     * the platform requires login or the page is not a listing.
     */
    suspend fun fetchBatch(context: Context, url: String, limit: Int = 100): List<BatchItem> =
        withContext(Dispatchers.IO) {
            init(context)
            val request = YoutubeDLRequest(url).apply {
                addOption("--flat-playlist")
                addOption("--dump-single-json")
                addOption("--no-warnings")
                addOption("--playlist-end", limit.toString())
            }
            val response = YoutubeDL.getInstance().execute(request)
            val json = JSONObject(response.out.substringAfter('{').let { "{$it" })
            val entries = json.optJSONArray("entries")
                ?: throw IllegalStateException(
                    "Halaman ini bukan daftar media publik (profil/channel/playlist), " +
                    "atau platform meminta login. Coba tautan profil publik lain.")
            val platform = UrlTools.detectPlatform(url)
            val items = mutableListOf<BatchItem>()
            for (i in 0 until entries.length()) {
                val e = entries.optJSONObject(i) ?: continue
                val id = e.optString("id").ifBlank { i.toString() }
                val itemUrl = e.optString("url").ifBlank {
                    e.optString("webpage_url")
                }
                if (itemUrl.isBlank()) continue
                val thumb = e.optString("thumbnail").ifBlank {
                    e.optJSONArray("thumbnails")?.let { arr ->
                        if (arr.length() > 0) arr.optJSONObject(arr.length() - 1)
                            ?.optString("url") else null
                    }
                }
                val ext = e.optString("ext")
                items += BatchItem(
                    id = id,
                    url = itemUrl,
                    title = e.optString("title", "Tanpa judul"),
                    thumbnail = thumb?.ifBlank { null },
                    durationSec = e.optLong("duration", -1).takeIf { it > 0 },
                    estimatedBytes = e.optLong("filesize_approx", 0)
                        .takeIf { it > 0 } ?: e.optLong("filesize", 0),
                    timestampSec = e.optLong("timestamp", 0)
                        .takeIf { it > 0 } ?: e.optLong("upload_date", 0),
                    kind = when {
                        ext.isNotBlank() -> mediaKindOf("x.$ext")
                        e.optLong("duration", -1) > 0 -> MediaKind.VIDEO
                        else -> MediaKind.OTHER
                    },
                    platform = platform,
                )
            }
            if (items.isEmpty()) throw IllegalStateException(
                "Tidak ada media publik ditemukan di halaman ini. " +
                "Akun mungkin privat atau platform meminta login.")
            items
        }

    /**
     * Downloads into [outDir]; returns the produced file.
     * [onProgress] receives percent 0..100, eta seconds, speed text.
     */
    suspend fun download(
        context: Context,
        taskId: String,
        url: String,
        quality: Quality,
        outDir: File,
        simplified: Boolean = false,
        onProgress: (Float, Long, String) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        init(context)
        outDir.mkdirs()
        val before = outDir.listFiles()?.map { it.name }?.toSet() ?: emptySet()
        val platform = UrlTools.detectPlatform(url)
        val social = platform in listOf(
            Platform.TIKTOK, Platform.INSTAGRAM, Platform.FACEBOOK, Platform.X)
        val request = YoutubeDLRequest(url).apply {
            addOption("--no-playlist")
            addOption("--continue")
            addOption("--newline")
            // Never surface non-fatal WARNINGs (e.g. TikTok impersonation
            // notice: curl_cffi is unavailable on Android) as failures.
            addOption("--no-warnings")
            addOption("--retries", "3")
            addOption("--fragment-retries", "3")
            addOption("--socket-timeout", "30")
            if (social) addOption(
                "--user-agent",
                "Mozilla/5.0 (Linux; Android 14; SM-S918B) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36")
            // Simplified retry: single progressive MP4, no merge and no
            // post-processing — the most compatible path for TikTok/IG/FB,
            // whose formats often break merge/thumbnail embedding.
            val selector = when {
                simplified && !quality.audioOnly -> "best[ext=mp4]/best"
                simplified -> "ba/b"
                social && !quality.audioOnly ->
                    quality.formatSelector + "/best[ext=mp4]/best"
                else -> quality.formatSelector
            }
            addOption("-f", selector)
            addOption("-o", File(outDir, "%(title).80s [%(id)s].%(ext)s").absolutePath)
            // ffmpeg merge/fragment temp also stays in app-private storage.
            addOption("--paths", "temp:${outDir.absolutePath}")
            if (quality == Quality.MP3) {
                addOption("-x"); addOption("--audio-format", "mp3")
                addOption("--audio-quality", "0")
            } else if (quality == Quality.M4A) {
                addOption("-x"); addOption("--audio-format", "m4a")
            } else if (!simplified && !social) {
                addOption("--merge-output-format", "mp4")
            }
            if (!simplified && !social) {
                addOption("--embed-thumbnail")
                addOption("--add-metadata")
            }
        }
        YoutubeDL.getInstance().execute(request, taskId) { progress, eta, line ->
            val speed = Regex("""at\s+([\d.]+\s*\w+/s)""").find(line)?.groupValues?.get(1) ?: ""
            onProgress(progress, eta, speed)
        }
        val produced = outDir.listFiles()
            ?.filter { it.name !in before && !it.name.endsWith(".part") }
            ?.maxByOrNull { it.lastModified() }
            ?: outDir.listFiles()?.filter { !it.name.endsWith(".part") }
                ?.maxByOrNull { it.lastModified() }
            ?: throw IllegalStateException("File hasil unduhan tidak ditemukan")
        produced
    }

    fun cancel(taskId: String): Boolean =
        runCatching { YoutubeDL.getInstance().destroyProcessById(taskId) }.getOrDefault(false)
}

/** Direct HTTP(S) file download via OkHttp; Range resume for pause. */
object DirectDownloader {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun download(
        url: String,
        outFile: File,
        isCancelled: () -> Boolean,
        referer: String? = null,
        onProgress: (Float, String, Long, Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        outFile.parentFile?.mkdirs()
        val existing = if (outFile.exists()) outFile.length() else 0L
        val request = Request.Builder().url(url)
            .header("User-Agent",
                "Mozilla/5.0 (Linux; Android 14; SM-S918B) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36")
            .apply { if (referer != null) header("Referer", referer) }
            .apply { if (existing > 0) header("Range", "bytes=$existing-") }
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful && response.code != 206) {
                throw IllegalStateException("Server menjawab HTTP ${response.code}")
            }
            val body = response.body ?: throw IllegalStateException("Respons kosong")
            val resume = response.code == 206 && existing > 0
            val total = (body.contentLength().takeIf { it > 0 } ?: -1L) +
                if (resume) existing else 0L
            var done = if (resume) existing else 0L
            val started = System.currentTimeMillis()
            body.byteStream().use { input ->
                java.io.FileOutputStream(outFile, resume).use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        if (isCancelled()) throw InterruptedException("Dibatalkan")
                        val read = input.read(buf)
                        if (read < 0) break
                        output.write(buf, 0, read); done += read
                        val pct = if (total > 0) done * 100f / total else -1f
                        val secs = (System.currentTimeMillis() - started) / 1000.0
                        val speed = if (secs > 0) (done - if (resume) existing else 0L) / secs else 0.0
                        onProgress(pct, formatSpeed(speed), done, total)
                    }
                }
            }
        }
        outFile
    }
    fun formatSpeed(bytesPerSec: Double): String = when {
        bytesPerSec >= 1_048_576 -> "%.1f MB/s".format(bytesPerSec / 1_048_576)
        bytesPerSec >= 1024 -> "%.0f KB/s".format(bytesPerSec / 1024)
        else -> "%.0f B/s".format(bytesPerSec)
    }
}

/** Publishes a finished temp file to Download/Downly (MediaStore) or a SAF folder. */
object StoragePublisher {
    suspend fun publish(context: Context, file: File, safTreeUri: String?): Uri =
        withContext(Dispatchers.IO) {
            val mime = MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(file.extension.lowercase()) ?: "application/octet-stream"
            val uri = if (safTreeUri != null) {
                val tree = DocumentFile.fromTreeUri(context, Uri.parse(safTreeUri))
                    ?: throw IllegalStateException("Folder tujuan tidak bisa diakses")
                val doc = tree.createFile(mime, file.name)
                    ?: throw IllegalStateException("Gagal membuat file di folder tujuan")
                context.contentResolver.openOutputStream(doc.uri)?.use { out ->
                    file.inputStream().use { it.copyTo(out) }
                } ?: throw IllegalStateException("Gagal menulis file")
                doc.uri
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val collection = when {
                    mime.startsWith("video/") -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    mime.startsWith("audio/") -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                    mime.startsWith("image/") -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    else -> MediaStore.Downloads.EXTERNAL_CONTENT_URI
                }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH,
                        Environment.DIRECTORY_DOWNLOADS + "/Downly")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val item = context.contentResolver.insert(collection, values)
                    ?: throw IllegalStateException("MediaStore menolak file")
                try {
                    context.contentResolver.openOutputStream(item)?.use { out ->
                        file.inputStream().use { it.copyTo(out) }
                    } ?: throw IllegalStateException("Gagal menulis file")
                    values.clear(); values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    context.contentResolver.update(item, values, null, null)
                } catch (e: Throwable) {
                    // Don't leave a pending ghost entry in the gallery.
                    runCatching { context.contentResolver.delete(item, null, null) }
                    throw e
                }
                item
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_DOWNLOADS), "Downly").apply { mkdirs() }
                val dest = File(dir, file.name)
                file.copyTo(dest, overwrite = true)
                // content:// via FileProvider, never file:// (exposed-URI
                // crash when opening/sharing from History).
                FileProvider.getUriForFile(
                    context, "${context.packageName}.fileprovider", dest)
            }
            file.delete()
            uri
        }
}
