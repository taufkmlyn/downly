package com.taopik.mediadownloader.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.taopik.mediadownloader.CrashLog
import com.taopik.mediadownloader.DownlyPermissions
import com.taopik.mediadownloader.DownlyApplication
import com.taopik.mediadownloader.MainActivity
import com.taopik.mediadownloader.R
import com.taopik.mediadownloader.data.BatchItem
import com.taopik.mediadownloader.data.DownloadTask
import com.taopik.mediadownloader.data.HistoryEntity
import com.taopik.mediadownloader.data.MediaInfo
import com.taopik.mediadownloader.data.Platform
import com.taopik.mediadownloader.data.Quality
import com.taopik.mediadownloader.data.TaskStatus
import com.taopik.mediadownloader.data.UrlTools
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Download queue backed by WorkManager: each task is a unique work request
 * chained sequentially (one active yt-dlp process at a time), survives the
 * app being backgrounded, retries on network failure with backoff, and runs
 * as a foreground service with progress notification while active.
 */
class DownloadManager(private val app: DownlyApplication) {
    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks
    private val cancelled = ConcurrentHashMap.newKeySet<String>()
    private val paused = ConcurrentHashMap.newKeySet<String>()

    fun enqueue(info: MediaInfo, quality: Quality): String {
        // Intentional Image choice: download the best image URL directly
        // when fetch already found it (cover/photo), no re-extraction.
        val effectiveUrl = if (quality.imageOnly && info.imageUrl != null)
            info.imageUrl else info.url
        val task = DownloadTask(
            id = UUID.randomUUID().toString(), url = effectiveUrl, title = info.title,
            thumbnail = info.thumbnail, platform = info.platform, quality = quality,
        )
        _tasks.update { listOf(task) + it }
        schedule(task.id)
        return task.id
    }

    fun enqueueBatch(items: List<BatchItem>, quality: Quality): String {
        val batchId = UUID.randomUUID().toString()
        val newTasks = items.map { item ->
            DownloadTask(
                id = UUID.randomUUID().toString(), url = item.url, title = item.title,
                thumbnail = item.thumbnail, platform = item.platform,
                // Image entries in a batch must not be verified as video.
                quality = if (item.kind == com.taopik.mediadownloader.data.MediaKind.IMAGE)
                    Quality.IMAGE else quality,
                batchId = batchId,
                totalBytes = item.estimatedBytes,
            )
        }
        _tasks.update { newTasks + it }
        newTasks.forEach { schedule(it.id) }
        return batchId
    }

    private fun schedule(taskId: String) {
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workDataOf(DownloadWorker.KEY_TASK_ID to taskId))
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(DownloadWorker.TAG)
            .build()
        WorkManager.getInstance(app)
            .beginUniqueWork(DownloadWorker.CHAIN, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
            .enqueue()
    }

