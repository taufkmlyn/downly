package com.taopik.mediadownloader

import com.taopik.mediadownloader.data.MediaKind
import com.taopik.mediadownloader.data.Platform
import com.taopik.mediadownloader.data.Quality
import com.taopik.mediadownloader.data.UrlTools
import com.taopik.mediadownloader.data.mediaKindOf
import com.taopik.mediadownloader.download.DownloadArgs
import com.taopik.mediadownloader.download.DownloadAttempt
import com.taopik.mediadownloader.download.FetchArgs
import com.taopik.mediadownloader.download.MediaSniff
import com.taopik.mediadownloader.download.YtOption
import com.taopik.mediadownloader.download.optionTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class DownlyV251Test {

    /** Regression: bare flag+value tokens collapse in the library's
     *  Map<String,List<String>> option store (duplicate "1"), producing
     *  `--extractor-retries --no-check-formats` -> yt-dlp usage error on
     *  every TikTok fetch. Options must be flag->value pairs and the
     *  emitted token sequence must keep each value after its flag. */
    @Test fun fetchOptionTokensKeepValuesAfterFlags() {
        assertEquals(
            listOf(
                "--dump-single-json", "--no-playlist", "--no-warnings",
                "--skip-download", "--socket-timeout", "15",
                "--retries", "1", "--extractor-retries", "1",
                "--no-check-formats"),
            optionTokens(FetchArgs.options()))
        assertEquals(
            listOf(
                "--flat-playlist", "--dump-single-json", "--no-warnings",
                "--socket-timeout", "15", "--retries", "1",
                "--extractor-retries", "1", "--playlist-end", "100"),
            optionTokens(FetchArgs.batchOptions(100)))
    }

    @Test fun optionShapeValidForAllFetchAndBatch() {
        val all: List<YtOption> = FetchArgs.options() + FetchArgs.batchOptions(50)
        for ((flag, value) in all) {
            assertTrue("flag must start with -: $flag", flag.startsWith("-"))
            if (value != null) {
                assertFalse("value must not look like a flag: $flag $value",
                    value.startsWith("--"))
            }
        }
        // No duplicate flags within one request (map would merge them).
        assertEquals(FetchArgs.options().size,
            FetchArgs.options().map { it.first }.distinct().size)
        assertEquals(FetchArgs.batchOptions(50).size,
            FetchArgs.batchOptions(50).map { it.first }.distinct().size)
    }

    @Test fun xThumbnailUrlIsDirectImage() {
        val url = "https://pbs.twimg.com/amplify_video_thumb/" +
            "2133456076993597440/img/H-JfTKr7EK2X_ImG?format=webp&name=large"
        assertEquals(Platform.X, UrlTools.detectPlatform(url))
        assertTrue(UrlTools.isDirectFile(url))
        assertEquals(MediaKind.IMAGE, UrlTools.directKind(url))
        assertEquals("webp", UrlTools.directExtension(url))
        assertEquals(MediaKind.IMAGE, mediaKindOf(url))
    }

    @Test fun directDetectionMatrix() {
        assertEquals(MediaKind.VIDEO,
            UrlTools.directKind("https://video.twimg.com/ext_tw_video/1/pu/vid/720x1280/abc.mp4?tag=12"))
        assertEquals(Platform.X,
            UrlTools.detectPlatform("https://video.twimg.com/x/y.mp4"))
        assertEquals(MediaKind.IMAGE,
            UrlTools.directKind("https://scontent.cdninstagram.com/v/t51/photo.jpg?stp=dst-jpg"))
        assertEquals(Platform.INSTAGRAM,
            UrlTools.detectPlatform("https://scontent.cdninstagram.com/v/photo.jpg"))
        assertEquals(MediaKind.AUDIO,
            UrlTools.directKind("https://example.com/song.mp3"))
        assertEquals(Platform.DIRECT,
            UrlTools.detectPlatform("https://example.com/movie.mp4"))
        assertNull(UrlTools.directKind("https://www.youtube.com/watch?v=abc"))
        assertNull(UrlTools.directKind("https://vt.tiktok.com/ZSGHgjsjw/"))
        assertNull(UrlTools.directKind("https://x.com/user/status/123"))
        assertFalse(UrlTools.isDirectFile("https://www.instagram.com/reel/abc/"))
    }

    @Test fun sniffMagicBytes() {
        fun bytes(vararg b: Int) = ByteArray(b.size) { b[it].toByte() }
        assertEquals("webp", MediaSniff.sniff(
            "RIFF....WEBP".toByteArray())?.extension)
        assertEquals(MediaKind.IMAGE, MediaSniff.sniff(
            bytes(0xFF, 0xD8, 0xFF, 0xE0))?.kind)
        assertEquals("png", MediaSniff.sniff(
            bytes(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A))?.extension)
        assertEquals("mp4", MediaSniff.sniff(
            byteArrayOf(0, 0, 0, 24) + "ftypisom".toByteArray())?.extension)
        assertEquals("m4a", MediaSniff.sniff(
            byteArrayOf(0, 0, 0, 24) + "ftypM4A ".toByteArray())?.extension)
        assertEquals(MediaKind.AUDIO, MediaSniff.sniff(
            "ID3".toByteArray() + ByteArray(8))?.kind)
        assertNull(MediaSniff.sniff("not media at all".toByteArray()))
    }

    @Test fun normalizeUnknownVideoExtension() {
        val dir = Files.createTempDirectory("downly-test").toFile()
        try {
            val f = File(dir, "thumb [id].unknown_video")
            f.writeBytes("RIFF....WEBP".toByteArray() + ByteArray(32))
            val renamed = MediaSniff.normalizeExtension(f)
            assertTrue(renamed.name.endsWith(".webp"))
            assertTrue(renamed.exists())
            assertEquals(MediaKind.IMAGE, MediaSniff.kindOf(renamed))
        } finally {
            dir.deleteRecursively()
        }
    }

    /** Platform audit matrix: every platform/quality/attempt selector
     *  is sane — video selectors require a video stream, audio selectors
     *  require audio, image selector targets images. */
    @Test fun selectorMatrixAllPlatforms() {
        val platforms = listOf(Platform.YOUTUBE, Platform.TIKTOK,
            Platform.INSTAGRAM, Platform.FACEBOOK, Platform.X,
            Platform.OTHER, Platform.DIRECT)
        for (platform in platforms) {
            for (quality in listOf(Quality.BEST, Quality.P1080,
                Quality.P720, Quality.P480)) {
                for (attempt in DownloadAttempt.entries) {
                    val sel = DownloadArgs.selector(platform, quality, attempt)
                    assertTrue("$platform/$quality/$attempt: $sel",
                        sel.contains("bv"))
                    assertFalse("$platform/$quality/$attempt: $sel",
                        sel.split("/").any { it == "best" || it == "b" })
                }
            }
            for (attempt in DownloadAttempt.entries) {
                val audio = DownloadArgs.selector(platform, Quality.MP3, attempt)
                assertTrue("$platform audio/$attempt: $audio",
                    audio.contains("ba"))
                val image = DownloadArgs.selector(platform, Quality.IMAGE, attempt)
                assertTrue("$platform image/$attempt: $image",
                    image.contains("jpg") || image.contains("png"))
            }
            // Attempts always start with NORMAL and are non-empty.
            val attempts = DownloadArgs.attemptsFor(platform, false)
            assertTrue(attempts.isNotEmpty())
            assertEquals(DownloadAttempt.NORMAL, attempts.first())
        }
        // YouTube gets the alt-client + progressive fallbacks; social
        // platforms get simplified (+ WebView in the manager).
        assertEquals(3, DownloadArgs.attemptsFor(Platform.YOUTUBE, false).size)
        assertEquals("youtube:player_client=android_vr",
            DownloadArgs.extractorArgs(Platform.YOUTUBE, DownloadAttempt.ALT_CLIENT))
        assertNull(DownloadArgs.extractorArgs(Platform.TIKTOK, DownloadAttempt.NORMAL))
    }
}
