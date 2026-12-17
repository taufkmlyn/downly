package com.taopik.mediadownloader

import com.taopik.mediadownloader.data.Platform
import com.taopik.mediadownloader.data.Quality
import com.taopik.mediadownloader.download.DownloadArgs
import com.taopik.mediadownloader.download.DownloadAttempt
import com.taopik.mediadownloader.download.EngineException
import com.taopik.mediadownloader.download.ErrorParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownlyV24Test {
    @Test fun youtubeAttemptsChain() {
        assertEquals(
            listOf(DownloadAttempt.NORMAL, DownloadAttempt.ALT_CLIENT,
                DownloadAttempt.PROGRESSIVE),
            DownloadArgs.attemptsFor(Platform.YOUTUBE, audioOnly = false))
        assertEquals(
            listOf(DownloadAttempt.NORMAL, DownloadAttempt.ALT_CLIENT),
            DownloadArgs.attemptsFor(Platform.YOUTUBE, audioOnly = true))
    }

    @Test fun socialAttemptsChain() {
        for (p in listOf(Platform.TIKTOK, Platform.INSTAGRAM,
            Platform.FACEBOOK, Platform.X)) {
            assertEquals(
                listOf(DownloadAttempt.NORMAL, DownloadAttempt.SIMPLIFIED),
                DownloadArgs.attemptsFor(p, audioOnly = false))
        }
    }

    @Test fun selectorPrefersMp4M4a() {
        val sel = DownloadArgs.selector(
            Platform.YOUTUBE, Quality.P720, DownloadAttempt.NORMAL)
        assertTrue(sel.startsWith("bv*[ext=mp4][height<=720]+ba[ext=m4a]"))
        // v2.5.0: no bare "best" fallback (thumbnail-image bug on IG).
        assertEquals("best[ext=mp4][height<=720]/bv*[height<=720]+ba/bv*[height<=720]",
            DownloadArgs.selector(Platform.YOUTUBE, Quality.P720,
                DownloadAttempt.PROGRESSIVE))
    }

    @Test fun altClientExtractorArgs() {
        assertEquals("youtube:player_client=android_vr",
            DownloadArgs.extractorArgs(Platform.YOUTUBE, DownloadAttempt.ALT_CLIENT))
        assertEquals(null,
            DownloadArgs.extractorArgs(Platform.YOUTUBE, DownloadAttempt.NORMAL))
        assertEquals(null,
            DownloadArgs.extractorArgs(Platform.TIKTOK, DownloadAttempt.ALT_CLIENT))
    }

    @Test fun errorDetailShowsRealErrorNotGeneric() {
        val e = EngineException("",
            "[youtube] abc: Downloading webpage\n" +
                "ERROR: [youtube] abc: Sign in to confirm you're not a bot")
        val parsed = ErrorParser.parse(e)
        assertEquals(ErrorParser.Kind.LOGIN, parsed.kind)
        assertTrue(parsed.detail.contains("ERROR:"))
        assertTrue(parsed.detail.contains("not a bot"))
        assertTrue(!parsed.detail.startsWith("Download failed"))
    }

    @Test fun errorDetailKeepsTail() {
        val raw = (1..50).joinToString("\n") { "line $it" } +
            "\nERROR: HTTP Error 403: Forbidden"
        val parsed = ErrorParser.parse(raw)
        assertTrue(parsed.detail.contains("line 50"))
        assertTrue(parsed.detail.contains("403"))
    }
}
