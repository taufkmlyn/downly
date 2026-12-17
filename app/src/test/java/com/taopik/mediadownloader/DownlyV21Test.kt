package com.taopik.mediadownloader

import com.taopik.mediadownloader.data.AppLanguage
import com.taopik.mediadownloader.data.Quality
import com.taopik.mediadownloader.data.Settings
import com.taopik.mediadownloader.download.DownloadManager
import com.taopik.mediadownloader.ui.EnStrings
import com.taopik.mediadownloader.ui.IdStrings
import com.taopik.mediadownloader.ui.qualityLabel
import com.taopik.mediadownloader.ui.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownlyV21Test {
    @Test fun progressSanitized() {
        assertEquals(0f, DownloadManager.sanitizeProgress(Float.NaN))
        assertEquals(0f, DownloadManager.sanitizeProgress(Float.POSITIVE_INFINITY))
        assertEquals(0f, DownloadManager.sanitizeProgress(-5f))
        assertEquals(1f, DownloadManager.sanitizeProgress(150f))
        assertEquals(0.5f, DownloadManager.sanitizeProgress(50f))
    }

    @Test fun englishIsDefaultLanguage() {
        assertEquals(AppLanguage.EN, Settings().language)
        assertEquals("Home", stringsFor(AppLanguage.EN).home)
        assertEquals("Beranda", stringsFor(AppLanguage.ID).home)
    }

    @Test fun allStringsPresentBothLanguages() {
        listOf(EnStrings, IdStrings).forEach { s ->
            s.javaClass.declaredFields.filter { it.type == String::class.java }.forEach { f ->
                f.isAccessible = true
                val v = f.get(s) as? String
                assertTrue("blank string ${f.name}", !v.isNullOrBlank())
            }
        }
    }

    @Test fun qualityLabelsLocalized() {
        assertEquals("Best", EnStrings.qualityLabel(Quality.BEST))
        assertEquals("Terbaik", IdStrings.qualityLabel(Quality.BEST))
        assertEquals("720p", EnStrings.qualityLabel(Quality.P720))
    }

    @Test fun crashLogFormatContainsTrace() {
        val out = CrashLog.format("test", IllegalStateException("boom"))
        assertTrue(out.contains("boom"))
        assertTrue(out.contains("IllegalStateException"))
    }
}
