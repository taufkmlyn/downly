# Downly — Phase Report

All published documentation is in English (since v2.5.0).

## Summary

Downly is a native Android media downloader (Kotlin, Jetpack Compose
Material 3, MVVM, Room, WorkManager, OkHttp, Coil, DataStore) for public /
authorized content, powered by yt-dlp via youtubedl-android (GPL-3.0) with
the latest yt-dlp nightly bundled and in-app updates. UI: premium
iOS-inspired, solid purple, frosted blur, dark/light, floating bottom
navigation. English (US) is the default language; Bahasa Indonesia is
available in Settings.

## Phases

1. **Project setup & design system** — theme tokens, reusable frosted
   components, WorkManager/OkHttp/Coil wired.
2. **Complete UI** — Home, Downloads (Active/Queued/Done/Failed), History /
   Library (grid/list), Settings, preview + quality picker, batch grid.
3. **Single downloader** — paste/clipboard/share intent, platform detection,
   preview, quality/format choice, dedicated Download screen.
4. **Batch account downloader** — public profile/channel/playlist listing,
   selectable grid, select all/none, video/image filter, date sort, size
   estimate, batch queue with pause/resume/cancel/retry; unsupported or
   login-gated pages show a clear state.
5. **Download manager & background processing** — WorkManager queue,
   foreground service, progress/speed/ETA, network retry with backoff.
6. **Media library & settings** — grid/list, filters, sort, preview,
   share/delete/open, honest watermark preference, folder/quality/theme/
   language settings, yt-dlp update, permission status, Logs.
7. **Testing & release preparation** — unit tests, debug + minified release
   builds, APK verification, GPL licensing notes.

## Field-fix history (device testing, 17 Dec 2026)

- v2.1.0: force-close on every download — WorkManager's
  `SystemForegroundService` lacked `foregroundServiceType="dataSync"`
  (required Android 14+). Fixed + crash guard/log, dedicated Download
  screen, EN default + ID, fluid animations.
- v2.2.0: TikTok failures — fallback chain yt-dlp → simplified MP4 →
  WebView capture; WARNING lines no longer shown as errors; human EN/ID
  error messages with Details.
- v2.3.0: storage `Errno 13` — temp files moved to app-internal storage,
  MediaStore/SAF publish, correct Android 13–17 runtime permissions.
- v2.3.1: app icon (launcher/adaptive/monochrome/splash/header).
- v2.4.0: YouTube failures — MP4+M4A-first selectors, no
  embed-thumbnail/metadata post-processing, `android_vr` fallback chain;
  Logs menu with real error capture and copy/share diagnostics; Get Started
  hero removed; simpler 200 ms transitions.
- v2.4.1: MediaStore publish per MIME type (Movies/Pictures/Music/Download
  • Downly) after Android 16 rejected `Download/Downly` for the
  Images/Video collections; publish fallback chain; output picker prefers
  real media over thumbnail sidecars.
- v2.5.0: fetch speed (engine prewarm, debounced prefetch, info cache
  memory+disk 6 h TTL, YouTube `android_vr` first, minimal fetch args,
  delayed auto-update, skeleton + staged status + cancel fetch);
  Instagram thumbnail-only fix (video selectors never bare `best`,
  `--no-write-thumbnail`, produced-type verification with fallback);
  Video/Image/Audio choice when both exist; docs in English.

## Fetch timing measurements (VM, 17 Dec 2026)

yt-dlp nightly 2026.12.14.235905, public YouTube video, info extraction
only: default client `--dump-single-json` 10.3 s / 5.9 s (656 KB JSON);
`android_vr` dump-json 5.0 s / 5.7 s (548 KB); print-fields approx. 5 s.
Instagram reel dump-json 6.3 s, print-fields 6.2 s. Conclusion: extraction
(network + platform) dominates; JSON size is not the bottleneck. The
effective wins are avoiding a failed first attempt (bot-check), caching,
prefetching while the user is still on Home, and prewarming the engine.
Phone timings will differ (network, SoC, platform rate limits).

## Honest limitations

- Public/authorized content only; no DRM/paywall/login/private bypass, no
  credential/cookie harvesting. Some IG/TikTok/Facebook content requires a
  platform login and fails with a clear message.
- YouTube bot-check/PO-token behavior depends on IP/account; the
  `android_vr` fallback mitigates but cannot guarantee.
- One active download at a time; arm64 only; large APK (Python + yt-dlp +
  FFmpeg). Play Store is unrealistic for YouTube downloaders; direct APK /
  F-Droid with GPL-3.0 source is the path.
- Real-device confirmation is still needed after each field fix; the Logs
  menu now captures the real error for diagnosis.
