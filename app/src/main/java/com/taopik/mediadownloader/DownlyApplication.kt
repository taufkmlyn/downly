package com.taopik.mediadownloader

import android.app.Application
import androidx.room.Room
import com.taopik.mediadownloader.data.AppDatabase
import com.taopik.mediadownloader.data.SettingsRepository
import com.taopik.mediadownloader.download.DownloadManager
import com.taopik.mediadownloader.download.YtDlpEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class DownlyApplication : Application() {
    val database: AppDatabase by lazy {
        Room.databaseBuilder(this, AppDatabase::class.java, "downly.db")
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val downloadManager: DownloadManager by lazy { DownloadManager(this) }

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        // Warm up yt-dlp/ffmpeg, then auto-update yt-dlp to the newest build
        // on first launch (nightly by default) when network allows. The
        // bundled yt-dlp can lag upstream; failure is silent and retried on
        // next launch / from Settings.
        // Prewarm Python/native libs in background (low priority) so the
        // first fetch doesn't pay engine init.
        YtDlpEngine.prewarm(this)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                // Delay version/update work: it spawns yt-dlp processes
                // and must not compete with the user's first fetch.
                kotlinx.coroutines.delay(12_000)
                YtDlpEngine.init(this@DownlyApplication)
                val settings = settingsRepository.settings.first()
                settingsRepository.setYtDlpVersion(
                    YtDlpEngine.version(this@DownlyApplication))
                if (!settings.ytDlpAutoUpdated) {
                    YtDlpEngine.update(this@DownlyApplication, settings.ytDlpChannel)
                    settingsRepository.setYtDlpVersion(
                        YtDlpEngine.version(this@DownlyApplication))
                    settingsRepository.setYtDlpAutoUpdated(true)
                }
            }
        }
    }
}
