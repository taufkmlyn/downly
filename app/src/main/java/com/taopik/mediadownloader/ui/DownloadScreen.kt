package com.taopik.mediadownloader.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.taopik.mediadownloader.data.Quality
import com.taopik.mediadownloader.data.TaskStatus
import com.taopik.mediadownloader.ui.design.EnterAnim
import com.taopik.mediadownloader.ui.design.FrostedCard
import com.taopik.mediadownloader.ui.design.PlatformIcon
import com.taopik.mediadownloader.ui.design.PurpleButton
import com.taopik.mediadownloader.ui.theme.DownlyColors
import com.taopik.mediadownloader.ui.theme.LocalDownlyPalette
import dev.chrisbanes.haze.HazeState

/**
 * Dedicated Download screen (v2.1.0, replaces the old bottom-sheet popup):
 * preview -> quality -> big download button -> live progress -> done state,
 * all in one full screen.
 */
@Composable
fun DownloadScreen(
    vm: AppViewModel,
    haze: HazeState,
    onBack: () -> Unit,
    onOpenDownloads: () -> Unit,
) {
    val s = LocalStrings.current
    val palette = LocalDownlyPalette.current
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    val fetch by vm.fetch.collectAsState()
    val tasks by vm.tasks.collectAsState()
    val activeTaskId by vm.activeTaskId.collectAsState()
    val task = tasks.firstOrNull { it.id == activeTaskId }
    var quality by remember { mutableStateOf(settings.defaultQuality) }
    LaunchedEffect(settings.defaultQuality) {
        if (!quality.imageOnly) quality = settings.defaultQuality
    }
    LaunchedEffect(fetch) {
        val info = (fetch as? FetchState.Ready)?.info
        if (info != null && !info.hasVideo && info.hasImage) quality = Quality.IMAGE
    }
    val startWithPermission = rememberDownloadPermissionGate {
        vm.startDownload(quality)
    }

    val phase = when {
        task != null -> "task:${task.status}"
        fetch is FetchState.Loading -> "loading"
        fetch is FetchState.Error -> "error"
        fetch is FetchState.Ready -> "ready"
        else -> "idle"
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 52.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, s.back, tint = palette.textPrimary)
            }
            Text(
                s.downloadScreen, style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary,
            )
        }

        AnimatedContent(
            targetState = phase,
            transitionSpec = {
                (fadeIn(tween(260)) + slideInVertically(
                    spring(dampingRatio = 0.85f, stiffness = 300f),
                ) { it / 8 } + scaleIn(initialScale = 0.98f)) togetherWith
                    fadeOut(tween(160))
            },
            label = "downloadPhase",
        ) { current ->
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                when {
                    current == "loading" || current == "idle" -> {
                        val stage = (fetch as? FetchState.Loading)?.stage
                        FrostedCard(haze, reduceTransparency = settings.reduceTransparency) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                // Skeleton preview (shimmer) while extracting;
                                // thumbnail loads in parallel once info lands.
                                SkeletonBox(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                                SkeletonBox(Modifier.fillMaxWidth(0.75f).height(22.dp))
                                SkeletonBox(Modifier.fillMaxWidth(0.45f).height(16.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    CircularProgressIndicator(
                                        Modifier.size(20.dp),
                                        color = DownlyColors.Purple, strokeWidth = 2.5.dp)
                                    Text(
                                        if (stage == FetchStage.EXTRACTING)
                                            s.fetchingExtracting else s.fetchingConnecting,
                                        color = palette.textSecondary,
                                        style = MaterialTheme.typography.bodyLarge,
                                        modifier = Modifier.weight(1f))
                                    TextButton(onClick = { vm.cancelFetch(); onBack() }) {
                                        Text(s.cancel, color = DownlyColors.Purple)
                                    }
                                }
                            }
                        }
                    }
                    current == "error" -> {
                        val msg = (fetch as? FetchState.Error)?.message ?: ""
                        FrostedCard(haze, reduceTransparency = settings.reduceTransparency) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text(s.downloadFailed,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.textPrimary)
                                Text(msg, color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium)
                                PurpleButton(s.backHome, onClick = onBack,
                                    modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                    task != null -> {
                        // Progress / completion state in the same screen
                        EnterAnim(0) {
                            FrostedCard(haze, reduceTransparency = settings.reduceTransparency) {
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    if (task.thumbnail != null) {
                                        AsyncImage(
                                            model = task.thumbnail, contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxWidth()
                                                .aspectRatio(16f / 9f)
                                                .clip(RoundedCornerShape(20.dp)),
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        PlatformIcon(task.platform, 40.dp)
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(task.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = palette.textPrimary, maxLines = 2,
                                                overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${task.platform.label} • ${s.qualityLabel(task.quality)} • ${s.statusLabel(task.status)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary,
                                            )
                                        }
                                        if (task.status == TaskStatus.DONE) {
                                            Icon(Icons.Filled.CheckCircle, s.statusDone,
                                                tint = DownlyColors.Purple,
                                                modifier = Modifier.size(34.dp))
                                        }
                                    }
                                    when (task.status) {
                                        TaskStatus.DONE -> {
                                            Text(s.downloadComplete,
                                                style = MaterialTheme.typography.titleLarge,
                                                color = palette.textPrimary,
                                                fontWeight = FontWeight.Bold)
                                            if (task.outputName != null) {
                                                Text("${s.savedTo} Downly/${task.outputName}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = palette.textSecondary)
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                PurpleButton(s.open, onClick = {
                                                    task.outputUri?.let { uri ->
                                                        runCatching {
                                                            context.startActivity(
                                                                Intent(Intent.ACTION_VIEW).apply {
                                                                    setDataAndType(Uri.parse(uri), "*/*")
                                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                                },
                                                            )
                                                        }
                                                    }
                                                }, modifier = Modifier.weight(1f))
                                                PurpleButton(s.share, onClick = {
                                                    task.outputUri?.let { uri ->
                                                        runCatching {
                                                            context.startActivity(
                                                                Intent.createChooser(
                                                                    Intent(Intent.ACTION_SEND).apply {
                                                                        type = "*/*"
                                                                        putExtra(Intent.EXTRA_STREAM, Uri.parse(uri))
                                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                                    }, task.title,
                                                                ),
                                                            )
                                                        }
                                                    }
                                                }, modifier = Modifier.weight(1f),
                                                    icon = { Icon(Icons.Filled.Share, null, tint = Color.White) })
                                            }
                                            TextButton(onClick = onBack,
                                                modifier = Modifier.align(Alignment.CenterHorizontally)) {
                                                Text(s.backHome, color = DownlyColors.Purple)
                                            }
                                        }
                                        TaskStatus.FAILED, TaskStatus.CANCELLED -> {
                                            Text(task.error ?: s.downloadFailed,
                                                color = MaterialTheme.colorScheme.error,
                                                style = MaterialTheme.typography.bodyMedium)
                                            ErrorDetailsBlock(task.errorDetail, task.diagnostics)
                                            PurpleButton(s.retry, onClick = { vm.retry(task.id) },
                                                modifier = Modifier.fillMaxWidth(),
                                                icon = { Icon(Icons.Filled.Refresh, null, tint = Color.White) })
                                        }
                                        else -> {
                                            val animated by animateFloatAsState(
                                                if (task.progress >= 0) task.progress.coerceIn(0f, 1f) else 0f,
                                                tween(200),
                                                label = "dlProgress",
                                            )
                                            if (task.progress >= 0) {
                                                LinearProgressIndicator(
                                                    progress = { animated },
                                                    color = DownlyColors.Purple,
                                                    trackColor = DownlyColors.Purple.copy(alpha = 0.15f),
                                                    modifier = Modifier.fillMaxWidth().height(10.dp)
                                                        .clip(RoundedCornerShape(50)),
                                                )
                                            } else {
                                                LinearProgressIndicator(
                                                    color = DownlyColors.Purple,
                                                    trackColor = DownlyColors.Purple.copy(alpha = 0.15f),
                                                    modifier = Modifier.fillMaxWidth().height(10.dp)
                                                        .clip(RoundedCornerShape(50)),
                                                )
                                            }
                                            Text(
                                                listOf(
                                                    if (task.progress >= 0) "${(task.progress * 100).toInt()}%" else s.preparing,
                                                    task.speed,
                                                    if (task.eta.isNotBlank()) "${s.eta} ${task.eta}" else "",
                                                ).filter { it.isNotBlank() }.joinToString("  •  "),
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = palette.textPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                if (task.status == TaskStatus.PAUSED) {
                                                    PurpleButton(s.resume,
                                                        onClick = { vm.resume(task.id) },
                                                        modifier = Modifier.weight(1f),
                                                        icon = { Icon(Icons.Filled.PlayArrow, null, tint = Color.White) })
                                                } else {
                                                    PurpleButton(s.pause,
                                                        onClick = { vm.pause(task.id) },
                                                        modifier = Modifier.weight(1f),
                                                        icon = { Icon(Icons.Filled.Pause, null, tint = Color.White) })
                                                }
                                                PurpleButton(s.cancel,
                                                    onClick = { vm.cancel(task.id) },
                                                    modifier = Modifier.weight(1f),
                                                    icon = { Icon(Icons.Filled.Close, null, tint = Color.White) })
                                            }
                                            TextButton(onClick = onOpenDownloads,
                                                modifier = Modifier.align(Alignment.CenterHorizontally)) {
                                                Text(s.viewDownloads, color = DownlyColors.Purple)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        val info = (fetch as FetchState.Ready).info
                        EnterAnim(0) {
                            FrostedCard(haze, reduceTransparency = settings.reduceTransparency) {
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    if (info.thumbnail != null) {
                                        AsyncImage(
                                            model = info.thumbnail, contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxWidth()
                                                .aspectRatio(16f / 9f)
                                                .clip(RoundedCornerShape(20.dp)),
                                        )
                                    } else {
                                        Box(
                                            Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                                                .clip(RoundedCornerShape(20.dp))
                                                .background(DownlyColors.Purple.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center,
                                        ) { PlatformIcon(info.platform, 72.dp) }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        PlatformIcon(info.platform, 40.dp)
                                        Spacer(Modifier.width(12.dp))
                                        Text(info.platform.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = DownlyColors.Purple,
                                            fontWeight = FontWeight.Bold)
                                    }
                                    Text(info.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = palette.textPrimary, maxLines = 3,
                                        overflow = TextOverflow.Ellipsis)
                                    Text(
                                        listOfNotNull(
                                            info.uploader,
                                            formatDuration(info.durationSec).ifBlank { null },
                                            info.formatsSummary,
                                        ).joinToString("  •  "),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textSecondary,
                                    )
                                }
                            }
                        }
                        EnterAnim(1) {
                            FrostedCard(haze, reduceTransparency = settings.reduceTransparency) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    // Media-type choice when both video and
                                    // image exist (IG reel/post, TikTok…):
                                    // Video / Image / Audio, then quality.
                                    if (info.hasVideo && info.hasImage) {
                                        Text(s.chooseMediaType,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = palette.textPrimary)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            FilterChip(
                                                selected = !quality.audioOnly && !quality.imageOnly,
                                                onClick = { quality = settings.defaultQuality
                                                    .takeIf { !it.audioOnly && !it.imageOnly }
                                                    ?: Quality.P720 },
                                                label = { Text(s.typeVideo) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = DownlyColors.Purple,
                                                    selectedLabelColor = Color.White))
                                            FilterChip(
                                                selected = quality.imageOnly,
                                                onClick = { quality = Quality.IMAGE },
                                                label = { Text(s.typeImage) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = DownlyColors.Purple,
                                                    selectedLabelColor = Color.White))
                                            FilterChip(
                                                selected = quality.audioOnly,
                                                onClick = { quality = Quality.MP3 },
                                                label = { Text(s.typeAudio) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = DownlyColors.Purple,
                                                    selectedLabelColor = Color.White))
                                        }
                                    }
                                    if (!quality.imageOnly) {
                                        Text(s.chooseQuality,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = palette.textPrimary)
                                        val videoQualities = listOf(
                                            Quality.BEST, Quality.P1080,
                                            Quality.P720, Quality.P480)
                                        val audioQualities = listOf(Quality.MP3, Quality.M4A)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            videoQualities.forEach { q ->
                                                QualityChipDl(q, quality == q, s) { quality = q }
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            audioQualities.forEach { q ->
                                                QualityChipDl(q, quality == q, s) { quality = q }
                                            }
                                        }
                                    }
                                    Text(s.watermarkNote(settings.watermark),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary)
                                }
                            }
                        }
                        EnterAnim(2) {
                            PurpleButton(
                                "${s.startDownload} ${s.qualityLabel(quality)}",
                                onClick = startWithPermission,
                                modifier = Modifier.fillMaxWidth(),
                                icon = { Icon(Icons.Filled.Download, null, tint = Color.White) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QualityChipDl(q: Quality, selected: Boolean, s: Strings, onClick: () -> Unit) {
    val scale by animateFloatAsState(
        if (selected) 1.06f else 1f,
        spring(dampingRatio = 0.55f, stiffness = 380f), label = "chipScale",
    )
    Box(Modifier.graphicsLayer { scaleX = scale; scaleY = scale }) {
        FilterChip(
            selected = selected, onClick = onClick,
            label = { Text(s.qualityLabel(q)) },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = DownlyColors.Purple,
                selectedLabelColor = Color.White,
            ),
            modifier = Modifier.padding(0.dp),
        )
    }
}

@Composable
private fun SkeletonBox(modifier: Modifier) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.35f, targetValue = 0.75f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "shimmerAlpha",
    )
    Box(
        modifier.clip(RoundedCornerShape(16.dp))
            .background(DownlyColors.Purple.copy(alpha = 0.14f * alpha + 0.05f)),
    )
}
