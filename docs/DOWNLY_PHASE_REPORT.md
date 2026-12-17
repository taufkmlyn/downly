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
