package com.taopik.mediadownloader.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.taopik.mediadownloader.download.Diagnostics
import com.taopik.mediadownloader.download.LogStore
import com.taopik.mediadownloader.ui.design.FrostedCard
import com.taopik.mediadownloader.ui.design.PurpleButton
import com.taopik.mediadownloader.ui.theme.DownlyColors
import com.taopik.mediadownloader.ui.theme.LocalDownlyPalette
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch

fun copyText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

fun shareText(context: Context, title: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, title)) }
}

/** Expandable real error detail + copy/share diagnostics. */
@Composable
fun ErrorDetailsBlock(detail: String?, diagnostics: String?) {
    val s = LocalStrings.current
    val palette = LocalDownlyPalette.current
    val context = LocalContext.current
    if (detail.isNullOrBlank() && diagnostics.isNullOrBlank()) return
    var show by remember(detail) { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    Column {
        TextButton(onClick = { show = !show }) {
            Text(if (show) s.hideDetails else s.details, color = DownlyColors.Purple)
        }
        if (show) {
            SelectionContainer {
                Text(
                    detail ?: diagnostics ?: "",
                    color = palette.textSecondary,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                )
            }
            Row {
                TextButton(onClick = {
                    copyText(context, "Downly diagnostics", diagnostics ?: detail ?: "")
                    copied = true
                }) { Text(if (copied) s.copied else s.copyDiagnostics,
                    color = DownlyColors.Purple) }
                TextButton(onClick = {
                    shareText(context, "Downly diagnostics", diagnostics ?: detail ?: "")
                }) { Text(s.shareDiagnostics, color = DownlyColors.Purple) }
            }
        }
    }
}

/** Dedicated Logs menu: error history, diagnostics tests, copy/share, clear. */
@Composable
fun LogsScreen(vm: AppViewModel, haze: HazeState, onBack: () -> Unit) {
    val s = LocalStrings.current
    val palette = LocalDownlyPalette.current
    val settings by vm.settings.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf<List<String>>(emptyList()) }
    var diagResult by remember { mutableStateOf<String?>(null) }
    var running by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entries = LogStore.entries(context) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 52.dp, bottom = 60.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, s.back,
                        tint = palette.textPrimary)
                }
                Column(Modifier.weight(1f)) {
                    Text(s.logs, style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary)
                    Text(s.logsSub, style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary)
                }
            }
        }
        item {
            FrostedCard(haze, reduceTransparency = settings.reduceTransparency) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s.diagnostics, style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary)
                    Text(
                        "yt-dlp ${settings.ytDlpVersion.ifBlank { "…" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                    PurpleButton(
                        if (running) s.preparing else s.runDiagnostics,
                        enabled = !running,
                        onClick = {
                            running = true
                            scope.launch {
                                val engine = Diagnostics.engineTest(context)
                                val storage = Diagnostics.storageTest(context)
                                diagResult = "Engine: $engine\nStorage: $storage"
                                running = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    diagResult?.let {
                        SelectionContainer {
                            Text(it, color = palette.textSecondary,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace, fontSize = 11.sp))
                        }
                    }
                    if (entries.isNotEmpty()) {
                        Row {
                            TextButton(onClick = {
                                copyText(context, "Downly logs",
                                    entries.joinToString("\n\n"))
                            }) { Text(s.copyDiagnostics, color = DownlyColors.Purple) }
                            TextButton(onClick = {
                                shareText(context, "Downly logs",
                                    entries.joinToString("\n\n"))
                            }) { Text(s.shareDiagnostics, color = DownlyColors.Purple) }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = {
                                LogStore.clear(context); entries = emptyList()
                            }) { Text(s.clearLogs,
                                color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
        if (entries.isEmpty()) {
            item {
                FrostedCard(haze, reduceTransparency = settings.reduceTransparency) {
                    Text(s.noLogs, color = palette.textSecondary,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            items(entries) { entry ->
                FrostedCard(haze, reduceTransparency = settings.reduceTransparency) {
                    Column {
                        SelectionContainer {
                            Text(
                                entry.take(4000),
                                color = palette.textSecondary,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row {
                            TextButton(onClick = {
                                copyText(context, "Downly diagnostics", entry)
                            }) { Text(s.copyDiagnostics, color = DownlyColors.Purple) }
                            TextButton(onClick = {
                                shareText(context, "Downly diagnostics", entry)
                            }) { Text(s.shareDiagnostics, color = DownlyColors.Purple) }
                        }
                    }
                }
            }
        }
    }
}
