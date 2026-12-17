# Downly — Save Anything. Anywhere.

A native Android media downloader (Kotlin + Jetpack Compose Material 3) for
**public content you have the right to download** from YouTube, TikTok,
Instagram, Facebook, X, 1,000+ other public sites supported by yt-dlp, and
direct file links.

Package: `com.taopik.downly`. Version 2.5.1 (versionCode 10), minSdk 26,
targetSdk 37, arm64-v8a.

## Features

- **Home**: paste a link / clipboard detection / share intent (Share →
  Downly), automatic platform detection, media preview (thumbnail, title,
  uploader, duration, formats), quality choice Best/1080p/720p/480p/MP3/M4A,
  plus an intentional **Image** choice when the media offers both video and
  image (Instagram reel/post, TikTok, etc.).
- **Fast fetch**: the engine is prewarmed in the background at app start,
  info is prefetched (debounced) as soon as a valid link is detected, fetched
  info is cached (memory + disk, 6-hour TTL), YouTube extraction tries the
  `android_vr` client first to avoid PO-token/bot-check double attempts, and
  the Download screen shows a skeleton with staged status and a cancel button.
- **Batch download**: public profile/channel/playlist link → media list
  (yt-dlp flat-playlist), selectable grid, select all/none, video/image
  filter, date sorting, selected total + size estimate, batch queue.
  Login-gated or unsupported profiles show a clear message, never fake data.
- **Downloads**: Active/Queued/Done/Failed tabs, progress %, speed, ETA,
  remaining bytes, pause/resume/cancel/retry. Runs via WorkManager
  (data-sync foreground service + notification) with automatic retry on
  network loss (exponential backoff, max 3 worker attempts).
- **History / Library**: grid/list, video/image/audio filters,
  date/name/size sorting, image & video preview, open/share/delete from
  history.
- **Settings**: system/light/dark theme, reduce transparency, default
  quality, destination folder (per-type MediaStore folders or a SAF folder
  you choose), watermark preference, language (English (US) default,
  Bahasa Indonesia), yt-dlp channel & update, permission status, Logs.
- **Logs**: persistent error history with the real yt-dlp output, copy/share
  diagnostics, and engine + storage self-tests.
- **Watermark**: the "without watermark" preference only applies when an
  authorized original version is available. Downly **never removes or covers
  another creator's watermark or attribution**; if no such version exists,
  the public version is downloaded as-is and the UI says so.

## yt-dlp — latest version

- youtubedl-android 0.18.1 bundles yt-dlp **2025.11.12** (an older stable,
  verified from `yt_dlp/version.py` inside the AAR).
- Downly overrides `res/raw/ytdlp` with the official **yt-dlp nightly
  2026.12.14.235905** zipapp (yt-dlp-nightly-builds release, SHA-256
  `416289f1c642cb0705206b80efa51b9bafead2e1581182dddaeb533d9feb6361`),
  verified inside the final APK. That was the latest nightly as of
  17 Dec 2026; the latest stable then was 2026.12.12 (13 Dec 2026).
- On first launch Downly auto-updates yt-dlp to the newest build of the
  selected channel (default **Nightly**) when network allows; failure is
  silent and retried on the next launch. The update check is delayed so it
  never competes with your first fetch. Settings shows the installed
  version, Nightly/Stable channel choice, and an update button reporting
  before → after versions.

## Design

Premium iOS-inspired: solid purple `#7C3AED` primary, charcoal dark /
lavender light, frosted-blur cards (Haze blur — not Liquid Glass
refraction), rounded corners, subtle borders, soft shadows, tight
SF-inspired system typography, floating bottom navigation
Home/Downloads/History + Settings gear, smooth lightweight animations.

## Architecture

