package com.taopik.mediadownloader

import com.taopik.mediadownloader.data.AppLanguage
import com.taopik.mediadownloader.download.ErrorParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorParserTest {
    private val tiktokWarning =
        "WARNING: [TikTok] The extractor is attempting impersonation, but no " +
        "impersonate target is available. If you encounter errors, then see " +
        "https://github.com/yt-dlp/yt-dlp#impersonation for information on " +
        "installing the required dependencies"

    @Test fun warningNeverShownAsError() {
        val raw = tiktokWarning + "\nERROR: [TikTok] 123: Unable to extract webpage video data"
        val parsed = ErrorParser.parse(raw)
        assertFalse(parsed.detail.contains("WARNING"))
        assertFalse(parsed.detail.contains("impersonation"))
        assertTrue(parsed.detail.contains("Unable to extract"))
        assertFalse(parsed.human(AppLanguage.EN).contains("WARNING"))
    }

    @Test fun warningOnlyBecomesUnknownHuman() {
        val parsed = ErrorParser.parse(tiktokWarning)
        assertEquals(ErrorParser.Kind.UNKNOWN, parsed.kind)
        assertEquals("", parsed.detail)
        assertTrue(parsed.human(AppLanguage.EN).contains("Retry"))
        assertTrue(parsed.human(AppLanguage.ID).contains("Coba lagi"))
    }

    @Test fun classifiesLoginPrivateRegionFormat() {
        assertEquals(ErrorParser.Kind.LOGIN,
            ErrorParser.parse("ERROR: Sign in to confirm you're not a bot").kind)
        assertEquals(ErrorParser.Kind.PRIVATE,
            ErrorParser.parse("ERROR: This video is private").kind)
        assertEquals(ErrorParser.Kind.REGION,
            ErrorParser.parse("ERROR: not available in your country").kind)
        assertEquals(ErrorParser.Kind.FORMAT,
            ErrorParser.parse("ERROR: Requested format is not available").kind)
        assertEquals(ErrorParser.Kind.UNSUPPORTED,
            ErrorParser.parse("ERROR: Unsupported URL: https://example.com").kind)
        assertEquals(ErrorParser.Kind.NETWORK,
            ErrorParser.parse("ERROR: Unable to download: Connection timed out").kind)
    }

    @Test fun humanMessagesLocalized() {
        val e = RuntimeException(tiktokWarning + "\nERROR: HTTP Error 403: Forbidden")
        assertEquals(ErrorParser.Kind.LOGIN, ErrorParser.parse(e).kind)
        assertTrue(ErrorParser.human(e, AppLanguage.EN).contains("login"))
        assertTrue(ErrorParser.human(e, AppLanguage.ID).contains("login"))
    }
}
