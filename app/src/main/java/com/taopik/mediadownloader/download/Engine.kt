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
/** Carries the full yt-dlp stdout+stderr tail so Details/diagnostics show
 *  the REAL error, not a generic message (v2.3.1 bug: Details only showed
 *  the generic headline because the exception message was empty/generic). */
class EngineException(message: String, val logTail: String) :
    RuntimeException(message)

enum class DownloadAttempt { NORMAL, ALT_CLIENT, PROGRESSIVE, SIMPLIFIED }

/** Pure, unit-testable yt-dlp argument planning per platform/attempt. */
object DownloadArgs {
    fun attemptsFor(
        platform: Platform, audioOnly: Boolean, imageOnly: Boolean = false,
    ): List<DownloadAttempt> = when {
        imageOnly -> listOf(DownloadAttempt.NORMAL, DownloadAttempt.SIMPLIFIED)
        platform == Platform.YOUTUBE && audioOnly ->
            listOf(DownloadAttempt.NORMAL, DownloadAttempt.ALT_CLIENT)
        platform == Platform.YOUTUBE ->
            listOf(DownloadAttempt.NORMAL, DownloadAttempt.ALT_CLIENT,
                DownloadAttempt.PROGRESSIVE)
        platform in listOf(Platform.TIKTOK, Platform.INSTAGRAM,
            Platform.FACEBOOK, Platform.X) ->
            listOf(DownloadAttempt.NORMAL, DownloadAttempt.SIMPLIFIED)
        else -> listOf(DownloadAttempt.NORMAL, DownloadAttempt.SIMPLIFIED)
    }

    fun selector(platform: Platform, quality: Quality, attempt: DownloadAttempt): String {
        val h = when (quality) {
            Quality.P1080 -> 1080; Quality.P720 -> 720; Quality.P480 -> 480
            else -> null
        }
        return when {
            quality.imageOnly -> quality.formatSelector
            quality.audioOnly && attempt == DownloadAttempt.SIMPLIFIED -> "ba/b"
            quality.audioOnly -> quality.formatSelector
            // Video requests must NEVER fall back to bare "best": on
            // Instagram/TikTok "best" can be the thumbnail .jpg format,
            // which is how a reel download "succeeded" as an image only.
            // bv* requires a real video stream.
            attempt == DownloadAttempt.PROGRESSIVE ->
                if (h != null) "best[ext=mp4][height<=$h]/bv*[height<=$h]+ba/bv*[height<=$h]"
                else "best[ext=mp4]/bv*+ba/bv*"
            attempt == DownloadAttempt.SIMPLIFIED ->
                "bv*[ext=mp4]+ba[ext=m4a]/bv*[ext=mp4]/bv*+ba/bv*"
            platform in listOf(Platform.TIKTOK, Platform.INSTAGRAM,
                Platform.FACEBOOK, Platform.X) ->
                quality.formatSelector + "/bv*[ext=mp4]+ba[ext=m4a]/bv*+ba/bv*"
            else -> quality.formatSelector
        }
    }

    /** Extra extractor args; android_vr avoids PO-token/bot-check paths
     *  that hit the default web client (VM-validated 17 Des 2026). */
    fun extractorArgs(platform: Platform, attempt: DownloadAttempt): String? =
        if (platform == Platform.YOUTUBE &&
            (attempt == DownloadAttempt.ALT_CLIENT ||
                attempt == DownloadAttempt.PROGRESSIVE))
            "youtube:player_client=android_vr" else null
}

/** Pure fetch planning (v2.5.0 speed): minimal args, tuned timeouts.
 *  VM timing 17 Des 2026 (yt-dlp nightly, public YT video): default
 *  dump-json 10.3s/5.9s, android_vr dump-json 5.0s/5.7s, print-fields
 *  ~5s — extraction dominates, JSON size is not the bottleneck. The
 *  real phone wins are: android_vr FIRST for YouTube (default-first
 *  paid a full failed attempt on bot-check, then retried = 2x time),
 *  cache, prefetch, and not competing with engine update at startup. */
/** One yt-dlp option: flag to optional value. NEVER pass flag and value
 *  as two bare addOption(String) calls: youtubedl-android stores options
 *  in a Map<String, List<String>> keyed by token, so duplicate bare
 *  values ("1" for --retries AND --extractor-retries) collapse into one
 *  map entry and the command becomes
 *  `--retries 1 --extractor-retries --no-check-formats`, which yt-dlp
 *  rejects: invalid extractor retry count "--no-check-formats" given
 *  (Taopik diagnostics, TikTok fetch, v2.5.0). Values must go through
 *  addOption(flag, value). */
