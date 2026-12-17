package com.taopik.mediadownloader

import com.taopik.mediadownloader.data.Platform
import com.taopik.mediadownloader.data.Quality
import com.taopik.mediadownloader.download.DownloadArgs
import com.taopik.mediadownloader.download.DownloadAttempt
import com.taopik.mediadownloader.download.FetchArgs
import com.taopik.mediadownloader.download.InfoCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownlyV25Test {
    @Test fun youtubeFetchUsesAndroidVrFirst() {
        assertEquals(
            listOf("youtube:player_client=android_vr", null),
            FetchArgs.clientsFor(Platform.YOUTUBE))
        assertEquals(listOf(null), FetchArgs.clientsFor(Platform.INSTAGRAM))
    }

    @Test fun fetchOptionsMinimalAndTimed() {
        val flags = FetchArgs.options().map { it.first }
        assertTrue("--dump-single-json" in flags)
        assertTrue("--skip-download" in flags)
        assertTrue("--no-playlist" in flags)
        assertFalse("--no-check-certificates" in flags)
        assertFalse(flags.any { it.contains("write-thumbnail") })
    }

    @Test fun infoCacheTtlAndKey() {
        assertTrue(InfoCache.fresh(1_000, 1_000 + InfoCache.TTL_MS - 1))
        assertFalse(InfoCache.fresh(1_000, 1_000 + InfoCache.TTL_MS))
        assertEquals(InfoCache.key("https://youtu.be/x"), InfoCache.key("https://youtu.be/x"))
        assertFalse(InfoCache.key("https://youtu.be/x") == InfoCache.key("https://youtu.be/y"))
    }

    @Test fun videoSelectorNeverBareBest() {
        // Bare "best" on IG/TikTok can be the thumbnail jpg (image-only bug).
        for (platform in listOf(Platform.INSTAGRAM, Platform.TIKTOK,
            Platform.FACEBOOK, Platform.X, Platform.YOUTUBE)) {
            for (attempt in DownloadAttempt.entries) {
                val sel = DownloadArgs.selector(platform, Quality.P720, attempt)
                assertFalse("$platform/$attempt: $sel",
                    sel.split("/").any { it == "best" })
                assertTrue("$platform/$attempt: $sel", sel.contains("bv"))
            }
        }
    }

    @Test fun imageQualityIntentional() {
        assertTrue(Quality.IMAGE.imageOnly)
        assertEquals(
            listOf(DownloadAttempt.NORMAL, DownloadAttempt.SIMPLIFIED),
            DownloadArgs.attemptsFor(Platform.INSTAGRAM, false, imageOnly = true))
        assertTrue(DownloadArgs.selector(
            Platform.INSTAGRAM, Quality.IMAGE, DownloadAttempt.NORMAL)
            .contains("jpg"))
    }
}
