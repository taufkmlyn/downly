package com.taopik.mediadownloader.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.taopik.mediadownloader.data.AppLanguage
import com.taopik.mediadownloader.data.Quality
import com.taopik.mediadownloader.data.TaskStatus
import com.taopik.mediadownloader.data.WatermarkPreference

/** In-app localization: instant switch, no restart. English (US) is default. */
data class Strings(
    val home: String, val downloads: String, val history: String, val settings: String,
    val back: String, val clear: String, val heroTitle: String, val heroSub: String,
    val getStarted: String, val pasteLink: String, val fetchingInfo: String,
    val viewAccountMedia: String, val download: String, val batchLink: String,
    val supportedPlatforms: String, val viewAll: String, val others: String,
    val platformsNote: String, val downloadHistory: String, val noDownloadsYet: String,
    val noDownloadsYetSub: String, val chooseQuality: String,
    val batchTitle: String, val batchSub: String, val pasteAccountLink: String,
    val loadingMediaList: String, val loadMediaList: String, val batchEmptyTitle: String,
    val batchEmptySub: String, val cantLoadList: String, val all: String,
    val video: String, val image: String, val audio: String, val newest: String,
    val oldest: String, val selectAll: String, val deselect: String, val selected: String,
    val noMediaFilter: String, val noMediaFilterSub: String,
    val downloadsSub: String, val tabActive: String, val tabQueued: String,
    val tabDone: String, val tabFailed: String, val emptyActive: String,
    val emptyQueued: String, val emptyDone: String, val emptyFailed: String,
    val emptyDownloadsSub: String, val clearFinished: String, val pause: String,
    val resume: String, val retry: String, val cancel: String, val remaining: String,
    val openFile: String, val options: String, val preview: String, val openInOther: String,
    val share: String, val deleteFromHistory: String, val historySub: String,
    val listView: String, val gridView: String, val sortName: String, val sortSize: String,
    val libraryEmpty: String, val libraryEmptySub: String, val previewUnavailable: String,
    val open: String, val close: String, val appearance: String, val system: String,
    val light: String, val dark: String, val reduceTransparency: String,
    val reduceTransparencySub: String, val defaultQuality: String, val destinationFolder: String,
    val defaultFolder: String, val customFolder: String, val choose: String, val reset: String,
    val watermarkPref: String, val watermarkNoteLong: String, val engine: String,
    val updating: String, val updateYtDlp: String, val language: String,
    val downloadScreen: String, val preparing: String, val fetchingPreview: String,
    val startDownload: String, val downloadingNow: String, val downloadComplete: String,
    val downloadFailed: String, val savedTo: String, val backHome: String,
    val viewDownloads: String, val speed: String, val eta: String,
    val qualityBest: String, val qualityMp3: String, val qualityM4a: String,
    val wmWith: String, val wmWithout: String, val wmNoteWith: String, val wmNoteWithout: String,
    val statusQueued: String, val statusFetching: String, val statusDownloading: String,
    val statusPaused: String, val statusDone: String, val statusFailed: String,
    val statusCancelled: String, val directFile: String, val untitled: String,
    val languageEnglish: String, val languageIndonesian: String,
    val engineNote: String, val aboutNote: String, val nightlyLatest: String,
    val details: String, val hideDetails: String,
    val permissions: String, val permNotifications: String, val permNotificationsSub: String,
    val permMedia: String, val permMediaSub: String, val permGranted: String,
    val permPartial: String, val permDenied: String, val permNotNeeded: String,
    val permGrant: String, val permOpenSettings: String,
    val notifRationaleTitle: String, val notifRationaleBody: String,
    val notifRationaleAllow: String, val notifRationaleSkip: String,
    val mediaRationaleTitle: String, val mediaRationaleBody: String,
    val libraryScanNote: String, val storageNote: String,
    val logs: String, val logsSub: String, val noLogs: String, val clearLogs: String,
    val copyDiagnostics: String, val shareDiagnostics: String, val copied: String,
    val diagnostics: String, val runDiagnostics: String, val lastError: String,
)

