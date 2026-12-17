package com.taopik.mediadownloader

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Append-only diagnostic log in app-private storage (filesDir/crash.log). */
object CrashLog {
    fun format(tag: String, t: Throwable): String {
        val sw = StringWriter()
        t.printStackTrace(PrintWriter(sw))
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        return "[$time] $tag: ${t.javaClass.name}: ${t.message}\n$sw\n"
    }

    @Synchronized
    fun log(context: Context, tag: String, t: Throwable) {
        runCatching {
            val file = File(context.filesDir, "crash.log")
            if (file.exists() && file.length() > 512_000) file.writeText("")
            file.appendText(format(tag, t))
        }
    }

    /** Log uncaught crashes to file, then hand off to the system handler. */
    fun install(context: Context) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            log(context, "uncaught:${thread.name}", throwable)
            previous?.uncaughtException(thread, throwable)
        }
    }
}
