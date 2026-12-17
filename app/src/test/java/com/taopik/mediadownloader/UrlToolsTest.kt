package com.taopik.mediadownloader

import com.taopik.mediadownloader.data.Platform
import com.taopik.mediadownloader.data.UrlTools
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrlToolsTest {
    @Test fun youtube() {
        assertEquals(Platform.YOUTUBE, UrlTools.detectPlatform("https://www.youtube.com/watch?v=abc"))
        assertEquals(Platform.YOUTUBE, UrlTools.detectPlatform("https://youtu.be/abc"))
        assertEquals(Platform.YOUTUBE, UrlTools.detectPlatform("https://youtube.com/shorts/xyz"))
    }
    @Test fun social() {
        assertEquals(Platform.TIKTOK, UrlTools.detectPlatform("https://vt.tiktok.com/ZS123/"))
        assertEquals(Platform.INSTAGRAM, UrlTools.detectPlatform("https://www.instagram.com/reel/abc/"))
        assertEquals(Platform.FACEBOOK, UrlTools.detectPlatform("https://fb.watch/abc/"))
        assertEquals(Platform.X, UrlTools.detectPlatform("https://x.com/user/status/1"))
    }
    @Test fun directAndOther() {
        assertEquals(Platform.DIRECT, UrlTools.detectPlatform("https://cdn.example.com/a/b.mp4?x=1"))
        assertEquals(Platform.DIRECT, UrlTools.detectPlatform("https://example.com/song.mp3"))
        assertEquals(Platform.OTHER, UrlTools.detectPlatform("https://example.com/page"))
    }
    @Test fun extract() {
        assertEquals("https://youtu.be/abc",
            UrlTools.extractUrl("cek ini https://youtu.be/abc keren"))
        assertNull(UrlTools.extractUrl("tidak ada tautan"))
        assertNull(UrlTools.extractUrl(null))
    }
}
