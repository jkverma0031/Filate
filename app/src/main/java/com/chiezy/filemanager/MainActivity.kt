package com.chiezy.filemanager

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import kotlinx.coroutines.launch
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.data.model.SubscriptionState
import com.chiezy.filemanager.ui.components.MiniPlayerBar
import com.chiezy.filemanager.ui.navigation.AppNavHost
import com.chiezy.filemanager.ui.navigation.AudioPlayerRoute
import com.chiezy.filemanager.ui.navigation.HomeRoute
import com.chiezy.filemanager.ui.navigation.PermissionGateRoute
import com.chiezy.filemanager.ui.player.AudioPlaybackManager
import com.chiezy.filemanager.ui.theme.FileManagerTheme
import com.chiezy.filemanager.ui.theme.syncSystemNightMode
import com.chiezy.filemanager.util.AppIconManager
import com.chiezy.filemanager.util.PermissionUtils
import kotlinx.coroutines.flow.first

class MainActivity : FragmentActivity() {
    @Volatile
    private var pendingIsPro: Boolean? = null

    @Volatile
    private var isThemeReady = true

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { !isThemeReady }
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            AppIconManager.recordLaunch(applicationContext)
        }
        enableEdgeToEdge()

        val themePreferences = ThemePreferences.getInstance(applicationContext)
        AudioPlaybackManager.initialize(applicationContext)

        setContent {
            val initialTheme = remember { themePreferences.getCachedThemeConfig() }
            val themeConfig by themePreferences.themeConfigFlow
                .collectAsStateWithLifecycle(initialValue = initialTheme)
            val subscriptionState by themePreferences.subscriptionStateFlow
                .collectAsStateWithLifecycle(initialValue = SubscriptionState())

            LaunchedEffect(subscriptionState.isProActive) {
                pendingIsPro = subscriptionState.isProActive
                if (AppIconManager.isSecondOrLaterLaunch(applicationContext)) {
                    AppIconManager.syncProIcon(applicationContext, subscriptionState.isProActive)
                }
                if (!subscriptionState.isProActive) {
                    checkAdConsentAndInitialize()
                } else {
                    com.chiezy.filemanager.data.ads.RewardedAdManager.clear()
                }
            }

            LaunchedEffect(themeConfig.themeMode) {
                syncSystemNightMode(applicationContext, themeConfig.themeMode)
            }

            val hasStoragePermission = remember { PermissionUtils.hasStoragePermission(applicationContext) }
            val shouldShowSubOnLaunch = remember(subscriptionState.isProActive) {
                val prefs = com.chiezy.filemanager.data.datastore.ThemePreferences.getInstance(applicationContext)
                prefs.recordAppOpenAndCheckIfShowSubscription() && !subscriptionState.isProActive
            }

            val startDestination: Any = when {
                !hasStoragePermission -> PermissionGateRoute
                shouldShowSubOnLaunch -> com.chiezy.filemanager.ui.navigation.PremiumRoute
                else -> HomeRoute
            }
            val navController = rememberNavController()

            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route ?: ""

            // Hide mini-player when full media viewer / player screens are open
            val hideMiniPlayer = currentRoute.contains("AudioPlayerRoute") ||
                    currentRoute.contains("VideoPlayerRoute") ||
                    currentRoute.contains("ImageViewerRoute") ||
                    currentRoute.contains("PermissionGateRoute") ||
                    currentRoute.contains("HomeRoute") ||
                    currentRoute.contains("RecentFilesRoute") ||
                    currentRoute.contains("AllToolsRoute")

            // Handle incoming Open-With Intents (ACTION_VIEW / ACTION_EDIT)
            LaunchedEffect(intent) {
                val action = intent?.action
                val dataUri = intent?.data
                if ((action == android.content.Intent.ACTION_VIEW || action == android.content.Intent.ACTION_EDIT) && dataUri != null) {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        try {
                            val resolvedFile = resolveUriToFile(applicationContext, dataUri)
                            if (resolvedFile != null && resolvedFile.exists()) {
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    val path = resolvedFile.absolutePath
                                    val ext = resolvedFile.extension.lowercase()
                                    when {
                                        ext == "pdf" -> navController.navigate(com.chiezy.filemanager.ui.navigation.PdfViewerRoute(path))
                                        ext == "apk" -> com.chiezy.filemanager.util.FileUtils.installApk(applicationContext, resolvedFile)
                                        com.chiezy.filemanager.util.FileUtils.isImage(resolvedFile) -> navController.navigate(com.chiezy.filemanager.ui.navigation.ImageViewerRoute(resolvedFile.parent ?: "", 0))
                                        com.chiezy.filemanager.util.FileUtils.isVideo(resolvedFile) -> navController.navigate(com.chiezy.filemanager.ui.navigation.VideoPlayerRoute(path))
                                        com.chiezy.filemanager.util.FileUtils.isAudio(resolvedFile) -> navController.navigate(com.chiezy.filemanager.ui.navigation.AudioPlayerRoute(resolvedFile.parent ?: "", 0))
                                        com.chiezy.filemanager.util.FileUtils.isInAppDocument(resolvedFile) -> navController.navigate(com.chiezy.filemanager.ui.navigation.DocumentViewerRoute(path))
                                        else -> android.widget.Toast.makeText(applicationContext, "Unsupported file format", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        } catch (_: Exception) {}
                    }
                }
            }

            FileManagerTheme(themeConfig = themeConfig) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        bottomBar = {
                            if (!hideMiniPlayer) {
                                MiniPlayerBar(
                                    onOpenPlayer = { folderPath, startIndex ->
                                        navController.navigate(
                                            AudioPlayerRoute(folderPath = folderPath, startIndex = startIndex)
                                        )
                                    }
                                )
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = innerPadding.calculateBottomPadding())
                        ) {
                            AppNavHost(
                                navController = navController,
                                startDestination = startDestination
                            )
                        }
                    }
                }
            }
        }
    }

    private fun checkAdConsentAndInitialize() {
        val consentInfo = com.google.android.ump.UserMessagingPlatform.getConsentInformation(applicationContext)
        val params = com.google.android.ump.ConsentRequestParameters.Builder().build()

        consentInfo.requestConsentInfoUpdate(
            this,
            params,
            {
                com.google.android.ump.UserMessagingPlatform.loadAndShowConsentFormIfRequired(this) { formError ->
                    if (formError != null) {
                        com.chiezy.filemanager.util.AppLogger.w("MainActivity", "UMP Consent form error: ${formError.message}")
                    }
                    if (consentInfo.canRequestAds()) {
                        initMobileAdsSdk()
                    }
                }
            },
            { requestError ->
                com.chiezy.filemanager.util.AppLogger.w("MainActivity", "UMP Consent request error: ${requestError.message}")
                if (consentInfo.canRequestAds()) {
                    initMobileAdsSdk()
                }
            }
        )
    }

    private fun initMobileAdsSdk() {
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            try {
                com.google.android.gms.ads.MobileAds.initialize(applicationContext) {
                    com.chiezy.filemanager.data.ads.RewardedAdManager.preloadRewardedAd(applicationContext, isProUser = false)
                }
            } catch (e: Exception) {
                com.chiezy.filemanager.util.AppLogger.w("MainActivity", "Failed to initialize MobileAds SDK: ${e.message}")
            }
        }
    }

    override fun onStop() {
        val isPro = pendingIsPro
        if (!isChangingConfigurations && isPro != null) {
            AppIconManager.syncProIcon(applicationContext, isPro)
        }
        super.onStop()
    }

    override fun onDestroy() {
        val isPro = pendingIsPro
        if (!isChangingConfigurations && isPro != null) {
            AppIconManager.syncProIcon(applicationContext, isPro)
        }
        super.onDestroy()
    }
}

private fun resolveUriToFile(context: android.content.Context, uri: android.net.Uri): java.io.File? {
    if (uri.scheme == "file") {
        return uri.path?.let { java.io.File(it) }
    }
    return try {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: "*/*"
        val ext = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "tmp"
        val tempFile = java.io.File(context.cacheDir, "shared_view_${System.currentTimeMillis()}.$ext")
        resolver.openInputStream(uri)?.use { input ->
            java.io.FileOutputStream(tempFile).use { output ->
                input.copyTo(output)
            }
        }
        if (tempFile.length() > 0) tempFile else null
    } catch (_: Exception) {
        null
    }
}
