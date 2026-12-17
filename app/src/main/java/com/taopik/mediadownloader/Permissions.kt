package com.taopik.mediadownloader

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import java.io.File

/**
 * Runtime-permission policy for Android 8–17 (API 26–37).
 *
 * Downloads themselves need NO storage permission on Android 10+:
 * temp files live in app-private internal storage (filesDir/cacheDir,
 * always writable — unlike getExternalFilesDir, which MIUI/Android can
 * deny with Errno 13) and finished media is published via MediaStore
 * (Download/Downly) or a user-picked SAF folder.
 *
 * Permissions actually requested:
 * - POST_NOTIFICATIONS (API 33+): progress/done notifications, asked with
 *   rationale right before the first download; denial never blocks.
 * - READ_MEDIA_VIDEO + READ_MEDIA_IMAGES (API 33+): only to scan the
 *   device media library (Download/Downly) in History. Android 14+
 *   partial access (READ_MEDIA_VISUAL_USER_SELECTED) is a valid state.
 * - READ_EXTERNAL_STORAGE (maxSdk 32): same library scan on Android 12-.
 * - WRITE_EXTERNAL_STORAGE (maxSdk 28): publishing to public Download/
 *   on Android 9 and below only.
 * Never MANAGE_EXTERNAL_STORAGE.
 */
object DownlyPermissions {

    enum class MediaAccess { FULL, PARTIAL, DENIED, NOT_NEEDED }

    fun notificationPermission(sdk: Int = Build.VERSION.SDK_INT): String? =
        if (sdk >= 33) Manifest.permission.POST_NOTIFICATIONS else null

    /** Permissions to request for the media-library scan at [sdk]. */
    fun mediaPermissions(sdk: Int = Build.VERSION.SDK_INT): List<String> = when {
        sdk >= 34 -> listOf(
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        )
        sdk == 33 -> listOf(
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_IMAGES,
        )
        else -> listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    /** Legacy publish permission, Android 9 and below only. */
    fun legacyWritePermission(sdk: Int = Build.VERSION.SDK_INT): String? =
        if (sdk <= 28) Manifest.permission.WRITE_EXTERNAL_STORAGE else null

    fun isGranted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED

    fun notificationsGranted(context: Context): Boolean {
        val perm = notificationPermission() ?: return true
        return isGranted(context, perm)
    }

    fun mediaAccess(context: Context, sdk: Int = Build.VERSION.SDK_INT): MediaAccess {
        return when {
            sdk >= 33 -> {
                val video = isGranted(context, Manifest.permission.READ_MEDIA_VIDEO)
                val images = isGranted(context, Manifest.permission.READ_MEDIA_IMAGES)
                when {
                    video && images -> MediaAccess.FULL
                    sdk >= 34 && isGranted(
                        context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
                    ) -> MediaAccess.PARTIAL
                    video || images -> MediaAccess.PARTIAL
                    else -> MediaAccess.DENIED
                }
            }
            else ->
                if (isGranted(context, Manifest.permission.READ_EXTERNAL_STORAGE))
                    MediaAccess.FULL else MediaAccess.DENIED
        }
    }

    /**
     * App-private temp base for downloads: internal filesDir first
     * (survives pause/resume), cacheDir fallback. Never external storage.
     */
    fun tempBaseDir(context: Context): File =
        chooseTempBase(context.filesDir, context.cacheDir)

    fun chooseTempBase(filesDir: File, cacheDir: File): File {
        for (candidate in listOf(filesDir, cacheDir)) {
            val dir = File(candidate, "tmp")
            if ((dir.isDirectory || dir.mkdirs()) && dir.isDirectory &&
                dir.canWrite()) return dir
        }
        // Last resort: filesDir/tmp even if mkdirs raced; caller surfaces
        // a human error instead of an Errno 13 from external storage.
        return File(filesDir, "tmp").apply { mkdirs() }
    }
}
