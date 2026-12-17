package com.taopik.mediadownloader.download

import android.content.Context
import android.os.Build
import com.taopik.mediadownloader.BuildConfig
import com.taopik.mediadownloader.DownlyPermissions
import com.taopik.mediadownloader.data.DownloadTask
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Diagnostics report Taopik can copy/share when a download fails, plus
 *  last-error persistence for Settings > Diagnostics. No credentials. */
object Diagnostics {
    private fun lastErrorFile(context: Context) =
        File(context.filesDir, "last_error.txt")

    fun saveLastError(context: Context, report: String) {
        runCatching { lastErrorFile(context).writeText(report.take(8000)) }
    }

    fun lastError(context: Context): String? = runCatching {
        lastErrorFile(context).takeIf { it.exists() }?.readText()
    }.getOrNull()

    fun report(
        context: Context,
        task: DownloadTask?,
        ytDlpVersion: String,
        errorTail: String,
    ): String = buildString {
        appendLine("Downly diagnostics")
        appendLine("App: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("yt-dlp: $ytDlpVersion")
        if (task != null) {
            appendLine("Platform: ${task.platform.label}")
            appendLine("Quality: ${task.quality.label}")
            appendLine("Title: ${task.title}")
            appendLine("URL: ${task.url}")
            appendLine("Status: ${task.status}")
        }
        appendLine("--- error tail ---")
        appendLine(errorTail.ifBlank { "(no error output captured)" })
    }

    /** Engine init + version; returns human result, never throws. */
    suspend fun engineTest(context: Context): String = withContext(Dispatchers.IO) {
        runCatching {
            YtDlpEngine.init(context)
            "OK — yt-dlp ${YtDlpEngine.version(context)}"
        }.getOrElse { "FAILED — ${it.message ?: it.javaClass.simpleName}" }
    }

    /** Internal temp writable + MediaStore publish/delete round-trip. */
    suspend fun storageTest(context: Context): String = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(DownlyPermissions.tempBaseDir(context), "diag-test")
                .apply { mkdirs() }
            val f = File(dir, "downly-diag-test.txt")
            f.writeText("downly storage test")
            check(f.readText() == "downly storage test")
            val uri = StoragePublisher.publish(context, f, null)
            runCatching { context.contentResolver.delete(uri, null, null) }
            dir.deleteRecursively()
            "OK — internal temp + MediaStore publish"
        }.getOrElse { "FAILED — ${it.message ?: it.javaClass.simpleName}" }
    }
}

/** Persistent error-history log for the Logs screen (filesDir/downly_logs.txt,
 *  newest first, capped). Each entry is a full diagnostics report. */
object LogStore {
    private const val SEP = "\n=====DOWNLY-LOG-ENTRY=====\n"
    private fun file(context: Context) = File(context.filesDir, "downly_logs.txt")

    @Synchronized
    fun append(context: Context, report: String) {
        runCatching {
            val stamped = "[${java.text.SimpleDateFormat(
                "yyyy-MM-dd HH:mm:ss", java.util.Locale.US)
                .format(java.util.Date())}]\n" + report.trim()
            val old = file(context).takeIf { it.exists() }?.readText() ?: ""
            val entries = (listOf(stamped) + old.split(SEP))
                .filter { it.isNotBlank() }.take(30)
            file(context).writeText(entries.joinToString(SEP).take(120_000))
            Diagnostics.saveLastError(context, stamped)
        }
    }

    fun entries(context: Context): List<String> = runCatching {
        file(context).takeIf { it.exists() }?.readText()
            ?.split(SEP)?.filter { it.isNotBlank() } ?: emptyList()
    }.getOrDefault(emptyList())

    fun clear(context: Context) {
        runCatching { file(context).delete() }
        runCatching { File(context.filesDir, "last_error.txt").delete() }
    }
}
