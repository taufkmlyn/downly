package com.taopik.mediadownloader.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.taopik.mediadownloader.CrashLog
import com.taopik.mediadownloader.DownlyApplication
import com.taopik.mediadownloader.data.DownloadTask
import com.taopik.mediadownloader.data.HistoryEntity
import com.taopik.mediadownloader.data.MediaInfo
import com.taopik.mediadownloader.data.Quality
import com.taopik.mediadownloader.data.Settings
import com.taopik.mediadownloader.data.AppLanguage
import com.taopik.mediadownloader.data.BatchItem
import com.taopik.mediadownloader.data.ProfileTools
import com.taopik.mediadownloader.data.UrlTools
import com.taopik.mediadownloader.data.WatermarkPreference
import com.taopik.mediadownloader.download.Diagnostics
import com.taopik.mediadownloader.download.ErrorParser
import com.taopik.mediadownloader.download.LogStore
import com.taopik.mediadownloader.download.WebExtractor
import com.taopik.mediadownloader.download.YtDlpEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

sealed interface BatchState {
    data object Idle : BatchState
    data object Loading : BatchState
    data class Ready(val items: List<BatchItem>, val sourceUrl: String) : BatchState
    data class Error(val message: String) : BatchState
}

enum class FetchStage { CONNECTING, EXTRACTING }

