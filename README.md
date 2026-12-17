# Downly — Save Anything. Anywhere.

Aplikasi pengunduh media Android native (Kotlin + Jetpack Compose Material 3)
untuk konten **publik / yang kamu berhak unduh** dari YouTube, TikTok,
Instagram, Facebook, X, 1000+ situs publik lain yang didukung yt-dlp, dan
tautan file langsung.

Package: `com.taopik.downly` (berbeda dari SedotMedia MVP
`com.taopik.mediadownloader` — memasang Downly adalah instalasi baru, data
SedotMedia tidak terbawa). Versi 2.0.0 (versionCode 2), minSdk 26, targetSdk 37,
arm64-v8a.

## Fitur

- **Beranda**: tempel tautan / deteksi clipboard / share intent (Bagikan →
  Downly), deteksi platform otomatis, pratinjau media (thumbnail, judul,
  pengunggah, durasi, format), pilihan kualitas Terbaik/1080p/720p/480p/
  MP3/M4A.
- **Unduh batch**: tautan profil/channel/playlist publik → daftar media
  (yt-dlp flat-playlist), grid pilihan, pilih semua/batal, filter
  video/gambar, urut tanggal, total terpilih + estimasi ukuran, antrean batch.
  Profil yang butuh login / tidak didukung menampilkan pesan jelas, bukan
  data palsu.
- **Unduhan**: tab Aktif/Antre/Selesai/Gagal, progres %, kecepatan, ETA, sisa
  byte, jeda/lanjut/batal/coba lagi. Berjalan sebagai WorkManager
  (foreground service data-sync + notifikasi), retry otomatis saat jaringan
  putus (backoff eksponensial, maks 3 percobaan worker).
- **Riwayat / Library**: grid/list, filter video/gambar/audio, urut
  tanggal/nama/ukuran, pratinjau gambar & video, buka/bagikan/hapus dari
  riwayat.
- **Pengaturan**: tema sistem/terang/gelap, kurangi transparansi, kualitas
  bawaan, folder tujuan (MediaStore `Download/Downly` atau SAF pilihan),
  preferensi watermark, channel & pembaruan yt-dlp.
- **Watermark**: preferensi "tanpa watermark" hanya berlaku bila versi asli
  resmi tersedia untuk diunduh. Downly **tidak pernah menghapus/menutupi
  watermark atau atribusi kreator lain**; bila versi tanpa watermark tidak
  tersedia, versi publik diunduh apa adanya dan itu dinyatakan di UI.

## yt-dlp — versi terbaru

- youtubedl-android 0.18.1 membundel yt-dlp **2025.11.12** (stable lama,
  terverifikasi dari `yt_dlp/version.py` di dalam AAR).
- Downly menimpa `res/raw/ytdlp` dengan zipapp resmi **yt-dlp nightly
  2026.12.14.235905** (rilis yt-dlp-nightly-builds, SHA-256
  `416289f1c642cb0705206b80efa51b9bafead2e1581182dddaeb533d9feb6361`),
  terverifikasi di dalam APK final. Itu nightly terbaru per 17 Des 2026;
  stable terbaru saat itu 2026.12.12 (13 Des 2026).
- Saat pertama dibuka, Downly otomatis memperbarui yt-dlp ke build terbaru
  channel terpilih (bawaan **Nightly**) bila jaringan tersedia; gagal diam-diam
  dan dicoba lagi di pembukaan berikutnya. Pengaturan menampilkan versi
  terpasang, pilihan channel Nightly/Stable, dan tombol perbarui dengan
  laporan versi sebelum → sesudah.

## Desain

Premium iOS-inspired sesuai referensi: ungu solid `#7C3AED` sebagai warna
utama, dark charcoal / light lavender, kartu frosted blur (Haze blur — bukan
Liquid Glass refraction), sudut membulat, border tipis, bayangan lembut,
tipografi sans sistem rapat ala SF, bottom nav melayang
Beranda/Unduhan/Riwayat + gear Pengaturan, animasi halus.

## Arsitektur

