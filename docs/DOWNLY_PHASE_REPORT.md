# Downly — Laporan Fase (17 Des 2026)

Rebrand SedotMedia MVP → **Downly** "Save Anything. Anywhere."
Package baru `com.taopik.downly` (instalasi baru; data SedotMedia tidak
terbawa), versi 2.0.0 / versionCode 2, minSdk 26, targetSdk 37, arm64-v8a.
Namespace kode tetap `com.taopik.mediadownloader`.
Referensi UI: `docs/reference/downly-light.png`, `downly-dark.png`
(komposisi diikuti sebagai implementasi original; aset referensi tidak
ditempel ke aplikasi).

Aturan produk di semua fase: hanya konten publik/berhak; tanpa bypass
auth/DRM/paywall; tanpa menghapus watermark kreator lain; tanpa tombol/
progres/sukses palsu; platform tidak didukung = pesan jelas; tanpa mock data
di jalur produksi (empty state).

## Fase 1 — Design system + setup

- Rencana: token tema Downly, komponen frosted, dependensi WorkManager +
  OkHttp + Coil.
- File: `ui/theme/Theme.kt` (ungu solid `#7C3AED`, charcoal `#121016`,
  lavender `#F3F0FA`, tipografi sans rapat ala SF, skema terang/gelap),
  `ui/design/Components.kt` (FrostedCard via Haze blur 22dp — bukan Liquid
  Glass refraction; backdrop; PurpleButton animasi tekan; ikon platform
  YouTube/TikTok/Instagram/Facebook/X/Lainnya digambar kode nominatif;
  logo mark), ikon launcher + splash ungu, `Theme.Downly`.
- Dependensi: WorkManager 2.11.2, OkHttp 4.12.0, material-icons-extended;
  haze-glass dihapus (blur saja). Coil 2.7.0 sudah ada.
- Build/test: terverifikasi di build akhir fase 7.
- Batasan: ikon platform sederhana buatan kode, bukan aset merek resmi.

## Fase 2 — UI lengkap

- File: `ui/Screens.kt` (~1500 baris), `MainActivity.kt`.
- Layar: Beranda (header logo/tagline/gear, hero card "Download Video &
  Gambar", kolom tempel link, tombol Download ungu, kartu Dukungan Platform,
  pratinjau Riwayat Unduhan asli/empty state), sheet pratinjau + pilihan
  kualitas, Batch, Unduhan (tab Aktif/Antre/Selesai/Gagal), Riwayat/Library
  (grid/list), Pengaturan. Bottom nav melayang frosted
  Beranda/Unduhan/Riwayat; gear Pengaturan di atas.
- Animasi: transisi ikon nav, skala tekan tombol, sheet.
- Batasan: screenshot preview Compose tidak dibuat (tidak ada emulator di VM;
  Roborazzi/Paparazzi menambah dependensi — dilewati, verifikasi visual di
  perangkat Taopik).

## Fase 3 — Single downloader

- Mesin lama dihubungkan ke UI baru: tempel/clipboard/share & view intent,
  deteksi platform (`UrlTools`), pratinjau info (yt-dlp `--dump-single-json`),
  kualitas Terbaik/1080/720/480/MP3/M4A, file langsung via OkHttp Range-resume.
- Routing otomatis: URL profil/channel/playlist (`ProfileTools`) → mode batch.
- Batasan: konten yang mewajibkan login platform gagal dengan pesan jelas;
  fallback WebView halaman publik dipertahankan dari MVP.

## Fase 4 — Batch account downloader

- File: `YtDlpEngine.fetchBatch` (`--flat-playlist --dump-single-json
  --playlist-end 100`), layar Batch di `Screens.kt`, `BatchItem` di Models.
- Grid terpilih (thumbnail Coil, durasi, estimasi ukuran), pilih semua/batal,
  filter Semua/Video/Gambar, urut Terbaru/Terlama, total terpilih + estimasi
  ukuran, kualitas batch, antrean batch dengan `batchId`, jeda/lanjut/batal/
  coba lagi per tugas di layar Unduhan.
