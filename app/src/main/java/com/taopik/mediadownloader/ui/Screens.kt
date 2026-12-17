package com.taopik.mediadownloader.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.taopik.mediadownloader.data.BatchItem
import com.taopik.mediadownloader.data.DownloadTask
import com.taopik.mediadownloader.data.HistoryEntity
import com.taopik.mediadownloader.data.MediaKind
import com.taopik.mediadownloader.data.Platform
import com.taopik.mediadownloader.data.Quality
import com.taopik.mediadownloader.data.TaskStatus
import com.taopik.mediadownloader.data.UrlTools
import com.taopik.mediadownloader.data.WatermarkPreference
import com.taopik.mediadownloader.data.mediaKindOf
import com.taopik.mediadownloader.ui.design.DownlyLogoMark
import com.taopik.mediadownloader.ui.design.EmptyState
import com.taopik.mediadownloader.ui.design.FrostedCard
import com.taopik.mediadownloader.ui.design.PlatformIcon
import com.taopik.mediadownloader.ui.design.PurpleButton
import com.taopik.mediadownloader.ui.design.SectionHeader
import com.taopik.mediadownloader.ui.design.frosted
import com.taopik.mediadownloader.ui.theme.DownlyColors
import com.taopik.mediadownloader.ui.theme.LocalDownlyPalette
import dev.chrisbanes.haze.HazeState

