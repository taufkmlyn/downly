package com.taopik.mediadownloader.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

enum class Platform(val label: String) {
    YOUTUBE("YouTube"), TIKTOK("TikTok"), INSTAGRAM("Instagram"),
    FACEBOOK("Facebook"), X("X / Twitter"), DIRECT("File langsung"), OTHER("Web")
}

object UrlTools {
    private val urlRegex = Regex("""https?://[^\s<>"']+""")
    fun extractUrl(text: String?): String? =
        text?.let { urlRegex.find(it)?.value?.trimEnd('.', ',', ')', ']') }

    fun detectPlatform(url: String): Platform {
        val u = url.lowercase()
        return when {
            "youtube.com" in u || "youtu.be" in u || "music.youtube" in u -> Platform.YOUTUBE
            "tiktok.com" in u || "vm.tiktok" in u || "vt.tiktok" in u -> Platform.TIKTOK
            "instagram.com" in u -> Platform.INSTAGRAM
            "facebook.com" in u || "fb.watch" in u || "fb.com" in u -> Platform.FACEBOOK
            "twitter.com" in u || "x.com" in u -> Platform.X
            DIRECT_EXTENSIONS.any { u.substringBefore('?').endsWith(it) } -> Platform.DIRECT
            else -> Platform.OTHER
        }
    }
    private val DIRECT_EXTENSIONS = listOf(
        ".mp4", ".webm", ".mkv", ".mov", ".mp3", ".m4a", ".ogg", ".wav",
        ".jpg", ".jpeg", ".png", ".webp", ".gif"
    )
    fun isDirectFile(url: String) = detectPlatform(url) == Platform.DIRECT
}

data class MediaInfo(
    val url: String,
    val title: String,
    val thumbnail: String?,
    val durationSec: Long?,
    val uploader: String?,
    val platform: Platform,
    val formatsSummary: String,
    /** What the media actually offers, so the Download screen can offer
     *  Video / Image / Audio choice only when both exist (IG/TikTok). */
    val hasVideo: Boolean = true,
    val hasImage: Boolean = false,
    val imageUrl: String? = null,
)

enum class Quality(
    val label: String, val formatSelector: String,
    val audioOnly: Boolean = false, val imageOnly: Boolean = false,
) {
    // Prefer MP4 video + M4A audio: the default bv*+ba picks AV1/WebM +
    // Opus on YouTube, and merging that into MP4 with ffmpeg is fragile
    // (likely cause of the v2.3.1 YouTube 720p failures). Fallbacks keep
    // any codec when MP4/M4A is unavailable.
    BEST("Terbaik", "bv*[ext=mp4]+ba[ext=m4a]/bv*+ba/b"),
    P1080("1080p", "bv*[ext=mp4][height<=1080]+ba[ext=m4a]/bv*[height<=1080]+ba/b[height<=1080]/b"),
    P720("720p", "bv*[ext=mp4][height<=720]+ba[ext=m4a]/bv*[height<=720]+ba/b[height<=720]/b"),
    P480("480p", "bv*[ext=mp4][height<=480]+ba[ext=m4a]/bv*[height<=480]+ba/b[height<=480]/b"),
    MP3("Audio MP3", "ba/b", audioOnly = true),
    M4A("Audio M4A", "ba[ext=m4a]/ba/b", audioOnly = true),
    // Intentional best-image download (IG post / TikTok photo / cover).
    IMAGE("Image", "best[ext=jpg]/best[ext=png]/best[ext=webp]/best",
        imageOnly = true),
}

enum class TaskStatus { QUEUED, FETCHING, DOWNLOADING, PAUSED, DONE, FAILED, CANCELLED }

data class DownloadTask(
    val id: String,
    val url: String,
    val title: String,
    val thumbnail: String? = null,
    val platform: Platform = Platform.OTHER,
    val quality: Quality = Quality.BEST,
    val status: TaskStatus = TaskStatus.QUEUED,
    val progress: Float = 0f,          // 0..1, -1 = unknown
    val speed: String = "",
    val eta: String = "",
    val error: String? = null,
    val errorDetail: String? = null,
    val outputUri: String? = null,
    val outputName: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val downloadedBytes: Long = 0,
    val totalBytes: Long = 0,
    val batchId: String? = null,
    val diagnostics: String? = null,
)

enum class MediaKind { VIDEO, IMAGE, AUDIO, OTHER }

fun mediaKindOf(nameOrUrl: String): MediaKind {
    val ext = nameOrUrl.substringBefore('?').substringAfterLast('.', "").lowercase()
    return when (ext) {
        "mp4", "webm", "mkv", "mov", "avi" -> MediaKind.VIDEO
        "jpg", "jpeg", "png", "webp", "gif" -> MediaKind.IMAGE
        "mp3", "m4a", "ogg", "wav", "opus", "flac" -> MediaKind.AUDIO
        else -> MediaKind.OTHER
    }
}

/** One entry from a public profile/channel/playlist listing (batch mode). */
data class BatchItem(
    val id: String,
    val url: String,
    val title: String,
    val thumbnail: String? = null,
    val durationSec: Long? = null,
    val estimatedBytes: Long = 0,
    val timestampSec: Long = 0,
    val kind: MediaKind = MediaKind.VIDEO,
    val platform: Platform = Platform.OTHER,
)

/** Watermark preference. "Tanpa watermark" is only honoured when an authorized
 *  original version is what the platform itself serves; Downly never strips
 *  another creator's watermark. See Settings copy + phase report. */
enum class WatermarkPreference(val label: String) {
    WITH("Dengan watermark"),
    WITHOUT_AUTHORIZED("Tanpa watermark (versi asli resmi)"),
}

object ProfileTools {
    /** Heuristic: does this URL look like a profile/channel/playlist page
     *  rather than a single media item? Used to route batch mode. */
    fun looksLikeProfile(url: String): Boolean {
        val u = url.lowercase()
        val path = u.substringAfter("://").substringAfter('/', "")
        return when {
            "youtube.com/@" in u || "youtube.com/channel/" in u ||
                "youtube.com/c/" in u || "youtube.com/user/" in u ||
                "youtube.com/playlist" in u -> true
            "tiktok.com/@" in u && "/video/" !in u -> true
            "instagram.com/" in u && "/reel/" !in u && "/p/" !in u &&
                "/tv/" !in u && path.isNotBlank() -> true
            "facebook.com/" in u && "/watch" !in u && "/videos/" !in u &&
                "/reel/" !in u && "fb.watch" !in u && path.isNotBlank() -> true
            ("x.com/" in u || "twitter.com/" in u) && "/status/" !in u &&
                path.isNotBlank() -> true
            else -> false
        }
    }
}

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey val id: String,
    val url: String,
    val title: String,
    val thumbnail: String?,
    val platform: String,
    val quality: String,
    val outputUri: String?,
    val outputName: String?,
    val sizeBytes: Long,
    val finishedAt: Long,
    val kind: String = "VIDEO",
    val durationSec: Long = 0,
)

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY finishedAt DESC")
    fun observeAll(): Flow<List<HistoryEntity>>
    @Insert suspend fun insert(item: HistoryEntity)
    @Update suspend fun update(item: HistoryEntity)
    @Query("DELETE FROM history WHERE id = :id") suspend fun delete(id: String)
    @Query("DELETE FROM history") suspend fun clear()
}

@Database(entities = [HistoryEntity::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
}