typealias YtOption = Pair<String, String?>

fun YoutubeDLRequest.addOptions(options: List<YtOption>): YoutubeDLRequest {
    for ((flag, value) in options) {
        if (value == null) addOption(flag) else addOption(flag, value)
    }
    return this
}

/** Exact token sequence the library will emit for [options] (map order =
 *  insertion order, key then its values). Unit-tested so a bare-value
 *  regression fails the build instead of the user's fetch. */
fun optionTokens(options: List<YtOption>): List<String> =
    options.flatMap { (flag, value) -> listOfNotNull(flag, value) }

object FetchArgs {
    fun options(): List<YtOption> = listOf(
        "--dump-single-json" to null, "--no-playlist" to null,
        "--no-warnings" to null, "--skip-download" to null,
        "--socket-timeout" to "15", "--retries" to "1",
        "--extractor-retries" to "1", "--no-check-formats" to null,
    )
    fun batchOptions(limit: Int): List<YtOption> = listOf(
        "--flat-playlist" to null, "--dump-single-json" to null,
        "--no-warnings" to null, "--socket-timeout" to "15",
        "--retries" to "1", "--extractor-retries" to "1",
        "--playlist-end" to limit.toString(),
    )
    /** Client attempts in order; null = yt-dlp default client. */
    fun clientsFor(platform: Platform): List<String?> =
        if (platform == Platform.YOUTUBE)
            listOf("youtube:player_client=android_vr", null)
        else listOf(null)
}

/** Fetched-info cache: memory + disk, 6h TTL. Re-opening the same link
 *  (or retry after prefetch) is instant instead of re-extracting. */
object InfoCache {
    const val TTL_MS = 6 * 60 * 60 * 1000L
    private val memory = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, MediaInfo>>()