internal fun formatDuration(sec: Long?): String {
    if (sec == null || sec <= 0) return ""
    val h = sec / 3600; val m = (sec % 3600) / 60; val s = sec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

internal fun formatSize(bytes: Long): String = when {
    bytes >= 1_073_741_824 -> "%.2f GB".format(bytes / 1_073_741_824.0)
    bytes >= 1_048_576 -> "%.1f MB".format(bytes / 1_048_576.0)
    bytes >= 1024 -> "%.0f KB".format(bytes / 1024.0)
    bytes > 0 -> "$bytes B"
    else -> "—"
}

private fun clipboardText(context: Context): String? {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    return cm.primaryClip?.takeIf { it.itemCount > 0 }
        ?.getItemAt(0)?.coerceToText(context)?.toString()
}

// ---------------------------------------------------------------- Beranda

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    vm: AppViewModel,
    haze: HazeState,
    sharedText: String?,
    onOpenSettings: () -> Unit,
    onOpenBatch: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalDownlyPalette.current
    val settings by vm.settings.collectAsState()
    val fetch by vm.fetch.collectAsState()
    val history by vm.history.collectAsState()
    var link by remember { mutableStateOf("") }
    var quality by remember { mutableStateOf(settings.defaultQuality) }
    LaunchedEffect(settings.defaultQuality) { quality = settings.defaultQuality }
    LaunchedEffect(sharedText) {
        val url = UrlTools.extractUrl(sharedText)
        if (url != null && link.isBlank()) {
            link = url
            if (vm.isProfileUrl(url)) { vm.fetchBatch(url); onOpenBatch() }
            else vm.fetchInfo(url)
        }
    }
    // Clipboard suggestion (only when it contains a URL and field is empty).
    LaunchedEffect(Unit) {
        if (link.isBlank()) {
            UrlTools.extractUrl(clipboardText(context))?.let { link = it }
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 56.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DownlyLogoMark(58.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Downly", style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary,
                    )
                    Text(
                        "Save Anything. Anywhere.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                }
                Box(
                    Modifier.size(46.dp)
                        .frosted(haze, 50.dp, settings.reduceTransparency)
                        .clickable { onOpenSettings() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Settings, "Pengaturan", tint = palette.textPrimary)
                }
            }
        }
        item {
            // Hero card
            Box(
                Modifier.fillMaxWidth()
                    .frosted(haze, 30.dp, settings.reduceTransparency)
                    .padding(22.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1.25f)) {
                        Text(
                            "Download\nVideo & Gambar",
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.textPrimary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "dari berbagai platform\ndengan mudah",
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.textSecondary,
                        )
                        Spacer(Modifier.height(16.dp))
                        PurpleButton(
                            "Mulai Sekarang  ›",
                            onClick = {
                                UrlTools.extractUrl(clipboardText(context))?.let { link = it }
                            },
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(width = 18.dp, height = 6.dp)
                                .clip(RoundedCornerShape(50)).background(DownlyColors.Purple))
                            repeat(2) {
                                Box(Modifier.size(6.dp).clip(CircleShape)
                                    .background(palette.textSecondary.copy(alpha = 0.35f)))
                            }
                        }
                    }
                    // Play-tile illustration drawn in code
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier.size(118.dp)
                                .clip(RoundedCornerShape(26.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color.White.copy(alpha = if (palette.dark) 0.16f else 0.85f),
                                            DownlyColors.PurpleSoft.copy(alpha = 0.45f),
                                        ),
                                    ),
                                )
                                .border(1.dp, palette.border, RoundedCornerShape(26.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.PlayArrow, null,
                                tint = DownlyColors.Purple, modifier = Modifier.size(54.dp),
                            )
                        }
                        Box(
                            Modifier.align(Alignment.BottomEnd).size(52.dp)
                                .clip(CircleShape).background(DownlyColors.Purple),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Download, null, tint = Color.White,
                                modifier = Modifier.size(26.dp))
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    Modifier.fillMaxWidth()
                        .frosted(haze, 50.dp, settings.reduceTransparency)
                        .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(42.dp).clip(CircleShape)
                            .background(DownlyColors.Purple.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Link, null, tint = palette.textPrimary,
                            modifier = Modifier.size(20.dp))
                    }
                    TextField(
                        value = link, onValueChange = { link = it },
                        placeholder = { Text("Tempel link di sini…") },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    if (link.isNotEmpty()) {
                        IconButton(onClick = { link = "" }) {
                            Icon(Icons.Filled.Close, "Bersihkan", tint = palette.textSecondary)
                        }
                    }
                }
                val isProfile = vm.isProfileUrl(link)
                PurpleButton(
                    text = when {
                        fetch is FetchState.Loading -> "Mengambil info…"
                        isProfile -> "Lihat Media Akun (Batch)"
                        else -> "Download"
                    },
                    enabled = link.isNotBlank() && fetch !is FetchState.Loading,
                    onClick = {
                        if (isProfile) { vm.fetchBatch(link); onOpenBatch() }
                        else vm.fetchInfo(link)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    icon = {
                        if (fetch is FetchState.Loading) {
                            CircularProgressIndicator(
                                Modifier.size(20.dp), color = Color.White, strokeWidth = 2.5.dp,
                            )
                        } else {
                            Icon(Icons.Filled.Download, null, tint = Color.White)
                        }
                    },
                )
                if (fetch is FetchState.Error) {
                    Text(
                        (fetch as FetchState.Error).message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                TextButton(onClick = onOpenBatch, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Unduh batch dari akun/channel publik  ›", color = DownlyColors.Purple)
                }
            }
        }
        item {
            FrostedCard(haze, reduceTransparency = settings.reduceTransparency) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    SectionHeader("Dukungan Platform", "Lihat Semua") { onOpenBatch() }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        listOf(
                            Platform.YOUTUBE, Platform.TIKTOK, Platform.INSTAGRAM,
                            Platform.FACEBOOK, Platform.X, Platform.OTHER,
                        ).forEach { platform ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                PlatformIcon(platform, 50.dp)
                                Spacer(Modifier.height(7.dp))
                                Text(
                                    if (platform == Platform.OTHER) "Lainnya"
                                    else platform.label.removeSuffix(" / Twitter"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textPrimary,
                                )
                            }
                        }
                    }
                    Text(
                        "Plus 1.000+ situs publik lain via yt-dlp. Konten privat/" +
                        "berbayar tidak didukung.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.History, null, tint = palette.textPrimary)
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f)) {
                        SectionHeader("Riwayat Unduhan", "Lihat Semua") { onOpenHistory() }
                    }
                }
                if (history.isEmpty()) {
                    FrostedCard(haze, reduceTransparency = settings.reduceTransparency) {
                        EmptyState(
                            "Belum ada unduhan",
                            "Tempel tautan media publik di atas untuk mulai mengunduh.",
                        )
                    }
                } else {
                    history.take(3).forEach { item ->
                        HistoryRow(item, haze, settings.reduceTransparency,
                            onOpen = { openHistoryItem(context, item) },
                            onShare = { shareHistoryItem(context, item) },
                            onDelete = { vm.deleteHistory(item) })
                    }
                }
            }
        }
    }

    // Preview + quality sheet
    val ready = fetch as? FetchState.Ready
    if (ready != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { vm.clearFetch() },
            sheetState = sheetState,
            containerColor = palette.card,
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 22.dp)
                    .padding(bottom = 34.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (ready.info.thumbnail != null) {
                    AsyncImage(
                        model = ready.info.thumbnail, contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(20.dp)),
                    )
                }
                Text(
                    ready.info.title, style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary, maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        ready.info.platform.label,
                        ready.info.uploader,
                        formatDuration(ready.info.durationSec).ifBlank { null },
                        ready.info.formatsSummary,
                    ).joinToString("  •  "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
                Text(
                    "Pilih kualitas", style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Quality.entries.take(3).forEach { q ->
                        QualityChip(q, quality == q) { quality = q }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Quality.entries.drop(3).forEach { q ->
                        QualityChip(q, quality == q) { quality = q }
                    }
                }
                Text(
                    watermarkNote(settings.watermark),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
                PurpleButton(
                    "Download ${quality.label}",
                    onClick = { vm.startDownload(quality); onOpenDownloads() },
                    modifier = Modifier.fillMaxWidth(),
                    icon = { Icon(Icons.Filled.Download, null, tint = Color.White) },
                )
            }
        }
    }
}