val EnStrings = Strings(
    home = "Home", downloads = "Downloads", history = "History", settings = "Settings",
    back = "Back", clear = "Clear", heroTitle = "Download\nVideo & Images",
    heroSub = "from many platforms\nwith ease", getStarted = "Get Started  ›",
    pasteLink = "Paste link here…", fetchingInfo = "Fetching info…",
    viewAccountMedia = "View Account Media (Batch)", download = "Download",
    batchLink = "Batch download from a public account/channel  ›",
    supportedPlatforms = "Supported Platforms", viewAll = "View All", others = "Others",
    platformsNote = "Plus 1,000+ other public sites via yt-dlp. Private/paid content is not supported.",
    downloadHistory = "Download History", noDownloadsYet = "No downloads yet",
    noDownloadsYetSub = "Paste a public media link above to start downloading.",
    chooseQuality = "Choose quality",
    batchTitle = "Batch Account Download", batchSub = "Public media from a profile/channel/playlist",
    pasteAccountLink = "Paste account/channel link…", loadingMediaList = "Loading media list…",
    loadMediaList = "Load Media List", batchEmptyTitle = "Batch from a public account",
    batchEmptySub = "Example: youtube.com/@channel, tiktok.com/@account, instagram.com/account. Only media publicly accessible without login will be shown.",
    cantLoadList = "Couldn't load the list", all = "All", video = "Video", image = "Images",
    audio = "Audio", newest = "Newest ↓", oldest = "Oldest ↑", selectAll = "Select All",
    deselect = "Deselect", selected = "selected", noMediaFilter = "No media for this filter",
    noMediaFilterSub = "Try the All filter, or load another account.",
    downloadsSub = "Queue runs in the background (WorkManager)",
    tabActive = "Active", tabQueued = "Queued", tabDone = "Done", tabFailed = "Failed",
    emptyActive = "No active downloads", emptyQueued = "Queue is empty",
    emptyDone = "Nothing finished yet", emptyFailed = "No failed downloads",
    emptyDownloadsSub = "Downloads you start will appear here with real progress.",
    clearFinished = "Clear finished/cancelled list", pause = "Pause", resume = "Resume",
    retry = "Retry", cancel = "Cancel", remaining = "left", openFile = "Open file",
    options = "Options", preview = "Preview", openInOther = "Open in another app",
    share = "Share", deleteFromHistory = "Delete from history",
    historySub = "Library of downloaded media", listView = "List view", gridView = "Grid view",
    sortName = "Name", sortSize = "Size", libraryEmpty = "Library is still empty",
    libraryEmptySub = "Finished downloads will appear here to preview, share, or delete.",
    previewUnavailable = "Preview isn't available for this format. Use Open to play it in another app.",
    open = "Open", close = "Close", appearance = "Appearance", system = "System",
    light = "Light", dark = "Dark", reduceTransparency = "Reduce transparency",
    reduceTransparencySub = "Solid cards without blur (saves battery)",
    defaultQuality = "Default quality", destinationFolder = "Destination folder",
    defaultFolder = "Movies/Pictures/Music/Download \u2022 Downly (default)", customFolder = "Your chosen folder",
    choose = "Choose", reset = "Reset", watermarkPref = "Watermark Preference",
    watermarkNoteLong = "Downly never removes another creator's watermark or attribution. The no-watermark option only applies when the platform itself serves an official original without a watermark (e.g. a file you own or may use). If that official version isn't available, the public version is downloaded as-is and we tell you on the download screen.",
    engine = "Download Engine", updating = "Updating…", updateYtDlp = "Update yt-dlp to Latest",
    language = "Language", downloadScreen = "Download", preparing = "Preparing…",
    fetchingPreview = "Fetching preview…", startDownload = "Download",
    downloadingNow = "Downloading…", downloadComplete = "Download complete",
    downloadFailed = "Download failed", savedTo = "Saved to", backHome = "Back to Home",
    viewDownloads = "View Downloads", speed = "Speed", eta = "ETA",
    qualityBest = "Best", qualityMp3 = "MP3 Audio", qualityM4a = "M4A Audio",
    wmWith = "With watermark", wmWithout = "Without watermark (official original)",
    wmNoteWith = "Watermark preference: with watermark (as served by the platform).",
    wmNoteWithout = "Watermark preference: no watermark only if the platform serves an official original without one. Downly never strips another creator's watermark; if no official version exists, the public version is downloaded as-is.",
    statusQueued = "Queued", statusFetching = "Fetching info", statusDownloading = "Downloading",
    statusPaused = "Paused", statusDone = "Done", statusFailed = "Failed",
    statusCancelled = "Cancelled", directFile = "Direct file", untitled = "Untitled",
    languageEnglish = "English (US)", languageIndonesian = "Bahasa Indonesia",
    engineNote = "Installed version: yt-dlp %s\nDownly auto-updates to the newest build on first launch. Nightly = newest (recommended); Stable = monthly release.",
    aboutNote = "Public/authorized content only. Engine: youtubedl-android (GPL-3.0); public distribution must include GPL-3.0 source code.",
    nightlyLatest = "Nightly (latest)",
    details = "Details", hideDetails = "Hide details",
    permissions = "Permissions",
    permNotifications = "Notifications",
    permNotificationsSub = "Download progress and completion alerts",
    permMedia = "Photos & videos",
    permMediaSub = "Lets History scan your Downly library folders. Downloading itself needs no storage permission.",
    permGranted = "Allowed", permPartial = "Partial access", permDenied = "Not allowed",
    permNotNeeded = "Not needed on this Android version",
    permGrant = "Allow", permOpenSettings = "Open app settings",
    notifRationaleTitle = "Allow notifications?",
    notifRationaleBody = "Downly shows download progress and tells you when a download finishes. You can decline — downloads still work.",
    notifRationaleAllow = "Allow", notifRationaleSkip = "Not now",
    mediaRationaleTitle = "Allow access to photos & videos?",
    mediaRationaleBody = "Downly only scans its Downly library folders so History can show your downloaded media. On Android 14+ you can also pick limited access. Downloading works without this permission.",
    libraryScanNote = "%d file(s) found in Downly folders on this device",
    storageNote = "Videos go to Movies/Downly, images to Pictures/Downly, audio to Music/Downly, other files to Download/Downly. No storage permission is needed on Android 10+.",
    logs = "Logs", logsSub = "Error history & diagnostics — copy/share to report a bug",
    noLogs = "No errors logged yet. Failed downloads will appear here with full details.",
    clearLogs = "Clear logs", copyDiagnostics = "Copy diagnostics",
    shareDiagnostics = "Share diagnostics", copied = "Diagnostics copied",
    diagnostics = "Diagnostics", runDiagnostics = "Run engine + storage test",
    lastError = "Last error",
)

