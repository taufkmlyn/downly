package com.taopik.mediadownloader

import com.taopik.mediadownloader.data.MediaKind
import com.taopik.mediadownloader.data.ProfileTools
import com.taopik.mediadownloader.data.WatermarkPreference
import com.taopik.mediadownloader.data.mediaKindOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownlyLogicTest {
    @Test fun profileUrls() {
        assertTrue(ProfileTools.looksLikeProfile("https://www.youtube.com/@channel"))
        assertTrue(ProfileTools.looksLikeProfile("https://youtube.com/playlist?list=PL1"))
        assertTrue(ProfileTools.looksLikeProfile("https://www.tiktok.com/@user"))
        assertTrue(ProfileTools.looksLikeProfile("https://www.instagram.com/user/"))
        assertTrue(ProfileTools.looksLikeProfile("https://x.com/user"))
    }

    @Test fun singleMediaUrls() {
        assertFalse(ProfileTools.looksLikeProfile("https://www.youtube.com/watch?v=abc"))
        assertFalse(ProfileTools.looksLikeProfile("https://www.tiktok.com/@user/video/123"))
        assertFalse(ProfileTools.looksLikeProfile("https://www.instagram.com/reel/abc/"))
        assertFalse(ProfileTools.looksLikeProfile("https://x.com/user/status/123"))
        assertFalse(ProfileTools.looksLikeProfile("https://example.com/page"))
    }

    @Test fun mediaKinds() {
        assertEquals(MediaKind.VIDEO, mediaKindOf("clip.mp4"))
        assertEquals(MediaKind.IMAGE, mediaKindOf("photo.JPG"))
        assertEquals(MediaKind.AUDIO, mediaKindOf("song.m4a"))
        assertEquals(MediaKind.OTHER, mediaKindOf("archive.zip"))
        assertEquals(MediaKind.OTHER, mediaKindOf("noextension"))
    }

    @Test fun watermarkDefaultIsWithWatermark() {
        // Default must never imply stripping another creator's watermark.
        assertEquals(WatermarkPreference.WITH, WatermarkPreference.entries.first())
    }
}