sealed interface FetchState {
    data object Idle : FetchState
    data class Loading(val stage: FetchStage = FetchStage.CONNECTING) : FetchState
    data class Ready(val info: MediaInfo) : FetchState
    data class Error(val message: String) : FetchState
}

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private fun tr(en: String, id: String): String =
        if (settings.value.language == AppLanguage.ID) id else en
    private val app = application as DownlyApplication

    val settings: StateFlow<Settings> = app.settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, Settings())
    val tasks: StateFlow<List<DownloadTask>> = app.downloadManager.tasks
    val history: StateFlow<List<HistoryEntity>> = app.database.historyDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _fetch = MutableStateFlow<FetchState>(FetchState.Idle)
    val fetch: StateFlow<FetchState> = _fetch.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()
    fun clearNotice() { _notice.value = null }
    fun clearFetch() { _fetch.value = FetchState.Idle }

    private var fetchJob: Job? = null
    private var prefetchJob: Job? = null
    private var fetchingUrl: String? = null

    /** Prefetch when a valid single-media URL is detected in the field /
     *  clipboard (debounced): by the time the user taps Download the info
     *  is already cached, so the Download screen opens instantly. */
    fun prefetch(rawText: String) {
        val url = UrlTools.extractUrl(rawText) ?: return
        if (isProfileUrl(url) || url == fetchingUrl) return
        prefetchJob?.cancel()
        prefetchJob = viewModelScope.launch {
            delay(600)
            fetchingUrl = url
            runCatching { YtDlpEngine.fetchInfo(app, url) }
            if (fetchingUrl == url) fetchingUrl = null
        }
    }

    fun cancelFetch() {
        fetchJob?.cancel(); prefetchJob?.cancel()
        fetchingUrl?.let { YtDlpEngine.cancelFetch(it) }
        fetchingUrl = null
        _fetch.value = FetchState.Idle
    }

    fun fetchInfo(rawText: String) {
        val url = UrlTools.extractUrl(rawText)
        if (url == null) {
            _fetch.value = FetchState.Error(tr("No link found. Paste a valid video link.", "Tautan tidak ditemukan. Tempel tautan video yang valid."))
            return
        }
        _fetch.value = FetchState.Loading(FetchStage.CONNECTING)
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            // Join an in-flight prefetch of the same URL via the cache:
            // fetchInfo returns instantly once prefetch has populated it.
            val stageJob = launch {
                delay(1_200)
                if (_fetch.value is FetchState.Loading) {
                    _fetch.value = FetchState.Loading(FetchStage.EXTRACTING)
                }
            }
            try {
                if (fetchingUrl == url) prefetchJob?.join()
                fetchingUrl = url
                val info = YtDlpEngine.fetchInfo(app, url)
                stageJob.cancel()
                _fetch.value = FetchState.Ready(info)
            } catch (e: Throwable) {
                // Fallback: public page media capture for IG/TikTok/Facebook.
                val mediaUrl = runCatching { WebExtractor.extractMediaUrl(app, url) }.getOrNull()
                if (mediaUrl != null) {
                    // Captured URL may be an image (X thumbnail): say so,
                    // so the Download screen defaults to Image, not 720p.
                    val kind = UrlTools.directKind(mediaUrl)
                    _fetch.value = FetchState.Ready(
                        MediaInfo(
                            url = mediaUrl,
                            title = tr("Media from ${UrlTools.detectPlatform(url).label}", "Media dari ${UrlTools.detectPlatform(url).label}"),
                            thumbnail = if (kind == com.taopik.mediadownloader.data.MediaKind.IMAGE)
                                mediaUrl else null,
                            durationSec = null, uploader = null,
                            platform = UrlTools.detectPlatform(url),
                            formatsSummary = tr("Public page extraction", "Ekstraksi halaman publik"),
                            hasVideo = kind != com.taopik.mediadownloader.data.MediaKind.IMAGE,
                            hasImage = kind == com.taopik.mediadownloader.data.MediaKind.IMAGE,
                            imageUrl = if (kind == com.taopik.mediadownloader.data.MediaKind.IMAGE)
                                mediaUrl else null,
                        )
                    )
                } else if (e is kotlinx.coroutines.CancellationException) {
                    _fetch.value = FetchState.Idle
                } else {
                    val parsed = ErrorParser.parse(e)
                    LogStore.append(app, Diagnostics.report(
                        app, null, YtDlpEngine.version(app),
                        "fetchInfo $url\n" + parsed.detail))
                    _fetch.value = FetchState.Error(
                        parsed.human(settings.value.language))
                }
            }
        }
    }

    private val _batch = MutableStateFlow<BatchState>(BatchState.Idle)
    val batch: StateFlow<BatchState> = _batch.asStateFlow()

    /** True when [rawText] contains a profile/channel/playlist URL. */
    fun isProfileUrl(rawText: String): Boolean =
        UrlTools.extractUrl(rawText)?.let { ProfileTools.looksLikeProfile(it) } ?: false

    fun fetchBatch(rawText: String) {
        val url = UrlTools.extractUrl(rawText)
        if (url == null) {
            _batch.value = BatchState.Error(
                tr("No profile link found. Paste a public account/channel link.", "Tautan profil tidak ditemukan. Tempel tautan akun/channel publik."))
            return
        }
        _batch.value = BatchState.Loading
        viewModelScope.launch {
            try {
                val items = YtDlpEngine.fetchBatch(app, url)
                _batch.value = BatchState.Ready(items, url)
            } catch (e: Throwable) {
                LogStore.append(app, Diagnostics.report(
                    app, null, YtDlpEngine.version(app),
                    "fetchBatch $url\n" + ErrorParser.parse(e).detail))
                _batch.value = BatchState.Error(
                    ErrorParser.human(e, settings.value.language) +
                    tr("\nDownly only reads public media without login; private/restricted accounts aren't supported.",
                       "\nDownly hanya membaca media publik tanpa login; akun privat/terbatas tidak didukung."))
            }
        }
    }

    fun clearBatch() { _batch.value = BatchState.Idle }

    fun startBatch(items: List<BatchItem>, quality: Quality) {
        if (items.isEmpty()) return
        app.downloadManager.enqueueBatch(items, quality)
        _notice.value = tr("${items.size} items added to the download queue", "${items.size} media ditambahkan ke antrean unduhan")
    }

    private val _activeTaskId = MutableStateFlow<String?>(null)
    val activeTaskId: StateFlow<String?> = _activeTaskId.asStateFlow()

    /** Starts download, keeps preview info so the Download screen can show
     *  progress/completion in place. Returns task id (null if no preview). */
    fun startDownload(quality: Quality): String? {
        val info = (_fetch.value as? FetchState.Ready)?.info ?: return null
        val id = runCatching { app.downloadManager.enqueue(info, quality) }
            .onFailure { CrashLog.log(app, "enqueue", it) }
            .getOrNull() ?: return null
        _activeTaskId.value = id
        return id
    }

    fun resetDownloadFlowKeepFetch() { _activeTaskId.value = null }

    fun resetDownloadFlow() {
        _activeTaskId.value = null
        _fetch.value = FetchState.Idle
    }

    fun pause(id: String) = app.downloadManager.pause(id)
    fun resume(id: String) = app.downloadManager.resume(id)
    fun cancel(id: String) = app.downloadManager.cancel(id)
    fun retry(id: String) = app.downloadManager.retry(id)
    fun removeTask(id: String) = app.downloadManager.remove(id)
    fun clearFinishedTasks() = app.downloadManager.clearFinished()

    fun deleteHistory(item: HistoryEntity) {
        viewModelScope.launch { app.database.historyDao().delete(item.id) }
    }
    fun clearHistory() {
        viewModelScope.launch { app.database.historyDao().clear() }
    }

    fun setDefaultQuality(q: Quality) =
        viewModelScope.launch { app.settingsRepository.setQuality(q) }
    fun setFolder(uri: String?) =
        viewModelScope.launch { app.settingsRepository.setFolder(uri) }
    fun setReduceTransparency(v: Boolean) =
        viewModelScope.launch { app.settingsRepository.setReduceTransparency(v) }
    fun setDarkMode(v: Boolean?) =
        viewModelScope.launch { app.settingsRepository.setDarkMode(v) }
    fun setWatermark(v: WatermarkPreference) =
        viewModelScope.launch { app.settingsRepository.setWatermark(v) }
    fun setLanguage(v: AppLanguage) =
        viewModelScope.launch { app.settingsRepository.setLanguage(v) }
    fun setLibraryGrid(v: Boolean) =
        viewModelScope.launch { app.settingsRepository.setLibraryGrid(v) }

    private val _updating = MutableStateFlow(false)
    val updating: StateFlow<Boolean> = _updating.asStateFlow()
    fun updateYtDlp() {
        if (_updating.value) return
        _updating.value = true
        viewModelScope.launch {
            try {
                val before = YtDlpEngine.version(app)
                val channel = settings.value.ytDlpChannel
                val status = YtDlpEngine.update(app, channel)
                val version = YtDlpEngine.version(app)
                app.settingsRepository.setYtDlpVersion(version)
                app.settingsRepository.setYtDlpAutoUpdated(true)
                _notice.value =
                    "yt-dlp ($channel): $before → $version ($status)"
            } catch (e: Throwable) {
                _notice.value = tr("Failed to update yt-dlp: ${e.message?.take(120)}", "Gagal memperbarui yt-dlp: ${e.message?.take(120)}")
            } finally { _updating.value = false }
        }
    }

    fun setYtDlpChannel(channel: String) =
        viewModelScope.launch { app.settingsRepository.setYtDlpChannel(channel) }

    fun refreshVersion() {
        viewModelScope.launch {
            runCatching {
                app.settingsRepository.setYtDlpVersion(YtDlpEngine.version(app))
            }
        }
    }
}
