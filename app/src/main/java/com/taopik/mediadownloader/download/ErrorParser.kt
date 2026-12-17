package com.taopik.mediadownloader.download

import com.taopik.mediadownloader.data.AppLanguage

/**
 * Turns raw yt-dlp / network errors into a human message.
 *
 * Root cause of the v2.1.0 TikTok bug report: yt-dlp prints a non-fatal
 * "WARNING: [TikTok] The extractor is attempting impersonation…" line to
 * stderr before the real failure. The old friendlyError() showed the first
 * 240 chars of the exception, i.e. the warning, hiding the actual error.
 * This parser drops WARNING lines, extracts the real ERROR line, and maps
 * it to a localized explanation. The cleaned detail is kept for the
 * expandable "Details" view / log, never as the headline.
 */
object ErrorParser {

    enum class Kind { LOGIN, PRIVATE, REGION, UNSUPPORTED, NETWORK, FORMAT, NOT_FOUND, UNKNOWN }

    data class Parsed(val kind: Kind, val detail: String) {
        fun human(lang: AppLanguage): String = when (lang) {
            AppLanguage.EN -> when (kind) {
                Kind.LOGIN -> "This platform requires login for this content. Downly only downloads public content. Try another post, or update yt-dlp in Settings."
                Kind.PRIVATE -> "This content is private and can't be downloaded."
                Kind.REGION -> "This content isn't available in your region or in the selected format."
                Kind.UNSUPPORTED -> "This platform or link isn't supported yet."
                Kind.NETWORK -> "Network problem while downloading. Check your connection and tap Retry."
                Kind.FORMAT -> "The selected quality isn't available for this video. Try Best quality, then Retry."
                Kind.NOT_FOUND -> "This content was not found — it may have been deleted or the link is wrong."
                Kind.UNKNOWN -> "Download failed. Tap Retry; if it keeps failing, update yt-dlp in Settings."
            }
            AppLanguage.ID -> when (kind) {
                Kind.LOGIN -> "Platform meminta login untuk konten ini. Downly hanya mengunduh konten publik. Coba konten lain, atau perbarui yt-dlp di Pengaturan."
                Kind.PRIVATE -> "Konten ini privat dan tidak bisa diunduh."
                Kind.REGION -> "Konten ini tidak tersedia di wilayah kamu atau dalam format yang dipilih."
                Kind.UNSUPPORTED -> "Platform atau tautan ini belum didukung."
                Kind.NETWORK -> "Masalah jaringan saat mengunduh. Periksa koneksi lalu ketuk Coba lagi."
                Kind.FORMAT -> "Kualitas yang dipilih tidak tersedia untuk video ini. Coba kualitas Terbaik, lalu Coba lagi."
                Kind.NOT_FOUND -> "Konten tidak ditemukan — mungkin sudah dihapus atau tautannya salah."
                Kind.UNKNOWN -> "Unduhan gagal. Ketuk Coba lagi; bila tetap gagal, perbarui yt-dlp di Pengaturan."
            }
        }
    }

    /** Remove WARNING lines (non-fatal) and blank noise from yt-dlp output. */
    fun stripWarnings(raw: String): String = raw.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .filterNot { it.startsWith("WARNING:", ignoreCase = true) }
        .filterNot { it.contains("attempting impersonation", ignoreCase = true) }
        .joinToString("\n")

    fun parse(raw: String?): Parsed {
        val cleaned = stripWarnings(raw ?: "")
        // Prefer the actual ERROR line; otherwise last meaningful line.
        val errorLine = cleaned.lineSequence()
            .lastOrNull { it.startsWith("ERROR:", ignoreCase = true) }
            ?.removePrefix("ERROR:")?.removePrefix("error:")?.trim()
        // Detail = REAL error line + full cleaned tail (never just the
        // generic headline — that was the v2.3.1 Details bug).
        val detail = buildString {
            if (errorLine != null) appendLine("ERROR: $errorLine")
            append(cleaned.takeLast(3500))
        }.trim()
        val hay = cleaned.lowercase()
        val kind = when {
            listOf("sign in", "login required", "log in", "cookies", "authentication",
                "please log in", "not a bot", "sign in to confirm", "rate-limit", "rate limit", "too many requests",
                "http error 403", "http error 401").any { it in hay } -> Kind.LOGIN
            "private" in hay -> Kind.PRIVATE
            listOf("not available in your country", "geo", "region", "blocked in your",
                "not available in your region").any { it in hay } -> Kind.REGION
            "unsupported url" in hay || "no suitable extractor" in hay -> Kind.UNSUPPORTED
            listOf("requested format is not available", "format is not available",
                "no video formats", "only images are available").any { it in hay } -> Kind.FORMAT
            listOf("video not found", "not found", "http error 404", "removed",
                "does not exist", "unavailable").any { it in hay } -> Kind.NOT_FOUND
            listOf("timed out", "timeout", "connection", "network", "unreachable",
                "temporary failure", "eof occurred", "http error 5").any { it in hay } -> Kind.NETWORK
            else -> Kind.UNKNOWN
        }
        return Parsed(kind, detail)
    }

    fun parse(e: Throwable): Parsed =
        if (e is EngineException) parse(e.logTail + "\n" + (e.message ?: ""))
        else parse((e.message ?: e.javaClass.simpleName) +
            "\n" + e.stackTraceToString().take(1500))

    fun human(e: Throwable, lang: AppLanguage): String = parse(e).human(lang)
}
