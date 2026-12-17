package com.taopik.mediadownloader

import com.taopik.mediadownloader.download.MediaPublish
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaPublishTest {
    @Test fun imageGoesToPictures() {
        val t = MediaPublish.targetFor("image/jpeg")
        assertEquals(MediaPublish.Collection.IMAGES, t.collection)
        assertEquals("Pictures/Downly", t.relativePath)
    }
    @Test fun videoGoesToMovies() {
        val t = MediaPublish.targetFor("video/mp4")
        assertEquals(MediaPublish.Collection.VIDEO, t.collection)
        assertEquals("Movies/Downly", t.relativePath)
    }
    @Test fun audioGoesToMusic() {
        val t = MediaPublish.targetFor("audio/mpeg")
        assertEquals(MediaPublish.Collection.AUDIO, t.collection)
        assertEquals("Music/Downly", t.relativePath)
    }
    @Test fun otherGoesToDownloads() {
        val t = MediaPublish.targetFor("application/octet-stream")
        assertEquals(MediaPublish.Collection.DOWNLOADS, t.collection)
        assertEquals("Download/Downly", t.relativePath)
    }
    @Test fun mimeFromExtensionOverridesSystem() {
        assertEquals("video/mp4", MediaPublish.mimeFor("reel [123].mp4", "image/jpeg"))
        assertEquals("image/jpeg", MediaPublish.mimeFor("photo.JPG"))
        assertEquals("audio/mpeg", MediaPublish.mimeFor("song.mp3"))
        assertEquals("video/x-matroska", MediaPublish.mimeFor("clip.mkv"))
        assertEquals("application/octet-stream", MediaPublish.mimeFor("file.bin"))
        assertEquals("application/pdf", MediaPublish.mimeFor("doc.pdf", "application/pdf"))
    }
    @Test fun attemptsFallbackChain() {
        val a = MediaPublish.attemptsFor("image/jpeg")
        assertEquals(3, a.size)
        assertEquals("Pictures/Downly", a[0].relativePath)
        assertEquals(MediaPublish.Collection.DOWNLOADS, a[1].collection)
        assertEquals(MediaPublish.Collection.IMAGES, a[2].collection)
        assertNull(a[2].relativePath)
        assertTrue(MediaPublish.attemptsFor("application/zip").size >= 2)
    }
}