- Hanya listing publik yang bisa dibaca yt-dlp; login-required/tidak
  didukung → empty/error state jujur. Estimasi ukuran sering tidak tersedia
  dari listing dan ditampilkan apa adanya.

## Fase 5 — Download manager + WorkManager

- File: `download/DownloadManager.kt` ditulis ulang.
- Setiap tugas = unique work dirantai (`downly-download-chain`,
  APPEND_OR_REPLACE), constraint jaringan terhubung, backoff eksponensial
  30 dtk; `DownloadWorker` foreground service tipe data-sync + notifikasi.
  Foreground service manual lama dihapus dari manifest.
- Progres %, kecepatan, ETA (yt-dlp & file langsung), byte terunduh/total,
  sisa byte di UI. Error jaringan → QUEUED + retry worker (maks 3 percobaan);
  error login/privat/tidak tersedia → pesan ramah Bahasa Indonesia.
- Batasan: satu unduhan aktif pada satu waktu; notifikasi foreground tidak
  diperbarui live per persen (progres live ada di UI); progres keseluruhan
  batch adalah agregat per tugas di tab, bukan satu bar batch khusus.

## Fase 6 — Library + Settings

- Riwayat Room v2 (kolom `kind`, `durationSec`; package baru = instalasi
  bersih, migrasi destruktif fallback): grid/list persisten, filter
  Semua/Video/Gambar/Audio, urut tanggal/nama/ukuran, pratinjau gambar
  (Coil) & video (VideoView), buka/bagikan/hapus-dari-riwayat (file tidak
  ikut terhapus, dinyatakan di UI).
- Pengaturan: tema, kurangi transparansi, kualitas bawaan, folder
  MediaStore `Download/Downly`/SAF, preferensi watermark (dengan penjelasan
  jujur: hanya versi asli resmi; tidak pernah menghapus watermark orang),
  channel + pembaruan yt-dlp, tentang + catatan GPL.

## Fase 7 — Testing + release prep

- Unit test: 8/8 lulus (`UrlToolsTest` 4 + `DownlyLogicTest` 4: URL profil
  vs media tunggal, `mediaKindOf`, default watermark).
- Debug: `testDebugUnitTest assembleDebug` SUKSES.
  APK `~/workspace/your_files/downly-debug.apk`, 78.203.269 byte,
  SHA-256 `b134d9b79e0c2b63165010e1add73e204b5623a2b0704c16e577e05fc0e1110e`,
  package `com.taopik.downly` v2.0.0 (2), minSdk 26/target 37,
  tanda tangan debug v2 terverifikasi (apksigner).
  Izin: INTERNET, ACCESS_NETWORK_STATE, POST_NOTIFICATIONS,
  FOREGROUND_SERVICE(+DATA_SYNC), WRITE_EXTERNAL_STORAGE (maks SDK 28),
  WAKE_LOCK + RECEIVE_BOOT_COMPLETED (WorkManager).
- Release: `assembleRelease` (R8 minify + shrink resources) SUKSES,
  `app-arm64-v8a-release-unsigned.apk` 55.493.726 byte, belum ditandatangani
  (butuh keystore rilis Taopik). Catatan: task lint-vital dilewati saat build
  release di VM karena unduhan dependensi lint gagal validasi sertifikat
  lewat proxy (`-x lintVital*`); R8/package tetap jalan penuh.
- Ukuran besar didominasi Python + FFmpeg + yt-dlp native dan
  material-icons-extended; normal untuk kelas ini, bisa dipangkas nanti
  dengan ikon selektif.

## yt-dlp terbaru (permintaan Taopik 17 Des 2026)

- Upstream per 17 Des 2026: **stable terbaru 2026.12.12** (13 Des 2026);
  **nightly terbaru 2026.12.14.235905** (14 Des 2026).
- Bundel library: youtubedl-android 0.18.1 membundel yt-dlp **2025.11.12**
  (terverifikasi langsung dari `yt_dlp/version.py` di AAR) — terlalu lama.