```
app/src/main/java/com/taopik/mediadownloader/   # legacy code namespace kept
  MainActivity.kt            # share/view intents, navigation, floating bottom nav
  DownlyApplication.kt       # Room, DataStore, DownloadManager, engine prewarm
  data/Models.kt             # Platform, UrlTools, ProfileTools, Quality, BatchItem, Room
  data/Preferences.kt        # DataStore: theme, quality, folder, watermark, yt-dlp channel
  download/Engine.kt         # YtDlpEngine (info/batch/download/update), InfoCache,
                             # DirectDownloader (OkHttp+Range), StoragePublisher
  download/DownloadManager.kt# WorkManager queue + DownloadWorker + notifications
  download/WebExtractor.kt   # public-page fallback for IG/TikTok/FB (WebView)
  ui/AppViewModel.kt         # fetch state, prefetch, cancel
  ui/Screens.kt              # Home, Batch, Downloads, History, Settings
  ui/DownloadScreen.kt       # dedicated download screen (preview/quality/progress)
  ui/LogsScreen.kt           # error history + diagnostics
  ui/design/Components.kt    # frosted card, backdrop, purple button, platform icons
  ui/theme/Theme.kt          # Downly color/typography tokens
app/src/main/res/raw/ytdlp   # yt-dlp nightly 2026.12.14.235905 (overrides library bundle)
```

Download flow: yt-dlp/OkHttp writes to an app-private temp folder, the
result type is verified against the requested type (an image result for a
video request is a failure and the fallback chain continues), then the file
is published via MediaStore — videos to `Movies/Downly`, images to
`Pictures/Downly`, audio to `Music/Downly`, other files to
`Download/Downly` — or to your chosen SAF folder, and history is recorded
in Room.

## License — IMPORTANT

- **youtubedl-android 0.18.1** (`io.github.junkfood02.youtubedl-android`)
  — **GPL-3.0**. yt-dlp is Unlicense, FFmpeg is LGPL/GPL depending on build,
  Python is PSF.
- Distributing a Downly APK/AAB publicly requires releasing the app source
  under GPL-3.0. Personal use is fine. This is not legal advice; read the
  GPL-3.0 text before releasing.
- Compose, Room, DataStore, WorkManager, Coil, OkHttp, Haze: Apache-2.0.
- Google Play generally prohibits YouTube downloaders; realistic paths are
  direct APK / F-Droid (with GPL source).

## Honest limitations

- Public/authorized content only. No DRM/paywall/login/private-content
  bypass, no credential or cookie harvesting.
- Some Instagram/TikTok/Facebook content requires a platform login and will
  fail with a clear message. Batch only works for public listings yt-dlp can
  read (YouTube channels/playlists are the most reliable).
- Batch size estimates are often unknown from listings; the UI shows them
  as estimates/— honestly.
- One active download at a time (yt-dlp processes are heavy); the rest queue.
- Deleting in History removes the history record, not the file itself.
- arm64 APK only, and large because it bundles Python + yt-dlp + FFmpeg
  native libraries — normal for this app class (Seal, etc.).

## Build

On a normal machine `./gradlew assembleDebug` with JDK 17+ and the Android
SDK is enough. Phase report: `docs/DOWNLY_PHASE_REPORT.md`.

## Changelog

### v2.5.1 (17 Dec 2026)
- **Fetch fixed (TikTok diagnostics)**: fetch/batch yt-dlp options are now
  flag→value pairs. Bare tokens collapsed in the library's option map
  (duplicate `"1"`), shifting `--extractor-retries` onto
  `--no-check-formats` and failing every fetch with a usage error.
- **X thumbnail downloads**: `pbs.twimg.com/...?format=webp` URLs are
  detected as direct images; unknown extensions (`.unknown_video`) are
  sniffed by magic bytes and renamed to the real type instead of
  reporting "Downloaded file not found" after a successful download.
- **Full platform audit** (see `docs/PLATFORM_AUDIT.md`): no bare `/b`
  in video selectors, batch image entries use Image quality, WebView
  fallback prefers video over `og:image`, publish mime from sniffed
  type, engine error strings in English.


### v2.5.0 (17 Dec 2026)
- **Faster fetch**: engine prewarm at app start (low priority), debounced
  prefetch when a valid link is detected in the field/clipboard, fetched-info
  cache (memory + disk, 6-hour TTL), YouTube `android_vr` client first
  (avoids a full failed default-client attempt on bot-check), minimal fetch
  args with tuned socket timeout/retries, auto-update delayed so it never
  competes with the first fetch, skeleton preview with staged status
  (Connecting… / Extracting media info…) and cancel fetch.
- **Instagram thumbnail-only fix**: video format selectors never fall back
  to bare `best` (which can be the thumbnail `.jpg` on IG/TikTok),
  `--no-write-thumbnail`, and the produced file's type is verified against
  the requested type — an image result for a video request fails into the
  fallback chain instead of publishing as success.