@Composable
private fun QualityChip(q: Quality, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected, onClick = onClick,
        label = { Text(q.label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = DownlyColors.Purple,
            selectedLabelColor = Color.White,
        ),
    )
}

internal fun watermarkNote(pref: WatermarkPreference): String = when (pref) {
    WatermarkPreference.WITH ->
        "Preferensi watermark: dengan watermark (sesuai versi yang disajikan platform)."
    WatermarkPreference.WITHOUT_AUTHORIZED ->
        "Preferensi watermark: tanpa watermark hanya bila platform menyajikan " +
        "versi asli resmi tanpa watermark. Downly tidak menghapus watermark kreator lain; " +
        "bila versi resmi tidak tersedia, yang diunduh adalah versi publik apa adanya."
}

// ---------------------------------------------------------------- Batch

@Composable
fun BatchScreen(
    vm: AppViewModel,
    haze: HazeState,
    onBack: () -> Unit,
    onOpenDownloads: () -> Unit,
) {
    val palette = LocalDownlyPalette.current
    val settings by vm.settings.collectAsState()
    val batch by vm.batch.collectAsState()
    var link by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var kindFilter by remember { mutableStateOf<MediaKind?>(null) }
    var sortNewest by remember { mutableStateOf(true) }
    var quality by remember { mutableStateOf(settings.defaultQuality) }
    LaunchedEffect(settings.defaultQuality) { quality = settings.defaultQuality }
    LaunchedEffect(batch) {
        if (batch is BatchState.Ready) selected = emptySet()
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 20.dp, top = 52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali", tint = palette.textPrimary)
            }
            Column {
                Text("Unduh Batch Akun", style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary)
                Text("Media publik dari profil/channel/playlist",
                    style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            }
        }
        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier.fillMaxWidth()
                    .frosted(haze, 50.dp, settings.reduceTransparency)
                    .padding(start = 16.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Link, null, tint = palette.textSecondary,
                    modifier = Modifier.size(20.dp))
                TextField(
                    value = link, onValueChange = { link = it },
                    placeholder = { Text("Tempel link akun/channel…") },
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.weight(1f),
                )
            }
            PurpleButton(
                if (batch is BatchState.Loading) "Memuat daftar media…" else "Muat Daftar Media",
                enabled = link.isNotBlank() && batch !is BatchState.Loading,
                onClick = { vm.fetchBatch(link) },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        when (val state = batch) {
            is BatchState.Idle -> Box(
                Modifier.padding(horizontal = 20.dp),
            ) {
                FrostedCard(haze, reduceTransparency = settings.reduceTransparency) {
                    EmptyState(
                        "Batch dari akun publik",
                        "Contoh: youtube.com/@channel, tiktok.com/@akun, " +
                        "instagram.com/akun. Hanya media yang dapat diakses publik " +
                        "tanpa login yang akan ditampilkan.",
                    )
                }
            }
            is BatchState.Loading -> Box(
                Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator(color = DownlyColors.Purple) }
            is BatchState.Error -> Box(Modifier.padding(horizontal = 20.dp)) {
                FrostedCard(haze, reduceTransparency = settings.reduceTransparency) {
                    EmptyState("Tidak bisa memuat daftar", state.message)
                }
            }
            is BatchState.Ready -> {
                val visible = state.items
                    .filter { kindFilter == null || it.kind == kindFilter }
                    .sortedBy { if (sortNewest) -it.timestampSec else it.timestampSec }
                val selectedItems = state.items.filter { it.id in selected }
                val totalBytes = selectedItems.sumOf { it.estimatedBytes }
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(kindFilter == null, { kindFilter = null },
                            label = { Text("Semua") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DownlyColors.Purple,
                                selectedLabelColor = Color.White))
                        FilterChip(kindFilter == MediaKind.VIDEO,
                            { kindFilter = MediaKind.VIDEO },
                            label = { Text("Video") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DownlyColors.Purple,
                                selectedLabelColor = Color.White))
                        FilterChip(kindFilter == MediaKind.IMAGE,
                            { kindFilter = MediaKind.IMAGE },
                            label = { Text("Gambar") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DownlyColors.Purple,
                                selectedLabelColor = Color.White))
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { sortNewest = !sortNewest }) {
                            Text(if (sortNewest) "Terbaru ↓" else "Terlama ↑",
                                color = DownlyColors.Purple)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { selected = visible.map { it.id }.toSet() }) {
                            Text("Pilih Semua", color = DownlyColors.Purple)
                        }
                        TextButton(onClick = { selected = emptySet() }) {
                            Text("Batal Pilih", color = palette.textSecondary)
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            "${selected.size} dipilih" +
                                if (totalBytes > 0) " • ±${formatSize(totalBytes)}" else "",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(Quality.BEST, Quality.P1080, Quality.P720, Quality.MP3)
                            .forEach { q -> QualityChip(q, quality == q) { quality = q } }
                    }
                }
                if (visible.isEmpty()) {
                    Box(Modifier.padding(20.dp)) {
                        FrostedCard(haze, reduceTransparency = settings.reduceTransparency) {
                            EmptyState("Tidak ada media pada filter ini",
                                "Coba filter Semua, atau muat akun lain.")
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(
                            start = 20.dp, end = 20.dp, top = 12.dp, bottom = 190.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        gridItems(visible, key = { it.id }) { item ->
                            BatchGridItem(item, item.id in selected) {
                                selected = if (item.id in selected) selected - item.id
                                else selected + item.id
                            }
                        }
                    }
                }
                Box(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                    PurpleButton(
                        "Unduh ${selected.size} Media (${quality.label})",
                        enabled = selected.isNotEmpty(),
                        onClick = {
                            vm.startBatch(selectedItems, quality)
                            onOpenDownloads()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        icon = { Icon(Icons.Filled.Download, null, tint = Color.White) },
                    )
                }
                Spacer(Modifier.height(96.dp))
            }
        }
    }
}