```
app/src/main/java/com/taopik/mediadownloader/   # namespace kode lama dipertahankan
  MainActivity.kt            # share/view intent, navigasi, floating bottom nav
  DownlyApplication.kt       # Room, DataStore, DownloadManager, auto-update yt-dlp
  data/Models.kt             # Platform, UrlTools, ProfileTools, Quality, BatchItem, Room
  data/Preferences.kt        # DataStore: tema, kualitas, folder, watermark, channel yt-dlp
  download/Engine.kt         # YtDlpEngine (info/batch/unduh/update), DirectDownloader (OkHttp+Range), StoragePublisher
  download/DownloadManager.kt# antrean WorkManager + DownloadWorker + notifikasi
  download/WebExtractor.kt   # fallback halaman publik IG/TikTok/FB (WebView)
  ui/AppViewModel.kt
  ui/Screens.kt              # Beranda, Batch, Unduhan, Riwayat, Pengaturan, preview sheet
  ui/design/Components.kt    # frosted card, backdrop, tombol ungu, ikon platform
  ui/theme/Theme.kt          # token warna/tipografi Downly
app/src/main/res/raw/ytdlp   # yt-dlp nightly 2026.12.14.235905 (menimpa bundel library)
```

Alur unduhan: yt-dlp/OkHttp menulis ke folder sementara aplikasi, lalu file
dipublikasikan ke MediaStore `Download/Downly` (atau folder SAF pilihan) dan
riwayat dicatat di Room.

## Lisensi — PENTING

- **youtubedl-android 0.18.1** (`io.github.junkfood02.youtubedl-android`)
  — **GPL-3.0**. yt-dlp Unlicense, FFmpeg LGPL/GPL tergantung build, Python PSF.
- Mendistribusikan APK/AAB Downly ke publik mewajibkan source code aplikasi
  dirilis di bawah GPL-3.0. Pemakaian pribadi tidak masalah. Bukan nasihat
  hukum; cek teks GPL-3.0 sebelum rilis.
- Compose, Room, DataStore, WorkManager, Coil, OkHttp, Haze: Apache-2.0.
- Google Play umumnya melarang pengunduh YouTube; jalur realistis APK
  langsung / F-Droid (dengan source GPL).

## Batasan jujur

- Hanya konten publik/berhak. Tidak ada bypass DRM/paywall/login/konten
  privat, tidak ada pengambilan kredensial/cookies.
- Sebagian konten Instagram/TikTok/Facebook mewajibkan login platform;
  akan gagal dengan pesan jelas. Batch hanya bekerja untuk listing publik
  yang bisa dibaca yt-dlp (channel/playlist YouTube paling andal).
- Estimasi ukuran batch sering tidak diketahui dari listing; UI menampilkannya
  sebagai estimasi/— apa adanya.
- Satu unduhan aktif pada satu waktu (proses yt-dlp berat); sisanya antre.
- Hapus di Riwayat menghapus catatan riwayat, bukan file di Download/Downly.
- APK arm64 saja, ukuran besar karena Python + yt-dlp + FFmpeg native —
  normal untuk kelas aplikasi ini (Seal dll).

## Build

Di VM Muse, build butuh forwarder CONNECT lokal (proxy egress VM):

```bash
python3 ~/workspace/dito-runner-android/tools/connect_forwarder.py &
cd ~/workspace/media-downloader
export JAVA_HOME=$HOME/workspace/tools/temurin-jdk21
export ANDROID_HOME=$HOME/workspace/tools/android-sdk
export ANDROID_SDK_ROOT=$ANDROID_HOME
export ANDROID_USER_HOME=$HOME/workspace/tools/android-user-home
export GRADLE_USER_HOME=$HOME/workspace/tools/gradle-home-native
export JAVA_TOOL_OPTIONS=-Djava.net.preferIPv4Stack=true
unset http_proxy https_proxy HTTP_PROXY HTTPS_PROXY all_proxy ALL_PROXY
~/workspace/tools/gradle-9.8.2/bin/gradle testDebugUnitTest assembleDebug
# APK: app/build/outputs/apk/debug/app-arm64-v8a-debug.apk
```

Di mesin normal cukup `./gradlew assembleDebug` dengan JDK 17+ dan Android SDK.
Laporan fase: `docs/DOWNLY_PHASE_REPORT.md`.

## Changelog

### v2.4.1 (17 Des 2026)
- Fix publish MediaStore (diagnostik IG Android 16): RELATIVE_PATH kini
  per tipe — gambar Pictures/Downly, video Movies/Downly, audio
  Music/Downly, file lain Download/Downly. Sebelumnya selalu
  Download/Downly yang ditolak koleksi Images/Video/Audio
  (IllegalArgumentException). Fallback berantai (koleksi Downloads →
  tanpa RELATIVE_PATH), file temp hanya dihapus setelah publish sukses.
  File hasil dipilih mengutamakan video/audio di atas thumbnail gambar.