val IdStrings = Strings(
    home = "Beranda", downloads = "Unduhan", history = "Riwayat", settings = "Pengaturan",
    back = "Kembali", clear = "Bersihkan", heroTitle = "Download\nVideo & Gambar",
    heroSub = "dari berbagai platform\ndengan mudah", getStarted = "Mulai Sekarang  ›",
    pasteLink = "Tempel link di sini…", fetchingInfo = "Mengambil info…",
    viewAccountMedia = "Lihat Media Akun (Batch)", download = "Download",
    batchLink = "Unduh batch dari akun/channel publik  ›",
    supportedPlatforms = "Dukungan Platform", viewAll = "Lihat Semua", others = "Lainnya",
    platformsNote = "Plus 1.000+ situs publik lain via yt-dlp. Konten privat/berbayar tidak didukung.",
    downloadHistory = "Riwayat Unduhan", noDownloadsYet = "Belum ada unduhan",
    noDownloadsYetSub = "Tempel tautan media publik di atas untuk mulai mengunduh.",
    chooseQuality = "Pilih kualitas",
    batchTitle = "Unduh Batch Akun", batchSub = "Media publik dari profil/channel/playlist",
    pasteAccountLink = "Tempel link akun/channel…", loadingMediaList = "Memuat daftar media…",
    loadMediaList = "Muat Daftar Media", batchEmptyTitle = "Batch dari akun publik",
    batchEmptySub = "Contoh: youtube.com/@channel, tiktok.com/@akun, instagram.com/akun. Hanya media yang dapat diakses publik tanpa login yang akan ditampilkan.",
    cantLoadList = "Tidak bisa memuat daftar", all = "Semua", video = "Video", image = "Gambar",
    audio = "Audio", newest = "Terbaru ↓", oldest = "Terlama ↑", selectAll = "Pilih Semua",
    deselect = "Batal Pilih", selected = "dipilih", noMediaFilter = "Tidak ada media pada filter ini",
    noMediaFilterSub = "Coba filter Semua, atau muat akun lain.",
    downloadsSub = "Antrean berjalan di latar belakang (WorkManager)",
    tabActive = "Aktif", tabQueued = "Antre", tabDone = "Selesai", tabFailed = "Gagal",
    emptyActive = "Tidak ada unduhan aktif", emptyQueued = "Antrean kosong",
    emptyDone = "Belum ada yang selesai", emptyFailed = "Tidak ada unduhan gagal",
    emptyDownloadsSub = "Unduhan yang kamu mulai akan muncul di sini dengan progres nyata.",
    clearFinished = "Bersihkan daftar selesai/batal", pause = "Jeda", resume = "Lanjut",
    retry = "Coba lagi", cancel = "Batalkan", remaining = "sisa", openFile = "Buka file",
    options = "Opsi", preview = "Pratinjau", openInOther = "Buka di aplikasi lain",
    share = "Bagikan", deleteFromHistory = "Hapus dari riwayat",
    historySub = "Library media yang sudah diunduh", listView = "Tampilan daftar",
    gridView = "Tampilan grid", sortName = "Nama", sortSize = "Ukuran",
    libraryEmpty = "Library masih kosong",
    libraryEmptySub = "Media selesai unduh akan muncul di sini untuk dipratinjau, dibagikan, atau dihapus.",
    previewUnavailable = "Pratinjau tidak tersedia untuk format ini. Gunakan Buka untuk memutar di aplikasi lain.",
    open = "Buka", close = "Tutup", appearance = "Tampilan", system = "Sistem",
    light = "Terang", dark = "Gelap", reduceTransparency = "Kurangi transparansi",
    reduceTransparencySub = "Kartu solid tanpa blur (lebih hemat baterai)",
    defaultQuality = "Kualitas bawaan", destinationFolder = "Folder tujuan",
    defaultFolder = "Movies/Pictures/Music/Download \u2022 Downly (bawaan)", customFolder = "Folder pilihan kamu",
    choose = "Pilih", reset = "Reset", watermarkPref = "Preferensi Watermark",
    watermarkNoteLong = "Downly tidak pernah menghapus watermark atau atribusi kreator lain. Pilihan tanpa watermark hanya berlaku bila platform sendiri menyajikan versi asli resmi tanpa watermark (mis. file yang kamu miliki/berhak gunakan). Bila versi resmi itu tidak tersedia, unduhan memakai versi publik apa adanya dan kami beri tahu di layar download.",
    engine = "Mesin Unduhan", updating = "Memperbarui…", updateYtDlp = "Perbarui yt-dlp ke Terbaru",
    language = "Bahasa", downloadScreen = "Download", preparing = "Menyiapkan…",
    fetchingPreview = "Mengambil pratinjau…", startDownload = "Download",
    downloadingNow = "Mengunduh…", downloadComplete = "Unduhan selesai",
    downloadFailed = "Unduhan gagal", savedTo = "Tersimpan di", backHome = "Kembali ke Beranda",
    viewDownloads = "Lihat Unduhan", speed = "Kecepatan", eta = "ETA",
    qualityBest = "Terbaik", qualityMp3 = "Audio MP3", qualityM4a = "Audio M4A",
    wmWith = "Dengan watermark", wmWithout = "Tanpa watermark (versi asli resmi)",
    wmNoteWith = "Preferensi watermark: dengan watermark (sesuai versi yang disajikan platform).",
    wmNoteWithout = "Preferensi watermark: tanpa watermark hanya bila platform menyajikan versi asli resmi tanpa watermark. Downly tidak menghapus watermark kreator lain; bila versi resmi tidak tersedia, yang diunduh adalah versi publik apa adanya.",
    statusQueued = "Mengantre", statusFetching = "Mengambil info", statusDownloading = "Mengunduh",
    statusPaused = "Dijeda", statusDone = "Selesai", statusFailed = "Gagal",
    statusCancelled = "Dibatalkan", directFile = "File langsung", untitled = "Tanpa judul",
    languageEnglish = "English (US)", languageIndonesian = "Bahasa Indonesia",
    engineNote = "Versi terpasang: yt-dlp %s\nDownly otomatis memperbarui ke build terbaru saat pertama dijalankan. Channel Nightly = paling baru (disarankan); Stable = rilis bulanan.",
    aboutNote = "Hanya konten publik/berizin. Mesin youtubedl-android (GPL-3.0); distribusi publik wajib menyertakan source code GPL-3.0.",
    nightlyLatest = "Nightly (terbaru)",
    details = "Detail", hideDetails = "Sembunyikan detail",
    permissions = "Izin Aplikasi",
    permNotifications = "Notifikasi",
    permNotificationsSub = "Progres unduhan dan pemberitahuan selesai",
    permMedia = "Foto & video",
    permMediaSub = "Agar Riwayat bisa memindai folder library Downly. Mengunduh sendiri tidak butuh izin storage.",
    permGranted = "Diizinkan", permPartial = "Akses sebagian", permDenied = "Belum diizinkan",
    permNotNeeded = "Tidak perlu di versi Android ini",
    permGrant = "Izinkan", permOpenSettings = "Buka pengaturan aplikasi",
    notifRationaleTitle = "Izinkan notifikasi?",
    notifRationaleBody = "Downly menampilkan progres unduhan dan memberi tahu saat unduhan selesai. Boleh ditolak — unduhan tetap jalan.",
    notifRationaleAllow = "Izinkan", notifRationaleSkip = "Nanti saja",
    mediaRationaleTitle = "Izinkan akses foto & video?",
    mediaRationaleBody = "Downly hanya memindai folder library Downly agar Riwayat bisa menampilkan media unduhanmu. Di Android 14+ kamu juga bisa memilih akses terbatas. Mengunduh tetap bisa tanpa izin ini.",
    libraryScanNote = "%d file ditemukan di folder Downly di perangkat ini",
    storageNote = "Video ke Movies/Downly, gambar ke Pictures/Downly, audio ke Music/Downly, file lain ke Download/Downly. Di Android 10+ tidak perlu izin storage.",
    logs = "Log", logsSub = "Riwayat error & diagnostik — salin/bagikan untuk lapor bug",
    noLogs = "Belum ada error tercatat. Unduhan gagal akan muncul di sini dengan detail penuh.",
    clearLogs = "Bersihkan log", copyDiagnostics = "Salin diagnostik",
    shareDiagnostics = "Bagikan diagnostik", copied = "Diagnostik tersalin",
    diagnostics = "Diagnostik", runDiagnostics = "Tes mesin + storage",
    lastError = "Error terakhir",
)