- Downly menimpa `app/src/main/res/raw/ytdlp` dengan zipapp resmi nightly
  **2026.12.14.235905** dari yt-dlp-nightly-builds, SHA-256
  `416289f1c642cb0705206b80efa51b9bafead2e1581182dddaeb533d9feb6361`.
  Terverifikasi di dalam APK debug (`res/raw/ytdlp`) dan release
  (`res/Nc` hasil obfuscation resource): `__version__ = '2026.12.14.235905'`,
  `CHANNEL = 'nightly'`. Jadi APK **sudah membawa yt-dlp terbaru** sejak
  instalasi, tanpa menunggu unduhan.
- Runtime update tetap aktif: channel bawaan **Nightly** (terbaru), auto-update
  senyap saat pertama dibuka bila jaringan ada (gagal → dicoba lagi berikutnya),
  Pengaturan menampilkan versi terpasang + pilihan Nightly/Stable + tombol
  perbarui dengan laporan "versi sebelum → sesudah (status)".
  `UpdateChannel` library adalah sealed class STABLE/NIGHTLY/MASTER (bukan
  enum) — pemetaan eksplisit di `Engine.update`.

## Lisensi

youtubedl-android GPL-3.0 → distribusi publik APK mewajibkan source dirilis
GPL-3.0. yt-dlp Unlicense; FFmpeg LGPL/GPL; Compose/Room/DataStore/
WorkManager/Coil/OkHttp/Haze Apache-2.0. Play Store tidak realistis untuk
pengunduh YouTube; jalur APK langsung/F-Droid. Detail di README.

## Belum terverifikasi / langkah berikutnya

- Tes unduhan nyata di HP Taopik (Xiaomi Mi 11 Lite): info-fetch, unduh
  video/audio, batch channel publik, jeda/lanjut, notifikasi, tema
  terang/gelap vs referensi.
- Screenshot perangkat untuk perbandingan referensi.
- Keystore rilis bila mau distribusi; putuskan soal source GPL-3.0.
- Pangkas material-icons-extended bila ukuran APK ingin turun.

## v2.1.0 — Crash fix + fluid UI + EN/ID + Download screen (17 Des 2026)

- **Root cause force-close saat download (semua resolusi):** WorkManager
  `SystemForegroundService` tidak mendeklarasikan
  `android:foregroundServiceType` di manifest library. Worker memanggil
  `setForeground(ForegroundInfo(..., FOREGROUND_SERVICE_TYPE_DATA_SYNC))`;
  di Android 14+ dengan targetSdk 34+ (Downly targetSdk 37) sistem melempar
  `SecurityException: foregroundServiceType 0x1 is not a subset of 0x0` di
  dalam service — di luar `runCatching` pemanggil — sehingga aplikasi
  force-close setiap download dimulai, apa pun kualitasnya. Fetch info
  (popup kualitas) tidak lewat FGS, makanya tahap itu normal.
  **Fix:** deklarasi override service di AndroidManifest dengan
  `android:foregroundServiceType="dataSync"`; terverifikasi di merged
  manifest hasil build.
- Hardening tambahan: `executeTask`/worker/ViewModel menangkap `Throwable`
  (bukan hanya `Exception`, error native = `Error`), `CrashLog` menulis
  stack trace ke `filesDir/crash.log` + handler uncaught, notifikasi
  dibungkus runCatching (POST_NOTIFICATIONS ditolak tidak crash), ikon
  notifikasi stat_sys_download, progress NaN/Infinity disanitasi,
  fallback filesDir bila external files null.
- Animasi fluid: transisi antar layar slide+fade spring (forward/back),
  indikator bottom nav animasi (background alpha, ikon scale spring, tint,
  bar width), press-scale tombol, EnterAnim staggered kartu/list,
  progress bar animasi spring, AnimatedContent fase download, chip
  kualitas scale saat dipilih.
- Bahasa: English (US) **default** + Bahasa Indonesia di Pengaturan,
  tersimpan DataStore, ganti instan tanpa restart (in-app Strings +
  CompositionLocal), semua string UI dua bahasa.