### v2.4.0 (17 Des 2026)
- Fix unduhan YouTube gagal + Detail generik: selector kini mengutamakan
  MP4+M4A (sebelumnya AV1/WebM+Opus yang rapuh di-merge ke MP4),
  `--embed-thumbnail`/`--add-metadata` dihapus (thumbnail WebP ke MP4
  sering gagal), rantai fallback YouTube: normal → client `android_vr`
  (menghindari PO-token/bot-check) → format progresif MP4 tanpa merge.
  Audio: normal → `android_vr`. Sosial (TikTok/IG/FB/X): normal →
  sederhana → WebView. Batch YouTube: URL entri flat yang hanya berisi
  video-id dinormalisasi; fetch-info/batch YouTube retry `android_vr`.
- **Menu Log** (Pengaturan → Log): riwayat error persisten (30 entri),
  detail error asli (stdout+stderr yt-dlp per attempt), copy/share
  diagnostik (versi app/Android/yt-dlp, platform, kualitas, URL, error
  tail), tes mesin + storage, bersihkan log. Detail di kartu unduhan
  kini menampilkan error asli + tombol salin/bagikan diagnostik.
- Home: blok hero "Get Started" dihapus, tempel-link jadi fokus utama.
- Animasi back/transisi disederhanakan: fade+slide kecil 200ms tween
  (tanpa spring berat), prioritas performa.

### v2.3.0 (17 Des 2026)
- Fix bug permission storage (`Errno 13 Permission denied
  /storage/emulated/0/Android/data/com.taopik.downly`): file sementara
  unduhan kini di storage internal aplikasi (`filesDir/tmp`, fallback
  `cacheDir/tmp`) — selalu bisa ditulis, tanpa izin storage. Hasil akhir
  diterbitkan via MediaStore `Download/Downly` (Android 10+, tanpa izin)
  atau folder SAF pilihan pengguna (izin persist kini benar-benar
  diambil). Temp ffmpeg/merge ikut di folder internal; entri MediaStore
  pending dibersihkan bila gagal; file legacy Android 9- dibagikan via
  FileProvider `content://`, bukan `file://`.
- Permission Android 13–17 yang benar: `POST_NOTIFICATIONS` diminta
  dengan penjelasan sebelum unduhan pertama (ditolak pun unduhan jalan);
  `READ_MEDIA_VIDEO`/`READ_MEDIA_IMAGES` (+
  `READ_MEDIA_VISUAL_USER_SELECTED` untuk akses sebagian Android 14+)
  hanya untuk memindai library `Download/Downly` di Riwayat;
  `READ_EXTERNAL_STORAGE` maks SDK 32, `WRITE_EXTERNAL_STORAGE` maks
  SDK 28. Tanpa `MANAGE_EXTERNAL_STORAGE`. Pengaturan menampilkan status
  izin + tombol Izinkan / Buka pengaturan aplikasi (EN/ID).

### v2.2.0 (17 Des 2026)
- Fix unduhan TikTok gagal: rantai fallback yt-dlp normal → yt-dlp
  sederhana (MP4 tunggal, tanpa merge/post-processing) → WebView capture
  halaman publik + unduh langsung (TikTok/IG/FB/X). `--no-warnings`,
  mobile UA, retries/socket-timeout untuk platform sosial.
- Parser error baru: baris WARNING yt-dlp (mis. impersonation/curl_cffi
  tidak tersedia di Android) tidak pernah ditampilkan sebagai error;
  pesan manusia EN/ID (login/privat/wilayah/jaringan/format) + Detail
  yang bisa dibuka. Retry menjalankan ulang seluruh rantai fallback.

### v2.1.0 (17 Des 2026)
- Fix force-close saat download: deklarasi `foregroundServiceType="dataSync"`
  untuk WorkManager SystemForegroundService (wajib Android 14+/targetSdk 34+),
  crash guard + log `filesDir/crash.log`, sanitasi progress.
- Layar Download khusus (ganti popup): pratinjau, kualitas, progres, selesai.
- Bahasa English (US) default + Bahasa Indonesia (Pengaturan, instan).
- Animasi fluid antar layar, bottom nav, tombol, list, progress.

### v2.0.0 (17 Des 2026)
- Rilis pertama Downly.