    /** Executed by [DownloadWorker]. Returns true on success. */
    suspend fun executeTask(taskId: String): TaskOutcome {
        val task = _tasks.value.firstOrNull { it.id == taskId }
            ?: return TaskOutcome.Failure("Task not found")
        if (taskId in cancelled) return TaskOutcome.Cancelled
        if (taskId in paused) return TaskOutcome.Paused
        update(taskId) { it.copy(status = TaskStatus.DOWNLOADING, error = null, errorDetail = null) }
        return try {
            // App-private INTERNAL temp dir: always writable, no storage
            // permission. getExternalFilesDir (Android/data/...) is denied
            // with Errno 13 on some MIUI/Android builds — that was the
            // v2.2.0 "Unable to create directory" bug.
            val tmpDir = File(DownlyPermissions.tempBaseDir(app), taskId)
                .apply { mkdirs() }
            val downloaded: File = if (UrlTools.isDirectFile(task.url)) {
                // X thumbnails declare the type only in ?format=webp;
                // name the file with that extension from the start.
                val rawName = task.url.substringBefore('?').substringAfterLast('/')
                    .ifBlank { "download" }
                val ext = UrlTools.directExtension(task.url)
                val name = if (ext != null &&
                    !rawName.lowercase().endsWith(".$ext")) "$rawName.$ext"
                    else rawName
                DirectDownloader.download(
                    task.url, File(tmpDir, name),
                    isCancelled = { taskId in cancelled || taskId in paused },
                ) { pct, speed, done, total ->
                    update(taskId) {
                        it.copy(
                            progress = if (pct < 0 || pct.isNaN()) -1f else sanitizeProgress(pct), speed = speed,
                            downloadedBytes = done, totalBytes = total.coerceAtLeast(0),
                            eta = etaText(done, total, speed),
                        )
                    }
                }
            } else {
                downloadWithFallbacks(task, tmpDir)
            }
            // Sniff + rename unknown extensions (.unknown_video -> .webp)
            // before verification/publish/history.
            val file = MediaSniff.normalizeExtension(downloaded)
            // Type verification by sniffed bytes. A direct-media URL only
            // serves the one file it points at (X thumbnail = image even
            // if 720p was tapped), so publish what it actually is; the
            // IG thumbnail-only guard lives in the yt-dlp path.
            val expectedKind = when {
                task.quality.imageOnly -> com.taopik.mediadownloader.data.MediaKind.IMAGE
                task.quality.audioOnly -> com.taopik.mediadownloader.data.MediaKind.AUDIO
                else -> com.taopik.mediadownloader.data.MediaKind.VIDEO
            }
            val actualKind = MediaSniff.kindOf(file)
            if (actualKind != expectedKind &&
                actualKind != com.taopik.mediadownloader.data.MediaKind.OTHER &&
                !UrlTools.isDirectFile(task.url)) {
                throw EngineException(
                    "Downloaded $actualKind but $expectedKind was requested: ${file.name}",
                    file.name)
            }
            val size = file.length()
            val settings = app.settingsRepository.settings.first()
            val uri = StoragePublisher.publish(app, file, settings.folderTreeUri)
            update(taskId) {
                it.copy(
                    status = TaskStatus.DONE, progress = 1f,
                    outputUri = uri.toString(), outputName = file.name,
                    downloadedBytes = size, totalBytes = size,
                )
            }
            app.database.historyDao().insert(
                HistoryEntity(
                    id = task.id, url = task.url, title = task.title,
                    thumbnail = task.thumbnail, platform = task.platform.label,
                    quality = task.quality.label, outputUri = uri.toString(),
                    outputName = file.name, sizeBytes = size,
                    finishedAt = System.currentTimeMillis(),
                    kind = MediaSniff.kindOf(file).name,
                ),
            )
            // Published: drop temp leftovers (.part, merge fragments).
            runCatching { tmpDir.deleteRecursively() }
            DownloadNotifications.notifyDone(app, task.title)
            TaskOutcome.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // Throwable, not Exception: native init failures surface as
            // Error (UnsatisfiedLinkError etc.) and used to force-close.
            CrashLog.log(app, "download:$taskId", e)
            when {
                taskId in paused -> {
                    update(taskId) { it.copy(status = TaskStatus.PAUSED) }
                    TaskOutcome.Paused
                }
                taskId in cancelled -> {
                    update(taskId) { it.copy(status = TaskStatus.CANCELLED) }
                    TaskOutcome.Cancelled
                }
                isNetworkError(e) -> {
                    val lang = app.settingsRepository.settings.first().language
                    update(taskId) {
                        it.copy(status = TaskStatus.QUEUED,
                            error = if (lang.name == "ID")
                                "Jaringan terputus, akan dicoba lagi…"
                            else "Connection lost, will retry…",
                            errorDetail = ErrorParser.parse(e).detail.ifBlank { null })
                    }
                    TaskOutcome.Retry
                }
                else -> {
                    val lang = app.settingsRepository.settings.first().language
                    val parsed = ErrorParser.parse(e)
                    val report = Diagnostics.report(
                        app, task, YtDlpEngine.version(app), parsed.detail)
                    LogStore.append(app, report)
                    update(taskId) {
                        it.copy(status = TaskStatus.FAILED,
                            error = parsed.human(lang),
                            errorDetail = parsed.detail.ifBlank { null },
                            diagnostics = report)
                    }
                    TaskOutcome.Failure(parsed.human(lang))
                }
            }
        }
    }