- **Video / Image / Audio choice**: when media offers both video and image,
  the Download screen offers Download as Video / Image / Audio; Image
  downloads the best image intentionally. Image-only media defaults to Image.
- All published docs are now in English.

### v2.4.1 (17 Dec 2026)
- MediaStore publish fix (IG diagnostics on Android 16): `RELATIVE_PATH` is
  now per type — images `Pictures/Downly`, videos `Movies/Downly`, audio
  `Music/Downly`, other files `Download/Downly`. Previously always
  `Download/Downly`, which the Images/Video/Audio collections reject
  (`IllegalArgumentException`). Chained publish fallback (Downloads
  collection → no `RELATIVE_PATH`); temp file deleted only after a
  successful publish; output picker prefers real video/audio over a
  thumbnail image.

### v2.4.0 (17 Dec 2026)
- YouTube download + generic-Details fix: selectors prefer MP4+M4A
  (previously AV1/WebM+Opus, fragile to merge into MP4),
  `--embed-thumbnail`/`--add-metadata` removed (WebP thumbnails into MP4
  often fail), YouTube fallback chain normal → `android_vr` client
  (avoids PO-token/bot-check) → progressive MP4 without merge. Audio:
  normal → `android_vr`. Social (TikTok/IG/FB/X): normal → simplified →
  WebView. Flat YouTube batch entries carrying only a video id are
  normalized; YouTube fetch-info/batch retries with `android_vr`.
- **Logs menu** (Settings → Logs): persistent error history (30 entries),
  real error details (yt-dlp stdout+stderr per attempt), copy/share
  diagnostics (app/Android/yt-dlp versions, platform, quality, URL, error
  tail), engine + storage tests, clear logs. Download-card Details now
  shows the real error with copy/share diagnostics buttons.
- Home: the "Get Started" hero block removed; paste-link is the focus.
- Back/transition animations simplified: small fade+slide, 200 ms tween
  (no heavy springs), performance first.

### v2.3.1 (17 Dec 2026)
- App icon (launcher/adaptive/monochrome/splash/header).

### v2.3.0 (17 Dec 2026)
- Storage permission bug fix (`Errno 13 Permission denied
  /storage/emulated/0/Android/data/com.taopik.downly`): download temp files
  now live in app-internal storage (`filesDir/tmp`, fallback `cacheDir/tmp`)
  — always writable, no storage permission. Finished files publish via
  MediaStore (Android 10+, no permission) or your SAF folder (persistable
  permission now actually taken). FFmpeg merge temp stays internal; pending
  MediaStore entries are cleaned on failure; legacy Android 9- files are
  shared via FileProvider `content://`, not `file://`.
- Correct Android 13–17 permissions: `POST_NOTIFICATIONS` requested with an
  explanation before the first download (declining still downloads);
  `READ_MEDIA_VIDEO`/`READ_MEDIA_IMAGES` (+
  `READ_MEDIA_VISUAL_USER_SELECTED` for Android 14+ partial access) only to
  scan the Downly library in History; `READ_EXTERNAL_STORAGE` maxSdk 32,
  `WRITE_EXTERNAL_STORAGE` maxSdk 28. No `MANAGE_EXTERNAL_STORAGE`.
  Settings shows permission status + Allow / Open app settings (EN/ID).

### v2.2.0 (17 Dec 2026)
- TikTok download fix: fallback chain yt-dlp normal → yt-dlp simplified
  (single MP4, no merge/post-processing) → WebView capture of the public
  page + direct download (TikTok/IG/FB/X). `--no-warnings`, mobile UA,
  retries/socket-timeout for social platforms.
- New error parser: yt-dlp WARNING lines (e.g. impersonation/curl_cffi
  unavailable on Android) are never shown as errors; human EN/ID messages
  (login/private/region/network/format) + expandable Details. Retry re-runs
  the whole fallback chain.

### v2.1.0 (17 Dec 2026)
- Force-close on download fixed: `foregroundServiceType="dataSync"`
  declaration for WorkManager's SystemForegroundService (required on
  Android 14+/targetSdk 34+), crash guard + `filesDir/crash.log`,
  progress sanitizing.
- Dedicated Download screen (replaces the popup): preview, quality,
  progress, completion.
- Language: English (US) default + Bahasa Indonesia (Settings, instant).
- Fluid animations across screens, bottom nav, buttons, lists, progress.

### v2.0.0 (17 Dec 2026)
- First Downly release.
