package com.taopik.mediadownloader

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.taopik.mediadownloader.ui.AppViewModel
import com.taopik.mediadownloader.ui.BatchScreen
import com.taopik.mediadownloader.ui.DownloadScreen
import com.taopik.mediadownloader.ui.DownloadsScreen
import com.taopik.mediadownloader.ui.LocalStrings
import com.taopik.mediadownloader.ui.stringsFor
import com.taopik.mediadownloader.ui.HistoryScreen
import com.taopik.mediadownloader.ui.HomeScreen
import com.taopik.mediadownloader.ui.LogsScreen
import com.taopik.mediadownloader.ui.SettingsScreen
import com.taopik.mediadownloader.ui.design.DownlyBackdrop
import com.taopik.mediadownloader.ui.design.frosted
import com.taopik.mediadownloader.ui.theme.DownlyColors
import com.taopik.mediadownloader.ui.theme.DownlyTheme
import com.taopik.mediadownloader.ui.theme.LocalDownlyPalette
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

class MainActivity : ComponentActivity() {
    private var sharedText by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        sharedText = extractSharedText(intent)
        // POST_NOTIFICATIONS is requested with rationale before the first
        // download (PermissionUi.rememberDownloadPermissionGate), not
        // blindly at launch.
        setContent {
            val vm: AppViewModel = viewModel()
            val settings by vm.settings.collectAsState()
            val dark = settings.darkMode ?: isSystemInDarkTheme()
            DownlyTheme(darkTheme = dark) {
                CompositionLocalProvider(
                    LocalStrings provides stringsFor(settings.language),
                ) {
                    AppRoot(vm, sharedText)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sharedText = extractSharedText(intent)
    }

    private fun extractSharedText(intent: Intent?): String? = when (intent?.action) {
        Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
        Intent.ACTION_VIEW -> intent.dataString
        else -> null
    }
}

@Composable
private fun AppRoot(vm: AppViewModel, sharedText: String?) {
    val hazeState = rememberHazeState()
    val navController = rememberNavController()
    val settings by vm.settings.collectAsState()
    val notice by vm.notice.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: "home"

    LaunchedEffect(notice) {
        notice?.let { snackbar.showSnackbar(it); vm.clearNotice() }
    }

    fun navigateTab(target: String) {
        if (route != target) navController.navigate(target) {
            popUpTo("home") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(Modifier.fillMaxSize()) {
        DownlyBackdrop(Modifier.hazeSource(hazeState))
        NavHost(
            navController = navController, startDestination = "home",
            // Simple, fluid, performance-first: fast fade + small slide
            // (200ms tween, no heavy spring) both directions incl. back.
            enterTransition = {
                fadeIn(tween(200)) + slideInHorizontally(tween(200)) { it / 8 }
            },
            exitTransition = {
                fadeOut(tween(140)) + slideOutHorizontally(tween(200)) { -it / 10 }
            },
            popEnterTransition = {
                fadeIn(tween(200)) + slideInHorizontally(tween(200)) { -it / 8 }
            },
            popExitTransition = {
                fadeOut(tween(140)) + slideOutHorizontally(tween(200)) { it / 10 }
            },
        ) {
            composable("home") {
                HomeScreen(
                    vm, hazeState, sharedText,
                    onOpenSettings = { navController.navigate("settings") },
                    onOpenBatch = { navController.navigate("batch") },
                    onOpenHistory = { navigateTab("history") },
                    onOpenDownloads = { navigateTab("downloads") },
                    onOpenDownload = {
                        vm.resetDownloadFlowKeepFetch()
                        navController.navigate("download")
                    },
                )
            }
            composable("download") {
                DownloadScreen(
                    vm, hazeState,
                    onBack = { navController.popBackStack() },
                    onOpenDownloads = { navigateTab("downloads") },
                )
            }
            composable("downloads") { DownloadsScreen(vm, hazeState) }
            composable("history") { HistoryScreen(vm, hazeState) }
            composable("batch") {
                BatchScreen(
                    vm, hazeState,
                    onBack = { navController.popBackStack() },
                    onOpenDownloads = { navigateTab("downloads") },
                )
            }
            composable("settings") {
                SettingsScreen(vm, hazeState,
                    onBack = { navController.popBackStack() },
                    onOpenLogs = { navController.navigate("logs") })
            }
            composable("logs") {
                LogsScreen(vm, hazeState, onBack = { navController.popBackStack() })
            }
        }
        if (route in listOf("home", "downloads", "history")) {
            FloatingBottomNav(
                route = route,
                reduceTransparency = settings.reduceTransparency,
                haze = hazeState,
                onNavigate = ::navigateTab,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).padding(bottom = 116.dp),
        )
    }
}

@Composable
private fun FloatingBottomNav(
    route: String,
    reduceTransparency: Boolean,
    haze: dev.chrisbanes.haze.HazeState,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalDownlyPalette.current
    Row(
        modifier
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .fillMaxWidth()
            .frosted(haze, 50.dp, reduceTransparency)
            .padding(6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NavItem(Icons.Filled.Home, LocalStrings.current.home, route == "home") { onNavigate("home") }
        NavItem(Icons.Filled.Download, LocalStrings.current.downloads, route == "downloads") {
            onNavigate("downloads")
        }
        NavItem(Icons.Filled.History, LocalStrings.current.history, route == "history") {
            onNavigate("history")
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.NavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalDownlyPalette.current
    val interaction = remember { MutableInteractionSource() }
    val bgAlpha by animateFloatAsState(
        if (selected) (if (palette.dark) 0.32f else 0.14f) else 0f,
        tween(180), label = "navBg",
    )
    val iconScale by animateFloatAsState(
        if (selected) 1.14f else 1f,
        tween(180), label = "navScale",
    )
    val tint by animateColorAsState(
        if (selected) DownlyColors.Purple else palette.textSecondary,
        tween(220), label = "navTint",
    )
    val barWidth by animateFloatAsState(
        if (selected) 34f else 0f,
        tween(180), label = "navBar",
    )
    Column(
        Modifier.weight(1f)
            .clip(RoundedCornerShape(50))
            .background(DownlyColors.Purple.copy(alpha = bgAlpha))
            .clickable(interaction, indication = null) { onClick() }
            .padding(vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedContent(
            targetState = selected,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "navIcon",
        ) { sel ->
            Icon(
                icon, label,
                tint = tint,
                modifier = Modifier.size(25.dp).graphicsLayer {
                    scaleX = iconScale; scaleY = iconScale
                },
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = tint,
        )
        Spacer(Modifier.height(3.dp))
        Box(
            Modifier.size(width = barWidth.dp, height = 3.dp)
                .clip(RoundedCornerShape(50))
                .background(DownlyColors.Purple),
        )
    }
}
