# Platform Audit Matrix

Standing rule (Taopik, 17 Dec 2026): every fix round audits **all**
platforms, not only the reported one. This matrix is the checklist:
fetch args, format selectors, output picker, type verification, publish
path, error messages — per platform. VM validation is info/simulate
only (no media downloaded); phone confirmation remains Taopik's.

Last full audit: v2.5.1 (17 Dec 2026), yt-dlp nightly 2026.12.14.235905.

## Shared pipeline (all platforms)

| Stage | Mechanism | Audited |
|---|---|---|
| Fetch args | `FetchArgs.options()` flag→value pairs via `addOption(flag, value)` | Token sequence unit-tested; bare tokens collapse in the library's `Map<String,List<String>>` option store (v2.5.0 TikTok bug) |
| Batch args | `FetchArgs.batchOptions(limit)` pairs, `--flat-playlist` | Same token test; VM flat-playlist on a public channel returned entries JSON |
| Download args | `addOption(flag, value)` everywhere; single-arg calls are flags only (`-x`, `--no-playlist`, …) | Grep-audited; no duplicate option keys per request |
| Output picker | Newest real media, priority by requested kind, `.part`/`.temp.` excluded, unknown extensions accepted via magic-byte sniff | `.unknown_video` → sniffed/renamed (`.webp` etc.) |
| Type verification | Sniffed kind vs requested kind; mismatch = failure → fallback chain. Direct-media URLs publish what they actually are | IG thumbnail-only guard preserved |
| Publish | MediaStore per type: video `Movies/Downly`, image `Pictures/Downly`, audio `Music/Downly`, other `Download/Downly`; SAF folder optional; temp deleted only after publish | Mime from sniffed extension first |
| Errors | `ErrorParser` strips WARNINGs, human EN/ID headline, real ERROR + tail in Details/Logs | Engine detail strings English; headline localized |

## Per platform

| Platform | Fetch | Selector / attempts | Fallback | VM simulate (17 Dec 2026) | Known limits |
|---|---|---|---|---|---|
| YouTube | `android_vr` client first, default second | MP4+M4A-first, height caps, no bare `best`/`b`; NORMAL → ALT_CLIENT → PROGRESSIVE | Progressive MP4, no merge | Public Shorts URL: format 18 MP4 selected | Bot-check/PO-token depends on IP/account |
| TikTok | Default client, mobile UA on download | `bv*` required; NORMAL → SIMPLIFIED | WebView capture (video preferred over og:image) | Short link reached extractor (video unavailable status from platform, args parse clean) | Impersonation (curl_cffi) unavailable on Android; login/region gates possible |
| Instagram | Default client | `bv*` required (thumbnail jpg can never win); Video/Image/Audio choice | WebView capture | Public reel extracted, MP4 DASH formats | Login gate for some content |
| Facebook | Default client, `fbcdn.net` = FB | Social selector, NORMAL → SIMPLIFIED | WebView capture | Not simulated (no public test URL at hand) | Login gate common |
| X / Twitter | Default client; `pbs.twimg.com` = X image, `video.twimg.com` = X video | Social selector; direct CDN URLs download directly | WebView capture, og:image only after video grace period | Thumbnail URL confirmed `unknown_video` via generic — now direct image path | Thumbnail-only captures publish as image |
| Direct file | No extraction; kind from path ext, `?format=` query, or known CDN host | Direct HTTP download, Range resume | Sniff + rename on completion | Unit-tested detection matrix | Server may lie about type; sniff wins |
| Audio (MP3/M4A) | Same fetch | `ba`-based selectors, `-x` extract | YouTube ALT_CLIENT | Selector matrix unit-tested | Transcode via bundled ffmpeg |
| Batch | Flat-playlist pairs, limit 100 | Per-item quality; image entries forced to IMAGE quality | Clear unsupported/login message | Public channel flat JSON OK | Private/login profiles unsupported by design |

## Latent bugs fixed in this audit (v2.5.1)

1. Fetch/batch options were bare tokens; duplicate `"1"` values collapsed
   in the library option map, shifting `--extractor-retries` onto
   `--no-check-formats` (yt-dlp usage error on every fetch/batch).
2. X thumbnail URLs (`?format=webp`, no path extension) went to yt-dlp
   generic, saved as `.unknown_video`, picker rejected it:
   "Downloaded file not found" after a successful download.
3. Video quality selectors ended in bare `/b`, which can select
   thumbnail image formats on social platforms.
4. Batch image entries were verified as video and would always fail.
5. WebView fallback accepted `og:image` immediately, beating a slow
   `<video>` element.
6. Publish mime trusted the filename extension; now sniffed type wins.
7. Remaining Indonesian engine error strings translated to English
   (user-facing headline stays EN/ID via ErrorParser).