- Alur download baru: tempel link -> tap Download -> **layar Download
  khusus** (bukan popup/bottom sheet): pratinjau, platform, judul, pilihan
  kualitas/format, tombol download besar, lalu progres (%, speed, ETA,
  pause/cancel) dan state selesai (Open/Share) di layar yang sama.
- Versi 2.1.0 (code 3). Unit test 13/13 (4+4 lama + 5 baru v2.1).
  APK debug arm64 78.275.769 byte, SHA-256
  `98265ad15c3edf42e237c0bea03242246645fa5bfadeebaa4272fa857dd90ec9`,
  signature v2 valid, izin sama seperti v2.0.0.
- Belum terverifikasi: tes download nyata di HP Taopik (konfirmasi FC hilang).

## v2.2.0 — Fix unduhan TikTok (17 Des 2026)

- Gejala (screenshot Taopik): TikTok 720p Failed, teks error adalah
  `WARNING: [TikTok] The extractor is attempting impersonation…`.
- Diagnosis: (1) download yt-dlp tidak memakai `--no-warnings` dan
  `friendlyError()` menampilkan 240 karakter pertama exception (stderr),
  jadi WARNING non-fatal menutupi error asli; (2) fallback WebView hanya
  ada di fetch-info, tidak di jalur download; (3) merge-output-format +
  embed-thumbnail/add-metadata rawan gagal untuk format TikTok/IG/FB.
  curl_cffi/impersonation memang tidak tersedia di Android (known broken).
- Validasi VM (info/simulate saja, tanpa unduh konten): zipapp yt-dlp
  2026.12.14.235905 `--dump-single-json` video TikTok publik sukses;
  `--simulate -f "bv*[height<=720]+ba/b[height<=720]/b"` dan
  `best[ext=mp4]/best` sama-sama memilih format mp4, WARNING impersonation
  muncul tapi non-fatal.
- Fix: `ErrorParser` (buang WARNING, ambil baris ERROR, klasifikasi
  login/privat/wilayah/unsupported/jaringan/format/not-found, pesan
  manusia EN/ID, detail expandable di Downloads + Download screen);
  rantai fallback di `DownloadManager.downloadWithFallbacks`:
  yt-dlp normal (`--no-warnings`, mobile UA, retries, selector sosial
  `...+/best[ext=mp4]/best`, tanpa merge/embed untuk sosial) →
  yt-dlp sederhana `best[ext=mp4]/best` → WebView capture + direct
  download dengan Referer (TikTok/IG/FB/X, video saja). Pause/cancel
  menghentikan rantai. Retry = reschedule = rantai penuh lagi.
- Tes: 17/17 unit test lulus (4 baru ErrorParserTest). APK v2.2.0 (4)
  78.288.973 byte, SHA-256
  `818636a2f729c90ad23de3d2e68dc662d85d92aca7331fe30f168718d0ff3e89`,
  signature v2 valid, minSdk 26/target 37.
- Belum terverifikasi: unduhan TikTok nyata di HP Taopik (jaringan/IP
  perangkat bisa memicu login/rate-limit TikTok; bila gagal, pesan kini
  manusiawi + Detail menunjukkan error asli).

## v2.3.0 — Fix permission storage + runtime permission Android 13–17 (17 Des 2026)

- Bug: unduhan YouTube gagal `ERROR: Unable to create directory:
  [Errno 13] Permission denied:
  '/storage/emulated/0/Android/data/com.taopik.downly'` — temp dir lama
  memakai `getExternalFilesDir(null)` yang ditolak sebagian MIUI/Android.
- Fix: temp unduhan (yt-dlp, direct, WebView fallback, ffmpeg merge via
  `--paths temp:`) di `filesDir/tmp/<taskId>` (fallback `cacheDir/tmp`),
  dibersihkan setelah publish. Publish tetap MediaStore
  `Download/Downly` (Android 10+, tanpa izin storage) atau SAF;
  `takePersistableUriPermission` kini diambil saat memilih folder;
  entri MediaStore `IS_PENDING` dihapus bila penulisan gagal; publish
  legacy Android 9- memakai FileProvider `content://`.
  `requestLegacyExternalStorage` dihapus; `file_paths.xml` tanpa
  external-files-path.