    fun key(url: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(url.trim().toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
    fun fresh(fetchedAt: Long, now: Long): Boolean = now - fetchedAt in 0 until TTL_MS

    fun get(context: Context, url: String): MediaInfo? {
        val now = System.currentTimeMillis()
        memory[url]?.let { (at, info) -> if (fresh(at, now)) return info }
        val file = File(context.cacheDir, "info-cache/${key(url)}.json")
        val info = runCatching {
            if (!file.exists()) return null
            val o = JSONObject(file.readText())
            if (!fresh(o.optLong("fetchedAt"), now)) return null
            MediaInfo(
                url = o.optString("url", url), title = o.optString("title"),
                thumbnail = o.optString("thumbnail").ifBlank { null },
                durationSec = o.optLong("durationSec", -1).takeIf { it > 0 },
                uploader = o.optString("uploader").ifBlank { null },
                platform = runCatching {
                    Platform.valueOf(o.optString("platform"))
                }.getOrDefault(Platform.OTHER),
                formatsSummary = o.optString("formatsSummary"),
                hasVideo = o.optBoolean("hasVideo", true),
                hasImage = o.optBoolean("hasImage", false),
                imageUrl = o.optString("imageUrl").ifBlank { null },
            )
        }.getOrNull()
        if (info != null) memory[url] = now to info
        return info
    }

    fun put(context: Context, info: MediaInfo) {
        val now = System.currentTimeMillis()
        memory[info.url] = now to info
        runCatching {
            val dir = File(context.cacheDir, "info-cache").apply { mkdirs() }
            File(dir, "${key(info.url)}.json").writeText(JSONObject().apply {
                put("fetchedAt", now); put("url", info.url)
                put("title", info.title); put("thumbnail", info.thumbnail ?: "")
                put("durationSec", info.durationSec ?: -1)
                put("uploader", info.uploader ?: "")
                put("platform", info.platform.name)
                put("formatsSummary", info.formatsSummary)
                put("hasVideo", info.hasVideo); put("hasImage", info.hasImage)
                put("imageUrl", info.imageUrl ?: "")
            }.toString())
        }
    }
}

/** Magic-byte media sniffing. yt-dlp generic extraction saves extension-
 *  less media (X thumbnails, CDN links) as ".unknown_video"; the old
 *  picker filtered those out and reported "file not found" after a
 *  successful download. Sniff the real type, rename to the real
 *  extension, and verify/publish by the sniffed type. */
object MediaSniff {
    data class Sniffed(val kind: MediaKind, val extension: String)

    fun sniff(head: ByteArray): Sniffed? {
        fun starts(vararg bytes: Int): Boolean =
            head.size >= bytes.size && bytes.indices.all {
                head[it] == bytes[it].toByte()
            }
        fun ascii(from: Int, text: String): Boolean =
            head.size >= from + text.length &&
                text.indices.all { head[from + it] == text[it].code.toByte() }
        return when {
            starts(0xFF, 0xD8, 0xFF) -> Sniffed(MediaKind.IMAGE, "jpg")
            starts(0x89, 0x50, 0x4E, 0x47) -> Sniffed(MediaKind.IMAGE, "png")
            ascii(0, "GIF8") -> Sniffed(MediaKind.IMAGE, "gif")
            ascii(0, "RIFF") && ascii(8, "WEBP") ->
                Sniffed(MediaKind.IMAGE, "webp")
            ascii(0, "RIFF") && ascii(8, "WAVE") ->
                Sniffed(MediaKind.AUDIO, "wav")
            ascii(4, "ftyp") -> {
                val brand = if (head.size >= 12)
                    String(head, 8, 4, Charsets.US_ASCII) else ""
                when {
                    brand.startsWith("M4A") || brand.startsWith("M4B") ->
                        Sniffed(MediaKind.AUDIO, "m4a")
                    brand.startsWith("avif") || brand.startsWith("avis") ->
                        Sniffed(MediaKind.IMAGE, "avif")
                    brand.startsWith("qt") -> Sniffed(MediaKind.VIDEO, "mov")
                    else -> Sniffed(MediaKind.VIDEO, "mp4")
                }
            }
            starts(0x1A, 0x45, 0xDF, 0xA3) -> Sniffed(MediaKind.VIDEO, "webm")
            ascii(0, "ID3") || starts(0xFF, 0xFB) || starts(0xFF, 0xF3) ||
                starts(0xFF, 0xF2) -> Sniffed(MediaKind.AUDIO, "mp3")
            ascii(0, "OggS") -> Sniffed(MediaKind.AUDIO, "ogg")
            ascii(0, "fLaC") -> Sniffed(MediaKind.AUDIO, "flac")
            else -> null
        }
    }

    fun sniffFile(file: File): Sniffed? = runCatching {
        file.inputStream().use { input ->
            val head = ByteArray(16)
            val read = input.read(head)
            if (read <= 0) null else sniff(head.copyOf(read))
        }
    }.getOrNull()

    /** Kind by sniffed bytes first, filename extension second. */
    fun kindOf(file: File): MediaKind =
        sniffFile(file)?.kind ?: mediaKindOf(file.name)

    /** Rename [file] to the sniffed extension when its current extension
     *  is unknown/mismatched (e.g. .unknown_video -> .webp). Returns the
     *  (possibly renamed) file; never loses the download on rename
     *  failure. */
    fun normalizeExtension(file: File): File {
        val sniffed = sniffFile(file) ?: return file
        val current = file.name.substringAfterLast('.', "").lowercase()
        val equivalent = setOf("jpg", "jpeg")
        if (current == sniffed.extension ||
            (current in equivalent && sniffed.extension in equivalent)) {
            return file
        }
        val base = file.name.removeSuffix(".$current").ifBlank { "media" }
        var dest = File(file.parentFile, "$base.${sniffed.extension}")
        var n = 1
        while (dest.exists() && dest != file) {
            dest = File(file.parentFile, "$base (${n++}).${sniffed.extension}")
        }
        return if (file.renameTo(dest)) dest else file
    }
}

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

    /** Background warm-up at app start (low priority): extract native
     *  libs + spawn Python once so the first fetch doesn't pay init.
     *  Auto-update is delayed by the caller so it never competes with
     *  the user's first fetch. */
    fun prewarm(context: Context) {
        Thread({
            runCatching {
                init(context)
                YoutubeDL.getInstance().version(context)
            }
        }, "downly-prewarm").apply {
            priority = Thread.MIN_PRIORITY; isDaemon = true; start()
        }
    }

    fun cancelFetch(url: String): Boolean = runCatching {
        YoutubeDL.getInstance().destroyProcessById(fetchProcessId(url))
    }.getOrDefault(false)

    fun fetchProcessId(url: String) = "fetch-" + InfoCache.key(url).take(16)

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

    suspend fun fetchInfo(
        context: Context, url: String, forceRefresh: Boolean = false,
    ): MediaInfo = withContext(Dispatchers.IO) {
        if (!forceRefresh) InfoCache.get(context, url)?.let { return@withContext it }
        init(context)
        if (UrlTools.isDirectFile(url)) {
            val kind = UrlTools.directKind(url) ?: mediaKindOf(url)
            return@withContext MediaInfo(
                url = url,
                title = url.substringBefore('?').substringAfterLast('/')
                    .ifBlank { "Direct file" },
                thumbnail = if (kind == MediaKind.IMAGE) url else null,
                durationSec = null, uploader = null,
                // pbs.twimg.com stays "X / Twitter", generic files DIRECT.
                platform = UrlTools.detectPlatform(url),
                formatsSummary = "Direct file",
                hasVideo = kind == MediaKind.VIDEO,
                hasImage = kind == MediaKind.IMAGE,
                imageUrl = if (kind == MediaKind.IMAGE) url else null,
            ).also { InfoCache.put(context, it) }
        }
        val json = fetchJson(url, FetchArgs.options())
        val formats = json.optJSONArray("formats")
        val heights = sortedSetOf<Int>()
        var hasVideo = false
        var hasImageFormat = false
        if (formats != null) for (i in 0 until formats.length()) {
            val f = formats.optJSONObject(i) ?: continue
            val h = f.optInt("height", 0)
            if (h > 0) heights += h
            val vcodec = f.optString("vcodec")
            val ext = f.optString("ext").lowercase()
            if (vcodec.isNotBlank() && vcodec != "none") hasVideo = true
            if (ext in listOf("jpg", "jpeg", "png", "webp")) hasImageFormat = true
        }
        if (json.optLong("duration", -1) > 0) hasVideo = true
        // Best thumbnail = the intentional Image choice (cover/photo).
        var bestThumb = json.optString("thumbnail").ifBlank { null }
        json.optJSONArray("thumbnails")?.let { arr ->
            var bestArea = 0L
            for (i in 0 until arr.length()) {
                val t = arr.optJSONObject(i) ?: continue
                val area = t.optLong("width") * t.optLong("height")
                if (area >= bestArea && t.optString("url").isNotBlank()) {
                    bestArea = area; bestThumb = t.optString("url")
                }
            }
        }
        val platform = UrlTools.detectPlatform(url)
        MediaInfo(
            url = url,
            title = json.optString("title", "Untitled"),
            thumbnail = bestThumb,
            durationSec = json.optLong("duration", -1).takeIf { it > 0 },
            uploader = json.optString("uploader").ifBlank {
                json.optString("channel").ifBlank { null }
            },
            platform = platform,
            // android_vr preview only lists progressive heights; don't
            // claim "360p" as the ceiling — download re-extracts fully.
            formatsSummary = when {
                platform == Platform.YOUTUBE -> "Video • Audio"
                heights.isEmpty() -> "Formats available"
                else -> heights.joinToString(", ") { "${it}p" }
            },
            hasVideo = hasVideo,
            hasImage = hasImageFormat || bestThumb != null,
            imageUrl = bestThumb,
        ).also { InfoCache.put(context, it) }
    }

    /**
     * Lists public media from a profile/channel/playlist URL using yt-dlp
     * flat extraction (no media downloaded). Throws with a clear message when
     * the platform requires login or the page is not a listing.
     */
    suspend fun fetchBatch(context: Context, url: String, limit: Int = 100): List<BatchItem> =
        withContext(Dispatchers.IO) {
            init(context)
            val json = fetchJson(url, FetchArgs.batchOptions(limit))
            val entries = json.optJSONArray("entries")
                ?: throw IllegalStateException(
                    "This page is not a public media listing (profile/channel/playlist), " +
                    "or the platform requires login. Try another public profile link.")
            val platform = UrlTools.detectPlatform(url)
            val items = mutableListOf<BatchItem>()
            for (i in 0 until entries.length()) {
                val e = entries.optJSONObject(i) ?: continue
                val id = e.optString("id").ifBlank { i.toString() }
                var itemUrl = e.optString("url").ifBlank {
                    e.optString("webpage_url")
                }
                // Flat YouTube entries sometimes carry only the video id.
                if (itemUrl.isNotBlank() && !itemUrl.startsWith("http") &&
                    platform == Platform.YOUTUBE) {
                    itemUrl = "https://www.youtube.com/watch?v=$itemUrl"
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
                    title = e.optString("title", "Untitled"),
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
                "No public media found on this page. " +
                "The account may be private or the platform requires login.")
            items
        }

    /** Runs yt-dlp JSON extraction, capturing full output on failure.
     *  YouTube: android_vr FIRST (bot-check/PO-token avoidance + VM
     *  timing), default client only as fallback. Cancellable via
     *  cancelFetch(url) destroying the named process. */
    private fun fetchJson(url: String, options: List<YtOption>): JSONObject {
        val platform = UrlTools.detectPlatform(url)
        var last: Throwable? = null
        for (client in FetchArgs.clientsFor(platform)) {
            try {
                val request = YoutubeDLRequest(url).apply {
                    // Flag+value pairs via addOption(flag, value) ONLY —
                    // bare tokens collapse in the library's option map.
                    addOptions(options)
                    if (options.none { it.first == "--no-warnings" }) {
                        addOption("--no-warnings")
                    }
                    if (client != null) addOption("--extractor-args", client)
                }
                val response = YoutubeDL.getInstance()
                    .execute(request, fetchProcessId(url)) { _, _, _ -> }
                val out = response.out ?: ""
                if (!out.contains('{')) throw EngineException(
                    "yt-dlp returned no JSON", (out + "\n" + (response.err ?: "")).takeLast(4000))
                return JSONObject(out.substringAfter('{').let { "{$it" })
            } catch (e: Throwable) {
                last = if (e is EngineException) e else EngineException(
                    e.message ?: e.javaClass.simpleName,
                    (e.message ?: e.javaClass.simpleName).takeLast(4000))
            }
        }
        throw last ?: IllegalStateException("fetch failed")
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
        attempt: DownloadAttempt = DownloadAttempt.NORMAL,
        onProgress: (Float, Long, String) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        init(context)
        outDir.mkdirs()
        val before = outDir.listFiles()?.map { it.name }?.toSet() ?: emptySet()
        val platform = UrlTools.detectPlatform(url)
        val social = platform in listOf(
            Platform.TIKTOK, Platform.INSTAGRAM, Platform.FACEBOOK, Platform.X)
        val simplified = attempt == DownloadAttempt.SIMPLIFIED ||
            attempt == DownloadAttempt.PROGRESSIVE
        val logLines = ArrayDeque<String>()
        val request = YoutubeDLRequest(url).apply {
            addOption("--no-playlist")
            addOption("--continue")
            addOption("--newline")
            // Never write a thumbnail sidecar next to the media; a stray
            // .jpg is how an IG reel "downloaded" as image only.
            addOption("--no-write-thumbnail")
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
            DownloadArgs.extractorArgs(platform, attempt)?.let {
                addOption("--extractor-args", it)
            }
            addOption("-f", DownloadArgs.selector(platform, quality, attempt))
            addOption("-o", File(outDir, "%(title).80s [%(id)s].%(ext)s").absolutePath)
            // ffmpeg merge/fragment temp also stays in app-private storage.
            addOption("--paths", "temp:${outDir.absolutePath}")
            if (quality == Quality.MP3) {
                addOption("-x"); addOption("--audio-format", "mp3")
                addOption("--audio-quality", "0")
            } else if (quality == Quality.M4A) {
                addOption("-x"); addOption("--audio-format", "m4a")
            } else if (!simplified && !social && !quality.imageOnly) {
                addOption("--merge-output-format", "mp4")
            }
            // No --embed-thumbnail/--add-metadata: WebP thumbnails into
            // MP4 and metadata post-processing fail on several platforms
            // and killed otherwise-good downloads.
        }
        try {
            YoutubeDL.getInstance().execute(request, taskId) { progress, eta, line ->
                if (line.isNotBlank()) {
                    synchronized(logLines) {
                        logLines.addLast(line)
                        while (logLines.size > 150) logLines.removeFirst()
                    }
                }
                val speed = Regex("""at\s+([\d.]+\s*\w+/s)""").find(line)?.groupValues?.get(1) ?: ""
                onProgress(progress, eta, speed)
            }
        } catch (e: Throwable) {
            val tail = synchronized(logLines) { logLines.joinToString("\n") }
            throw EngineException(
                e.message ?: e.javaClass.simpleName,
                listOf(tail, e.message ?: "").filter { it.isNotBlank() }
                    .joinToString("\n").takeLast(6000))
        }
        fun mediaFiles() = outDir.listFiles()?.filter {
            // Accept unknown extensions too (.unknown_video from generic
            // extraction); MediaSniff decides the real type by bytes.
            it.isFile && it.length() > 0 &&
                !it.name.endsWith(".part") && !it.name.contains(".temp.") &&
                (mediaKindOf(it.name) != MediaKind.OTHER ||
                    MediaSniff.sniffFile(it) != null)
        }
        // Prefer the real media over a sidecar thumbnail image (an IG
        // reel can leave a .jpg next to the .mp4; newest-wins picked the
        // image and publish then hit the Images collection).
        fun pick(files: List<File>?): File? {
            if (files.isNullOrEmpty()) return null
            val priority = when {
                quality.imageOnly ->
                    listOf(MediaKind.IMAGE, MediaKind.VIDEO, MediaKind.AUDIO)
                quality.audioOnly ->
                    listOf(MediaKind.AUDIO, MediaKind.VIDEO, MediaKind.IMAGE)
                else -> listOf(MediaKind.VIDEO, MediaKind.AUDIO, MediaKind.IMAGE)
            }
            for (kind in priority) {
                files.filter { MediaSniff.kindOf(it) == kind }
                    .maxByOrNull { it.lastModified() }?.let { return it }
            }
            return files.maxByOrNull { it.lastModified() }
        }
        val picked = pick(mediaFiles()?.filter { it.name !in before })
            ?: pick(mediaFiles())
            ?: throw EngineException(
                "Downloaded file not found",
                synchronized(logLines) { logLines.joinToString("\n") }.takeLast(6000))
        // .unknown_video & friends get their real extension (.webp…)
        // so publish/history/mime all see the true type.
        val produced = MediaSniff.normalizeExtension(picked)
        // Verify the result matches what was requested (by sniffed type).
        // An image for a video request (IG thumbnail-only bug) is a
        // FAILURE so the fallback chain tries the next attempt / WebView.
        // Exception: a direct-media URL only ever serves the one file it
        // points at (e.g. an X thumbnail) — publish what it is.
        val expected = when {
            quality.imageOnly -> MediaKind.IMAGE
            quality.audioOnly -> MediaKind.AUDIO
            else -> MediaKind.VIDEO
        }
        val actual = MediaSniff.kindOf(produced)
        if (actual != expected && !UrlTools.isDirectFile(url)) {
            throw EngineException(
                "Downloaded $actual but $expected was requested: ${produced.name}",
                synchronized(logLines) { logLines.joinToString("\n") }.takeLast(6000))
        }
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
                throw IllegalStateException("Server responded HTTP ${response.code}")
            }
            val body = response.body ?: throw IllegalStateException("Empty response")
            val resume = response.code == 206 && existing > 0
            val total = (body.contentLength().takeIf { it > 0 } ?: -1L) +
                if (resume) existing else 0L
            var done = if (resume) existing else 0L
            val started = System.currentTimeMillis()
            body.byteStream().use { input ->
                java.io.FileOutputStream(outFile, resume).use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        if (isCancelled()) throw InterruptedException("Cancelled")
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

/**
 * MediaStore target per MIME type. Android 16 is strict: each collection
 * only allows its own primary directories (Images: DCIM/Pictures, Video:
 * DCIM/Movies, Audio: Music/...). The old code always used
 * RELATIVE_PATH=Download/Downly, which throws IllegalArgumentException
 * ("Primary directory Download not allowed for .../images/media") and
 * lost an otherwise-good Instagram download. Pure mapping, unit-tested.
 */
object MediaPublish {
    enum class Collection { IMAGES, VIDEO, AUDIO, DOWNLOADS }
    data class Target(val collection: Collection, val relativePath: String?)

    private val mimeByExt = mapOf(
        "mp4" to "video/mp4", "m4v" to "video/mp4", "webm" to "video/webm",
        "mkv" to "video/x-matroska", "mov" to "video/quicktime",
        "avi" to "video/x-msvideo", "3gp" to "video/3gpp",
        "mp3" to "audio/mpeg", "m4a" to "audio/mp4", "aac" to "audio/aac",
        "ogg" to "audio/ogg", "opus" to "audio/opus", "wav" to "audio/wav",
        "flac" to "audio/flac",
        "jpg" to "image/jpeg", "jpeg" to "image/jpeg", "png" to "image/png",
        "webp" to "image/webp", "gif" to "image/gif", "avif" to "image/avif",
    )

    fun mimeFor(fileName: String, systemMime: String? = null): String {
        val ext = fileName.substringBefore('?').substringAfterLast('.', "")
            .lowercase()
        return mimeByExt[ext] ?: systemMime?.takeIf { it.isNotBlank() }
            ?: "application/octet-stream"
    }

    fun targetFor(mime: String): Target = when {
        mime.startsWith("image/") ->
            Target(Collection.IMAGES, "Pictures/Downly")
        mime.startsWith("video/") ->
            Target(Collection.VIDEO, "Movies/Downly")
        mime.startsWith("audio/") ->
            Target(Collection.AUDIO, "Music/Downly")
        else ->
            Target(Collection.DOWNLOADS, "Download/Downly")
    }

    /** Primary target, then Downloads collection, then primary collection
     *  with no RELATIVE_PATH (system default dir). Never lose the file. */
    fun attemptsFor(mime: String): List<Target> {
        val primary = targetFor(mime)
        return listOf(
            primary,
            Target(Collection.DOWNLOADS, "Download/Downly"),
            Target(primary.collection, null),
        ).distinct()
    }
}

/** Publishes a finished temp file via MediaStore (per-type folder) or SAF.
 *  The temp file is deleted ONLY after a successful publish. */
object StoragePublisher {
    suspend fun publish(context: Context, file: File, safTreeUri: String?): Uri =
        withContext(Dispatchers.IO) {
            val sniffedExt = MediaSniff.sniffFile(file)?.extension
            val mime = MediaPublish.mimeFor(
                if (sniffedExt != null) "file.$sniffedExt" else file.name,
                MimeTypeMap.getSingleton()
                    .getMimeTypeFromExtension(file.extension.lowercase()))
            val uri = if (safTreeUri != null) {
                val tree = DocumentFile.fromTreeUri(context, Uri.parse(safTreeUri))
                    ?: throw IllegalStateException("Destination folder is not accessible")
                val doc = tree.createFile(mime, file.name)
                    ?: throw IllegalStateException("Could not create file in destination folder")
                try {
                    context.contentResolver.openOutputStream(doc.uri)?.use { out ->
                        file.inputStream().use { it.copyTo(out) }
                    } ?: throw IllegalStateException("Could not write file")
                } catch (e: Throwable) {
                    runCatching { doc.delete() }
                    throw e
                }
                doc.uri
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                publishMediaStore(context, file, mime)
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_DOWNLOADS), "Downly").apply { mkdirs() }
                val dest = File(dir, file.name)
                file.copyTo(dest, overwrite = true)
                FileProvider.getUriForFile(
                    context, "${context.packageName}.fileprovider", dest)
            }
            file.delete()
            uri
        }

    private fun publishMediaStore(context: Context, file: File, mime: String): Uri {
        var lastError: Throwable? = null
        for (target in MediaPublish.attemptsFor(mime)) {
            val collection = when (target.collection) {
                MediaPublish.Collection.IMAGES ->
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                MediaPublish.Collection.VIDEO ->
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                MediaPublish.Collection.AUDIO ->
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                MediaPublish.Collection.DOWNLOADS ->
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI
            }
            var item: Uri? = null
            try {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    target.relativePath?.let {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, it)
                    }
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                item = context.contentResolver.insert(collection, values)
                    ?: throw IllegalStateException("MediaStore rejected the file")
                context.contentResolver.openOutputStream(item)?.use { out ->
                    file.inputStream().use { it.copyTo(out) }
                } ?: throw IllegalStateException("Could not write file")
                values.clear(); values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                context.contentResolver.update(item, values, null, null)
                return item
            } catch (e: Throwable) {
                // Clean the pending ghost, keep temp file, try next target.
                item?.let { runCatching { context.contentResolver.delete(it, null, null) } }
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("MediaStore rejected the file")
    }
}