@Composable
private fun BatchGridItem(item: BatchItem, checked: Boolean, onToggle: () -> Unit) {
    val palette = LocalDownlyPalette.current
    Column(
        Modifier.clip(RoundedCornerShape(18.dp))
            .background(palette.card)
            .border(
                if (checked) 2.dp else 1.dp,
                if (checked) DownlyColors.Purple else palette.border,
                RoundedCornerShape(18.dp),
            )
            .clickable { onToggle() }
            .padding(8.dp),
    ) {
        Box {
            if (item.thumbnail != null) {
                AsyncImage(
                    model = item.thumbnail, contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                        .clip(RoundedCornerShape(12.dp)),
                )
            } else {
                Box(
                    Modifier.fillMaxWidth().aspectRatio(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(DownlyColors.Purple.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (item.kind == MediaKind.IMAGE) Icons.Filled.Image
                        else Icons.Filled.PlayArrow,
                        null, tint = DownlyColors.Purple,
                    )
                }
            }
            Checkbox(
                checked = checked, onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(checkedColor = DownlyColors.Purple),
                modifier = Modifier.align(Alignment.TopEnd),
            )
            if (item.durationSec != null) {
                Text(
                    formatDuration(item.durationSec),
                    color = Color.White, style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            item.title, style = MaterialTheme.typography.bodySmall,
            color = palette.textPrimary, maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (item.estimatedBytes > 0) {
            Text(
                "±${formatSize(item.estimatedBytes)}",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary,
            )
        }
    }
}

// ---------------------------------------------------------------- Unduhan

@Composable
fun DownloadsScreen(vm: AppViewModel, haze: HazeState) {
    val palette = LocalDownlyPalette.current
    val settings by vm.settings.collectAsState()
    val tasks by vm.tasks.collectAsState()
    var tab by remember { mutableStateOf(0) }
    val tabs = listOf("Aktif", "Antre", "Selesai", "Gagal")
    val filtered = tasks.filter {
        when (tab) {
            0 -> it.status == TaskStatus.DOWNLOADING || it.status == TaskStatus.FETCHING ||
                it.status == TaskStatus.PAUSED
            1 -> it.status == TaskStatus.QUEUED
            2 -> it.status == TaskStatus.DONE
            else -> it.status == TaskStatus.FAILED || it.status == TaskStatus.CANCELLED
        }
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 56.dp)) {
            Text("Unduhan", style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary)
            Text("Antrean berjalan di latar belakang (WorkManager)",
                style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth()
                    .frosted(haze, 50.dp, settings.reduceTransparency)
                    .padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                tabs.forEachIndexed { i, label ->
                    val count = tasks.count {
                        when (i) {
                            0 -> it.status == TaskStatus.DOWNLOADING ||
                                it.status == TaskStatus.PAUSED
                            1 -> it.status == TaskStatus.QUEUED
                            2 -> it.status == TaskStatus.DONE
                            else -> it.status == TaskStatus.FAILED ||
                                it.status == TaskStatus.CANCELLED
                        }
                    }
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(50))
                            .background(
                                if (tab == i) DownlyColors.Purple else Color.Transparent,
                            )
                            .clickable { tab = i }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (count > 0) "$label $count" else label,
                            color = if (tab == i) Color.White else palette.textSecondary,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
        if (filtered.isEmpty()) {
            Box(Modifier.padding(20.dp)) {
                FrostedCard(haze, reduceTransparency = settings.reduceTransparency) {
                    EmptyState(
                        when (tab) {
                            0 -> "Tidak ada unduhan aktif"
                            1 -> "Antrean kosong"
                            2 -> "Belum ada yang selesai"
                            else -> "Tidak ada unduhan gagal"
                        },
                        "Unduhan yang kamu mulai akan muncul di sini dengan progres nyata.",
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 20.dp, end = 20.dp, top = 16.dp, bottom = 130.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(filtered, key = { it.id }) { task ->
                    TaskRow(task, haze, settings.reduceTransparency, vm)
                }
                if (tab == 2 || tab == 3) {
                    item {
                        TextButton(
                            onClick = { vm.clearFinishedTasks() },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Bersihkan daftar selesai/batal", color = DownlyColors.Purple) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskRow(
    task: DownloadTask, haze: HazeState, reduceTransparency: Boolean, vm: AppViewModel,
) {
    val palette = LocalDownlyPalette.current
    FrostedCard(haze, reduceTransparency = reduceTransparency, contentPadding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (task.thumbnail != null) {
                    AsyncImage(
                        model = task.thumbnail, contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(width = 76.dp, height = 48.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        task.title, style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary, maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${task.platform.label} • ${task.quality.label} • ${statusLabel(task.status)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                }
                when (task.status) {
                    TaskStatus.DOWNLOADING -> IconButton(onClick = { vm.pause(task.id) }) {
                        Icon(Icons.Filled.Pause, "Jeda", tint = DownlyColors.Purple)
                    }
                    TaskStatus.PAUSED, TaskStatus.QUEUED ->
                        IconButton(onClick = { vm.resume(task.id) }) {
                            Icon(Icons.Filled.PlayArrow, "Lanjut", tint = DownlyColors.Purple)
                        }
                    TaskStatus.FAILED, TaskStatus.CANCELLED ->
                        IconButton(onClick = { vm.retry(task.id) }) {
                            Icon(Icons.Filled.Refresh, "Coba lagi", tint = DownlyColors.Purple)
                        }
                    TaskStatus.DONE -> Icon(
                        Icons.Filled.CheckCircle, "Selesai", tint = DownlyColors.Purple,
                    )
                    else -> {}
                }
                if (task.status != TaskStatus.DONE) {
                    IconButton(onClick = { vm.cancel(task.id) }) {
                        Icon(Icons.Filled.Close, "Batalkan", tint = palette.textSecondary)
                    }
                }
            }
            if (task.status == TaskStatus.DOWNLOADING || task.status == TaskStatus.PAUSED) {
                if (task.progress >= 0) {
                    LinearProgressIndicator(
                        progress = { task.progress.coerceIn(0f, 1f) },
                        color = DownlyColors.Purple,
                        trackColor = DownlyColors.Purple.copy(alpha = 0.15f),
                        modifier = Modifier.fillMaxWidth().height(8.dp)
                            .clip(RoundedCornerShape(50)),
                    )
                } else {
                    LinearProgressIndicator(
                        color = DownlyColors.Purple,
                        trackColor = DownlyColors.Purple.copy(alpha = 0.15f),
                        modifier = Modifier.fillMaxWidth().height(8.dp)
                            .clip(RoundedCornerShape(50)),
                    )
                }
                val pct = if (task.progress >= 0) "${(task.progress * 100).toInt()}%" else "…"
                val remaining = if (task.totalBytes > 0 && task.downloadedBytes > 0)
                    "sisa ${formatSize(task.totalBytes - task.downloadedBytes)}" else ""
                Text(
                    listOf(pct, task.speed, task.eta.let { if (it.isNotBlank()) "ETA $it" else "" },
                        remaining).filter { it.isNotBlank() }.joinToString("  •  "),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            }
            if (task.error != null) {
                Text(task.error, color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun statusLabel(status: TaskStatus): String = when (status) {
    TaskStatus.QUEUED -> "Mengantre"
    TaskStatus.FETCHING -> "Mengambil info"
    TaskStatus.DOWNLOADING -> "Mengunduh"
    TaskStatus.PAUSED -> "Dijeda"
    TaskStatus.DONE -> "Selesai"
    TaskStatus.FAILED -> "Gagal"
    TaskStatus.CANCELLED -> "Dibatalkan"
}

// ---------------------------------------------------------------- Library

internal fun openHistoryItem(context: Context, item: HistoryEntity) {
    val uri = item.outputUri ?: return
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(Uri.parse(uri), mimeOf(item))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(intent) }
}

internal fun shareHistoryItem(context: Context, item: HistoryEntity) {
    val uri = item.outputUri ?: return
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeOf(item)
        putExtra(Intent.EXTRA_STREAM, Uri.parse(uri))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Bagikan ${item.title}"))
    }
}

private fun mimeOf(item: HistoryEntity): String = when (mediaKindOf(item.outputName ?: "")) {
    MediaKind.VIDEO -> "video/*"
    MediaKind.IMAGE -> "image/*"
    MediaKind.AUDIO -> "audio/*"
    MediaKind.OTHER -> "*/*"
}

@Composable
internal fun HistoryRow(
    item: HistoryEntity,
    haze: HazeState?,
    reduceTransparency: Boolean,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onPreview: (() -> Unit)? = null,
) {
    val palette = LocalDownlyPalette.current
    var menu by remember { mutableStateOf(false) }
    FrostedCard(haze, radius = 22.dp, reduceTransparency = reduceTransparency,
        contentPadding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(width = 104.dp, height = 62.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(DownlyColors.Purple.copy(alpha = 0.14f))
                    .clickable { (onPreview ?: onOpen)() },
                contentAlignment = Alignment.Center,
            ) {
                if (item.thumbnail != null) {
                    AsyncImage(
                        model = item.thumbnail, contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Icon(
                    when (mediaKindOf(item.outputName ?: "")) {
                        MediaKind.IMAGE -> Icons.Filled.Image
                        MediaKind.AUDIO -> Icons.Filled.MusicNote
                        else -> Icons.Filled.PlayArrow
                    },
                    null, tint = Color.White,
                    modifier = Modifier.size(30.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.35f))
                        .padding(5.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.outputName ?: item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary, maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        when (mediaKindOf(item.outputName ?: "")) {
                            MediaKind.IMAGE -> Icons.Filled.Image
                            MediaKind.AUDIO -> Icons.Filled.MusicNote
                            else -> Icons.Filled.PlayArrow
                        },
                        null, tint = DownlyColors.Purple,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        listOf(
                            formatSize(item.sizeBytes),
                            formatDuration(item.durationSec.takeIf { it > 0 }),
                            item.platform,
                        ).filter { it.isNotBlank() }.joinToString("  •  "),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                }
            }
            Box(
                Modifier.size(42.dp).clip(CircleShape)
                    .background(DownlyColors.Purple.copy(alpha = 0.1f))
                    .clickable { onOpen() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Folder, "Buka file", tint = DownlyColors.Purple,
                    modifier = Modifier.size(20.dp))
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Filled.MoreVert, "Opsi", tint = palette.textSecondary)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Pratinjau") },
                        onClick = { menu = false; (onPreview ?: onOpen)() },
                    )
                    DropdownMenuItem(
                        text = { Text("Buka di aplikasi lain") },
                        onClick = { menu = false; onOpen() },
                    )
                    DropdownMenuItem(
                        text = { Text("Bagikan") },
                        onClick = { menu = false; onShare() },
                    )
                    DropdownMenuItem(
                        text = { Text("Hapus dari riwayat") },
                        onClick = { menu = false; onDelete() },
                    )
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(vm: AppViewModel, haze: HazeState) {
    val context = LocalContext.current
    val palette = LocalDownlyPalette.current
    val settings by vm.settings.collectAsState()
    val history by vm.history.collectAsState()
    var kindFilter by remember { mutableStateOf<MediaKind?>(null) }
    var sort by remember { mutableStateOf(0) } // 0 newest 1 oldest 2 name 3 size
    var preview by remember { mutableStateOf<HistoryEntity?>(null) }
    val visible = history
        .filter { kindFilter == null || mediaKindOf(it.outputName ?: "") == kindFilter }
        .sortedWith(
            when (sort) {
                1 -> compareBy { it.finishedAt }
                2 -> compareBy { (it.outputName ?: it.title).lowercase() }
                3 -> compareByDescending { it.sizeBytes }
                else -> compareByDescending { it.finishedAt }
            },
        )
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 56.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Riwayat", style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary)
                    Text("Library media yang sudah diunduh",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary)
                }
                Box(
                    Modifier.size(46.dp)
                        .frosted(haze, 50.dp, settings.reduceTransparency)
                        .clickable { vm.setLibraryGrid(!settings.libraryGrid) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (settings.libraryGrid) Icons.Filled.ViewList
                        else Icons.Filled.GridView,
                        if (settings.libraryGrid) "Tampilan daftar" else "Tampilan grid",
                        tint = palette.textPrimary,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(null to "Semua", MediaKind.VIDEO to "Video",
                    MediaKind.IMAGE to "Gambar", MediaKind.AUDIO to "Audio")
                    .forEach { (kind, label) ->
                        FilterChip(
                            selected = kindFilter == kind,
                            onClick = { kindFilter = kind },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DownlyColors.Purple,
                                selectedLabelColor = Color.White,
                            ),
                        )
                    }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("Terbaru", "Terlama", "Nama", "Ukuran").forEachIndexed { i, label ->
                    TextButton(onClick = { sort = i }) {
                        Text(
                            label,
                            color = if (sort == i) DownlyColors.Purple
                            else palette.textSecondary,
                            fontWeight = if (sort == i) FontWeight.Bold
                            else FontWeight.Medium,
                        )
                    }
                }
            }
        }
        if (visible.isEmpty()) {
            Box(Modifier.padding(20.dp)) {
                FrostedCard(haze, reduceTransparency = settings.reduceTransparency) {
                    EmptyState(
                        "Library masih kosong",
                        "Media selesai unduh akan muncul di sini untuk dipratinjau, " +
                        "dibagikan, atau dihapus.",
                    )
                }
            }
        } else if (settings.libraryGrid) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(
                    start = 20.dp, end = 20.dp, top = 8.dp, bottom = 130.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                gridItems(visible, key = { it.id }) { item ->
                    Column(
                        Modifier.clip(RoundedCornerShape(20.dp))
                            .background(palette.card)
                            .border(1.dp, palette.border, RoundedCornerShape(20.dp))
                            .clickable { preview = item }
                            .padding(10.dp),
                    ) {
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(16f / 10f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(DownlyColors.Purple.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (item.thumbnail != null) {
                                AsyncImage(
                                    model = item.thumbnail, contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Icon(Icons.Filled.PlayArrow, null, tint = Color.White,
                                modifier = Modifier.size(34.dp).clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.35f))
                                    .padding(6.dp))
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            item.outputName ?: item.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary, maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${formatSize(item.sizeBytes)} • ${item.platform}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 20.dp, end = 20.dp, top = 8.dp, bottom = 130.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(visible, key = { it.id }) { item ->
                    HistoryRow(item, haze, settings.reduceTransparency,
                        onOpen = { openHistoryItem(context, item) },
                        onShare = { shareHistoryItem(context, item) },
                        onDelete = { vm.deleteHistory(item) },
                        onPreview = { preview = item })
                }
            }
        }
    }

    preview?.let { item ->
        Dialog(onDismissRequest = { preview = null }) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
                    .background(palette.card).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(item.outputName ?: item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary, maxLines = 2,
                    overflow = TextOverflow.Ellipsis)
                val kind = mediaKindOf(item.outputName ?: "")
                when {
                    kind == MediaKind.IMAGE && item.outputUri != null ->
                        AsyncImage(
                            model = item.outputUri, contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth()
                                .heightIn(max = 420.dp)
                                .clip(RoundedCornerShape(16.dp)),
                        )
                    kind == MediaKind.VIDEO && item.outputUri != null ->
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setVideoURI(Uri.parse(item.outputUri))
                                    setOnPreparedListener { it.start() }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(16.dp)),
                        )
                    item.thumbnail != null ->
                        AsyncImage(
                            model = item.thumbnail, contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(16.dp)),
                        )
                    else -> Text(
                        "Pratinjau tidak tersedia untuk format ini. " +
                        "Gunakan Buka untuk memutar di aplikasi lain.",
                        color = palette.textSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Text(
                    "${formatSize(item.sizeBytes)} • ${item.platform} • ${item.quality}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PurpleButton("Buka", onClick = { openHistoryItem(context, item) },
                        modifier = Modifier.weight(1f))
                    PurpleButton("Bagikan", onClick = { shareHistoryItem(context, item) },
                        modifier = Modifier.weight(1f),
                        icon = { Icon(Icons.Filled.Share, null, tint = Color.White) })
                }
                Row {
                    TextButton(onClick = {
                        vm.deleteHistory(item); preview = null
                    }) {
                        Icon(Icons.Filled.Delete, null,
                            tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(6.dp))
                        Text("Hapus dari riwayat",
                            color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { preview = null }) {
                        Text("Tutup", color = DownlyColors.Purple)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Pengaturan

@Composable
fun SettingsScreen(vm: AppViewModel, haze: HazeState, onBack: () -> Unit) {
    val palette = LocalDownlyPalette.current
    val settings by vm.settings.collectAsState()
    val updating by vm.updating.collectAsState()
    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri -> vm.setFolder(uri?.toString()) }
    LaunchedEffect(Unit) { vm.refreshVersion() }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 52.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali",
                    tint = palette.textPrimary)
            }
            Text("Pengaturan", style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary)
        }

        FrostedCard(haze, reduceTransparency = settings.reduceTransparency) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Tampilan", style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(null to "Sistem", false to "Terang", true to "Gelap")
                        .forEach { (value, label) ->
                            FilterChip(
                                selected = settings.darkMode == value,
                                onClick = { vm.setDarkMode(value) },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DownlyColors.Purple,
                                    selectedLabelColor = Color.White,
                                ),
                            )
                        }
                }
                SettingSwitch(
                    "Kurangi transparansi",
                    "Kartu solid tanpa blur (lebih hemat baterai)",
                    settings.reduceTransparency,
                ) { vm.setReduceTransparency(it) }
            }
        }

        FrostedCard(haze, reduceTransparency = settings.reduceTransparency) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Unduhan", style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary)
                Text("Kualitas bawaan", style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Quality.entries.take(3).forEach { q ->
                        QualityChip(q, settings.defaultQuality == q) {
                            vm.setDefaultQuality(q)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Quality.entries.drop(3).forEach { q ->
                        QualityChip(q, settings.defaultQuality == q) {
                            vm.setDefaultQuality(q)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Folder tujuan", style = MaterialTheme.typography.bodyLarge,
                            color = palette.textPrimary)
                        Text(
                            if (settings.folderTreeUri == null) "Download/Downly (bawaan)"
                            else "Folder pilihan kamu",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                    }
                    TextButton(onClick = { folderLauncher.launch(null) }) {
                        Text("Pilih", color = DownlyColors.Purple)
                    }
                    if (settings.folderTreeUri != null) {
                        TextButton(onClick = { vm.setFolder(null) }) {
                            Text("Reset", color = palette.textSecondary)
                        }
                    }
                }
            }
        }

        FrostedCard(haze, reduceTransparency = settings.reduceTransparency) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Preferensi Watermark", style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary)
                WatermarkPreference.entries.forEach { pref ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .clickable { vm.setWatermark(pref) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = settings.watermark == pref,
                            onClick = { vm.setWatermark(pref) },
                        )
                        Text(pref.label, style = MaterialTheme.typography.bodyLarge,
                            color = palette.textPrimary)
                    }
                }
                Text(
                    "Downly tidak pernah menghapus watermark atau atribusi kreator lain. " +
                    "Pilihan tanpa watermark hanya berlaku bila platform sendiri " +
                    "menyajikan versi asli resmi tanpa watermark (mis. file yang kamu " +
                    "miliki/berhak gunakan). Bila versi resmi itu tidak tersedia, " +
                    "unduhan memakai versi publik apa adanya dan kami beri tahu di " +
                    "layar pratinjau.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            }
        }

        FrostedCard(haze, reduceTransparency = settings.reduceTransparency) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Mesin Unduhan", style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary)
                Text(
                    "Versi terpasang: yt-dlp ${settings.ytDlpVersion.ifBlank { "…" }}\n" +
                    "Downly otomatis memperbarui ke build terbaru saat pertama " +
                    "dijalankan. Channel Nightly = paling baru (disarankan); " +
                    "Stable = rilis bulanan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("NIGHTLY" to "Nightly (terbaru)", "STABLE" to "Stable")
                        .forEach { (value, label) ->
                            FilterChip(
                                selected = settings.ytDlpChannel == value,
                                onClick = { vm.setYtDlpChannel(value) },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DownlyColors.Purple,
                                    selectedLabelColor = Color.White,
                                ),
                            )
                        }
                }
                PurpleButton(
                    if (updating) "Memperbarui…" else "Perbarui yt-dlp ke Terbaru",
                    enabled = !updating,
                    onClick = { vm.updateYtDlp() },
                    modifier = Modifier.fillMaxWidth(),
                    icon = {
                        if (updating) CircularProgressIndicator(
                            Modifier.size(18.dp), color = Color.White, strokeWidth = 2.5.dp)
                        else Icon(Icons.Filled.Refresh, null, tint = Color.White)
                    },
                )
                Text(
                    "Downly 2.0.0 — Save Anything. Anywhere.\n" +
                    "Hanya konten publik/berizin. Mesin youtubedl-android (GPL-3.0); " +
                    "distribusi publik wajib menyertakan source code GPL-3.0.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun SettingSwitch(
    title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit,
) {
    val palette = LocalDownlyPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary)
        }
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = DownlyColors.Purple),
        )
    }
}