    /**
     * Fallback chain (v2.2.0, TikTok bug): 1) yt-dlp normal args;
     * 2) yt-dlp simplified single-MP4 (no merge/post-processing);
     * 3) WebView capture of the public page's media URL + direct download
     *    (TikTok/IG/FB/X only). Retry re-runs the whole chain because
     *    retry() simply reschedules executeTask. Pause/cancel abort the
     *    chain immediately instead of falling through.
     */
    private suspend fun downloadWithFallbacks(
        task: DownloadTask, tmpDir: File,
    ): File {
        val taskId = task.id
        val progress: (Float, Long, String) -> Unit = { pct, eta, speed ->
            update(taskId) {
                it.copy(
                    progress = sanitizeProgress(pct), speed = speed,
                    eta = if (eta > 0) formatEta(eta) else "",
                )
            }
        }
        fun aborted() = taskId in cancelled || taskId in paused
        var lastError: Throwable? = null
        val attemptLogs = mutableListOf<String>()
        for (attempt in DownloadArgs.attemptsFor(
            task.platform, task.quality.audioOnly, task.quality.imageOnly)) {
            try {
                return YtDlpEngine.download(
                    app, taskId, task.url, task.quality, tmpDir,
                    attempt = attempt, onProgress = progress)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (aborted()) throw e
                CrashLog.log(app, "download-attempt:$taskId:$attempt", e)
                attemptLogs += "--- attempt $attempt ---\n" +
                    ((e as? EngineException)?.logTail ?: e.message ?: "")
                lastError = e
                update(taskId) { it.copy(progress = 0f, speed = "", eta = "") }
            }
        }
        // Preserve every attempt's real output for Details/Logs.
        if (attemptLogs.isNotEmpty()) {
            lastError = EngineException(
                lastError?.message ?: "Download failed",
                attemptLogs.joinToString("\n").takeLast(6000))
        }
        val social = task.platform in listOf(
            Platform.TIKTOK, Platform.INSTAGRAM, Platform.FACEBOOK, Platform.X)
        if (social && !task.quality.audioOnly && !task.quality.imageOnly) {
            val mediaUrl = runCatching {
                WebExtractor.extractMediaUrl(app, task.url)
            }.getOrNull()
            if (mediaUrl != null && !aborted()) {
                val safeTitle = task.title.replace(Regex("""[\\/:*?"<>|]"""), " ")
                    .trim().take(80).ifBlank { "video" }
                val ext = UrlTools.directExtension(mediaUrl) ?: "mp4"
                try {
                    return DirectDownloader.download(
                        mediaUrl, File(tmpDir, "$safeTitle.$ext"),
                        isCancelled = { aborted() },
                        referer = task.url,
                    ) { pct, speed, done, total ->
                        update(taskId) {
                            it.copy(
                                progress = if (pct < 0 || pct.isNaN()) -1f
                                    else sanitizeProgress(pct),
                                speed = speed, downloadedBytes = done,
                                totalBytes = total.coerceAtLeast(0),
                                eta = etaText(done, total, speed),
                            )
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    if (aborted()) throw e
                    CrashLog.log(app, "download-webfallback:$taskId", e)
                    lastError = e
                }
            }
        }
        throw lastError ?: IllegalStateException("Download failed")
    }

    companion object {
        /** yt-dlp progress can be NaN/-1 before size is known; Compose
         *  progress indicators must never receive NaN. */
        fun sanitizeProgress(pct: Float): Float =
            if (pct.isNaN() || pct.isInfinite()) 0f else (pct / 100f).coerceIn(0f, 1f)
    }

    sealed interface TaskOutcome {
        data object Success : TaskOutcome
        data object Retry : TaskOutcome
        data object Paused : TaskOutcome
        data object Cancelled : TaskOutcome
        data class Failure(val message: String) : TaskOutcome
    }

    fun pause(id: String) {
        paused += id
        YtDlpEngine.cancel(id)
        update(id) {
            if (it.status == TaskStatus.DOWNLOADING || it.status == TaskStatus.QUEUED)
                it.copy(status = TaskStatus.PAUSED) else it
        }
    }

    fun resume(id: String) {
        paused.remove(id); cancelled.remove(id)
        update(id) { it.copy(status = TaskStatus.QUEUED, error = null, errorDetail = null) }
        schedule(id)
    }

    fun cancel(id: String) {
        cancelled += id
        YtDlpEngine.cancel(id)
        update(id) { it.copy(status = TaskStatus.CANCELLED) }
    }

    fun retry(id: String) {
        cancelled.remove(id); paused.remove(id)
        update(id) { it.copy(status = TaskStatus.QUEUED, error = null, errorDetail = null, progress = 0f) }
        schedule(id)
    }

    fun remove(id: String) {
        cancel(id)
        _tasks.update { list -> list.filterNot { it.id == id } }
    }

    fun clearFinished() {
        _tasks.update { list ->
            list.filterNot {
                it.status == TaskStatus.DONE || it.status == TaskStatus.CANCELLED
            }
        }
    }

    private fun update(id: String, transform: (DownloadTask) -> DownloadTask) {
        _tasks.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    private fun isNetworkError(e: Throwable): Boolean =
        e is IOException || ErrorParser.parse(e).kind == ErrorParser.Kind.NETWORK

    private fun etaText(done: Long, total: Long, speed: String): String {
        if (total <= 0 || done <= 0 || done >= total) return ""
        val m = Regex("""([\d.]+)\s*(MB|KB|B)/s""").find(speed) ?: return ""
        val value = m.groupValues[1].toDoubleOrNull() ?: return ""
        val bytesPerSec = when (m.groupValues[2]) {
            "MB" -> value * 1_048_576
            "KB" -> value * 1024
            else -> value
        }
        if (bytesPerSec <= 0) return ""
        return formatEta(((total - done) / bytesPerSec).toLong().coerceAtLeast(1))
    }

    private fun formatEta(seconds: Long): String = when {
        seconds >= 3600 -> "${seconds / 3600}j ${(seconds % 3600) / 60}m"
        seconds >= 60 -> "${seconds / 60}m ${seconds % 60}d"
        else -> "${seconds}d"
    }

}

class DownloadWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun getForegroundInfo(): ForegroundInfo =
        DownloadNotifications.foregroundInfo(applicationContext, "Menyiapkan unduhan…")

    override suspend fun doWork(): Result {
        val taskId = inputData.getString(KEY_TASK_ID) ?: return Result.failure()
        val app = applicationContext as DownlyApplication
        runCatching {
            setForeground(
                DownloadNotifications.foregroundInfo(
                    applicationContext,
                    app.downloadManager.tasks.value
                        .firstOrNull { it.id == taskId }?.title ?: "Mengunduh…",
                ),
            )
        }
        val outcome = try {
            app.downloadManager.executeTask(taskId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            CrashLog.log(applicationContext, "worker:$taskId", e)
            DownloadManager.TaskOutcome.Failure(e.message ?: e.javaClass.simpleName)
        }
        return when (outcome) {
            is DownloadManager.TaskOutcome.Success -> Result.success()
            is DownloadManager.TaskOutcome.Retry ->
                if (runAttemptCount < 3) Result.retry() else Result.failure()
            is DownloadManager.TaskOutcome.Paused,
            is DownloadManager.TaskOutcome.Cancelled -> Result.success()
            is DownloadManager.TaskOutcome.Failure -> Result.failure()
        }
    }

    companion object {
        const val KEY_TASK_ID = "task_id"
        const val TAG = "downly-download"
        const val CHAIN = "downly-download-chain"
    }
}

object DownloadNotifications {
    private const val CHANNEL = "downloads"
    private const val NOTIF_ID = 42

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Unduhan", NotificationManager.IMPORTANCE_LOW)
                    .apply { description = "Progres unduhan Downly" },
            )
        }
    }

    fun foregroundInfo(context: Context, title: String): ForegroundInfo {
        ensureChannel(context)
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Mengunduh dengan Downly")
            .setContentText(title)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(0, 0, true)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIF_ID, notif)
        }
    }

    fun notifyDone(context: Context, title: String) {
        ensureChannel(context)
        val open = PendingIntent.getActivity(
            context, 1, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Unduhan selesai")
            .setContentText(title)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        // POST_NOTIFICATIONS may be denied: never let notify crash a download.
        runCatching {
            context.getSystemService(NotificationManager::class.java).notify(43, notif)
        }
    }
}
