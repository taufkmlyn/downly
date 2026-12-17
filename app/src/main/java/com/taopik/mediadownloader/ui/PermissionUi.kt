package com.taopik.mediadownloader.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.taopik.mediadownloader.DownlyPermissions
import com.taopik.mediadownloader.ui.theme.DownlyColors

/** Re-reads permission status whenever the screen resumes (e.g. back
 *  from system Settings) or [refreshKey] changes after a request. */
@Composable
fun rememberPermissionTick(refreshKey: Int = 0): Int {
    var tick by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tick++
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return tick + refreshKey
}

/**
 * Gate for the first download: on Android 13+, if notifications are not
 * granted yet, show a rationale dialog, request POST_NOTIFICATIONS, then
 * proceed either way (denial never blocks downloading). Also requests the
 * legacy WRITE_EXTERNAL_STORAGE on Android 9- where publishing needs it.
 * Returns a lambda to wrap the real start-download action.
 */
@Composable
fun rememberDownloadPermissionGate(onProceed: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val s = LocalStrings.current
    var showRationale by remember { mutableStateOf(false) }
    var askedOnce by remember { mutableStateOf(false) }

    val legacyWrite = DownlyPermissions.legacyWritePermission()
    val writeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { onProceed() }
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        // Granted or denied: continue. Legacy write still required on 9-.
        if (legacyWrite != null &&
            !DownlyPermissions.isGranted(context, legacyWrite)
        ) writeLauncher.launch(legacyWrite) else onProceed()
    }

    if (showRationale) {
        AlertDialog(
            onDismissRequest = { showRationale = false; onProceed() },
            title = { Text(s.notifRationaleTitle) },
            text = { Text(s.notifRationaleBody) },
            confirmButton = {
                TextButton(onClick = {
                    showRationale = false
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }) { Text(s.notifRationaleAllow, color = DownlyColors.Purple) }
            },
            dismissButton = {
                TextButton(onClick = { showRationale = false; onProceed() }) {
                    Text(s.notifRationaleSkip)
                }
            },
        )
    }

    return {
        val needsNotif = DownlyPermissions.notificationPermission() != null &&
            !DownlyPermissions.notificationsGranted(context) && !askedOnce
        when {
            needsNotif -> { askedOnce = true; showRationale = true }
            legacyWrite != null &&
                !DownlyPermissions.isGranted(context, legacyWrite) ->
                writeLauncher.launch(legacyWrite)
            else -> onProceed()
        }
    }
}

/** Media-library permission request with rationale (History scan). */
@Composable
fun rememberMediaPermissionRequest(onResult: () -> Unit): () -> Unit {
    val s = LocalStrings.current
    var showRationale by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { onResult() }
    if (showRationale) {
        AlertDialog(
            onDismissRequest = { showRationale = false },
            title = { Text(s.mediaRationaleTitle) },
            text = { Text(s.mediaRationaleBody) },
            confirmButton = {
                TextButton(onClick = {
                    showRationale = false
                    launcher.launch(
                        DownlyPermissions.mediaPermissions().toTypedArray())
                }) { Text(s.permGrant, color = DownlyColors.Purple) }
            },
            dismissButton = {
                TextButton(onClick = { showRationale = false }) {
                    Text(s.notifRationaleSkip)
                }
            },
        )
    }
    return { showRationale = true }
}

fun openAppSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

/** Counts media Downly published to Download/Downly (library scan).
 *  Returns -1 when access is denied. Partial access counts only the
 *  user-selected items the system exposes. */
fun scanDownlyLibraryCount(context: Context): Int {
    if (DownlyPermissions.mediaAccess(context) ==
        DownlyPermissions.MediaAccess.DENIED
    ) return -1
    var count = 0
    val collections = listOf(
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
    )
    for (collection in collections) {
        runCatching {
            val selection: String?
            val args: Array<String>?
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
                args = arrayOf("%Download/Downly%")
            } else {
                @Suppress("DEPRECATION")
                selection = "${MediaStore.MediaColumns.DATA} LIKE ?"
                args = arrayOf("%/Download/Downly/%")
            }
            context.contentResolver.query(
                collection, arrayOf(MediaStore.MediaColumns._ID),
                selection, args, null,
            )?.use { count += it.count }
        }
    }
    return count
}