- Permission: `POST_NOTIFICATIONS` (33+) dengan dialog rationale EN/ID
  sebelum unduhan pertama (single + batch), penolakan tidak memblokir;
  tidak lagi diminta buta saat launch. `READ_MEDIA_VIDEO` +
  `READ_MEDIA_IMAGES` (33+) dan `READ_MEDIA_VISUAL_USER_SELECTED` (34+,
  akses sebagian) hanya untuk scan library `Download/Downly` di Riwayat
  (jumlah file ditampilkan; ditolak → pesan + tombol Izinkan).
  `READ_EXTERNAL_STORAGE` maxSdk 32, `WRITE_EXTERNAL_STORAGE` maxSdk 28
  (diminta sebelum unduhan di Android 9-). Tanpa
  `MANAGE_EXTERNAL_STORAGE`. Kartu status izin di Pengaturan (Notifikasi,
  Foto & video: Diizinkan/Akses sebagian/Belum diizinkan) + Izinkan +
  Buka pengaturan aplikasi; status refresh saat resume.
- Terverifikasi: merged manifest memuat semua permission di atas dengan
  maxSdk benar; unit test 22/22 (5 baru PermissionsTest: pemetaan
  permission per SDK 26–37 + pemilihan temp dir); APK debug v2.3.0 (5)
  78.358.752 byte, SHA-256
  `5963922e26e76de015d69a340b25ab9717f49d2edd05e06a356736014cbe8f7b`,
  signature v2 valid, minSdk 26/target 37, di
  `~/workspace/your_files/downly-debug.apk`.
- Belum terverifikasi: unduhan nyata di HP Taopik setelah fix ini.

## v2.3.1 — Ikon aplikasi Downly (17 Des 2026)
- Ikon dari art Taopik (`docs/reference/downly-icon.png`): launcher semua densitas
  (mdpi–xxxhdpi) + round, adaptive icon (background ungu blur, foreground art
  utuh di safe zone, monochrome siluet D), splash icon, logo header in-app.
  Generator: `tools/generate_icon.py`. GitHub push ditahan atas permintaan Taopik.

## v2.4.0 — YouTube fix + menu Log + audit (17 Des 2026)
- Audit jalur unduhan YT/TikTok/IG/FB/X/audio/batch/direct. Temuan laten:
  selector default memilih AV1/WebM+Opus lalu merge ke MP4 (rapuh);
  embed-thumbnail WebP→MP4 rapuh; Detail hanya generik karena pesan
  exception kosong; entri batch YT bisa hanya video-id; file hasil bisa
  salah pilih file temp/thumbnail.
- Fix: selector MP4+M4A-first, tanpa embed/metadata, rantai attempt
  per platform (YT normal→android_vr→progresif; audio normal→android_vr;
  sosial normal→sederhana→WebView; lain normal→sederhana), capture
  stdout+stderr tail per attempt (EngineException), Detail = ERROR asli
  + tail, diagnostik copy/share, menu Log persisten + tes mesin/storage,
  normalisasi URL batch YT, filter file hasil hanya media.
- Validasi VM: yt-dlp nightly simulate video publik — default 398+251
  webm 720p, selector baru 395+140 mp4, android_vr format 18 mp4
  progresif; client ios/web_safari/tv/android/mweb: format tidak
  tersedia; bot-check ("Sign in to confirm you're not a bot") muncul
  intermiten di IP VM. ffmpeg merge file kecil H.264+AAC → MP4 valid
  (ffprobe h264+aac). libqjs.so (QuickJS) ada di APK untuk nsig.
- Home hero Get Started dihapus; transisi/back 200ms fade+slide tween.
- Risiko phone-only: bot-check/PO-token YouTube per IP/akun, login-gate
  IG/TikTok/FB, performa blur di Mi 11 Lite, unduhan nyata semua platform.
  Bila gagal lagi, menu Log menyimpan error aslinya untuk dikirim.