fun stringsFor(lang: AppLanguage): Strings = when (lang) {
    AppLanguage.EN -> EnStrings
    AppLanguage.ID -> IdStrings
}

val LocalStrings = staticCompositionLocalOf { EnStrings }

fun Strings.qualityLabel(q: Quality): String = when (q) {
    Quality.BEST -> qualityBest
    Quality.MP3 -> qualityMp3
    Quality.M4A -> qualityM4a
    else -> q.label
}

fun Strings.statusLabel(s: TaskStatus): String = when (s) {
    TaskStatus.QUEUED -> statusQueued
    TaskStatus.FETCHING -> statusFetching
    TaskStatus.DOWNLOADING -> statusDownloading
    TaskStatus.PAUSED -> statusPaused
    TaskStatus.DONE -> statusDone
    TaskStatus.FAILED -> statusFailed
    TaskStatus.CANCELLED -> statusCancelled
}

fun Strings.watermarkLabel(p: WatermarkPreference): String = when (p) {
    WatermarkPreference.WITH -> wmWith
    WatermarkPreference.WITHOUT_AUTHORIZED -> wmWithout
}

fun Strings.watermarkNote(p: WatermarkPreference): String = when (p) {
    WatermarkPreference.WITH -> wmNoteWith
    WatermarkPreference.WITHOUT_AUTHORIZED -> wmNoteWithout
}
