package com.chiezy.filemanager.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.chiezy.filemanager.tools.model.AppTool
import com.chiezy.filemanager.tools.ui.AllToolsScreen
import com.chiezy.filemanager.tools.ui.DocumentToPdfScreen
import com.chiezy.filemanager.tools.ui.ImageCompressScreen
import com.chiezy.filemanager.tools.ui.PdfMergeToolScreen
import com.chiezy.filemanager.tools.ui.UtilityToolRouterScreen
import com.chiezy.filemanager.ui.analyzer.StorageAnalyzerScreen
import com.chiezy.filemanager.ui.browser.BrowserScreen
import com.chiezy.filemanager.ui.cleaner.CleanerScreen
import com.chiezy.filemanager.ui.editor.ImageEditorScreen
import com.chiezy.filemanager.ui.home.HomeScreen
import com.chiezy.filemanager.ui.permission.PermissionGateScreen
import com.chiezy.filemanager.ui.player.AudioPlayerScreen
import com.chiezy.filemanager.ui.player.VideoPlayerScreen
import com.chiezy.filemanager.ui.privatevault.PrivateStorageScreen
import com.chiezy.filemanager.ui.privatevault.PrivateVaultSettingsScreen
import com.chiezy.filemanager.ui.recent.RecentFilesScreen
import com.chiezy.filemanager.ui.scanner.BarcodeScannerScreen
import com.chiezy.filemanager.ui.search.SearchScreen
import com.chiezy.filemanager.ui.settings.SettingsScreen
import com.chiezy.filemanager.ui.transfer.LocalTransferScreen
import com.chiezy.filemanager.ui.trash.TrashScreen
import com.chiezy.filemanager.ui.viewer.CodeAndTextViewerScreen
import com.chiezy.filemanager.ui.viewer.ImageViewerScreen
import com.chiezy.filemanager.ui.viewer.PdfViewerScreen
import com.chiezy.filemanager.ui.viewer.PresentationViewerScreen
import com.chiezy.filemanager.ui.viewer.SpreadsheetViewerScreen
import com.chiezy.filemanager.ui.viewer.WordDocumentViewerScreen
import com.chiezy.filemanager.util.FileUtils
import java.io.File

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val SmoothEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

@Composable
fun AppBottomNavigationBar(
    activeTab: String,
    onNavigateRecents: () -> Unit,
    onNavigateShare: () -> Unit,
    onNavigateTools: () -> Unit
) {
    Surface(
        shape = RectangleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavigationBarItem(
                    selected = activeTab == "recents",
                    onClick = onNavigateRecents,
                    icon = { Icon(if (activeTab == "recents") Icons.Rounded.Schedule else Icons.Outlined.Schedule, contentDescription = "Recents", modifier = Modifier.size(19.dp)) },
                    label = { Text("Recents", fontSize = 11.sp, fontWeight = if (activeTab == "recents") FontWeight.Bold else FontWeight.Medium) }
                )
                NavigationBarItem(
                    selected = activeTab == "tools",
                    onClick = onNavigateTools,
                    icon = { Icon(if (activeTab == "tools") Icons.Rounded.GridView else Icons.Outlined.GridView, contentDescription = "Tools", modifier = Modifier.size(19.dp)) },
                    label = { Text("Tools", fontSize = 11.sp, fontWeight = if (activeTab == "tools") FontWeight.Bold else FontWeight.Medium) }
                )
                NavigationBarItem(
                    selected = activeTab == "share",
                    onClick = onNavigateShare,
                    icon = { Icon(if (activeTab == "share") Icons.Rounded.SwapHoriz else Icons.Outlined.SwapHoriz, contentDescription = "Share", modifier = Modifier.size(19.dp)) },
                    label = { Text("Share", fontSize = 11.sp, fontWeight = if (activeTab == "share") FontWeight.Bold else FontWeight.Medium) }
                )
            }
        }
    }
}

@Composable
fun AppNavHost(
    navController: NavHostController,
    startDestination: Any = HomeRoute
) {
    val context = LocalContext.current

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = tween(300, easing = SmoothEasing),
                initialOffset = { (it * 0.15f).toInt() }
            ) + fadeIn(animationSpec = tween(260, easing = SmoothEasing))
        },
        exitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = tween(300, easing = SmoothEasing),
                targetOffset = { (-it * 0.08f).toInt() }
            ) + fadeOut(animationSpec = tween(220, easing = SmoothEasing))
        },
        popEnterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = tween(300, easing = SmoothEasing),
                initialOffset = { (-it * 0.08f).toInt() }
            ) + fadeIn(animationSpec = tween(260, easing = SmoothEasing))
        },
        popExitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = tween(300, easing = SmoothEasing),
                targetOffset = { (it * 0.15f).toInt() }
            ) + fadeOut(animationSpec = tween(220, easing = SmoothEasing))
        }
    ) {
        composable<PermissionGateRoute> {
            PermissionGateScreen(
                onPermissionGranted = {
                    navController.navigate(HomeRoute) {
                        popUpTo(PermissionGateRoute) { inclusive = true }
                    }
                }
            )
        }

        composable<HomeRoute> { backStackEntry ->
            val pendingToolId = backStackEntry.savedStateHandle.get<String>("pending_tool_id")
            HomeScreen(
                pendingToolId = pendingToolId,
                onConsumePendingTool = {
                    backStackEntry.savedStateHandle.remove<String>("pending_tool_id")
                },
                onNavigateToBrowser = { path ->
                    navController.navigate(BrowserRoute(path = path))
                },
                onNavigateToCategory = { categoryName ->
                    navController.navigate(BrowserRoute(categoryName = categoryName))
                },
                onNavigateToSearch = {
                    navController.navigate(SearchRoute)
                },
                onNavigateToSettings = {
                    navController.navigate(SettingsRoute)
                },
                onNavigateToCleaner = {
                    navController.navigate(CleanerRoute)
                },
                onNavigateToPrivateStorage = {
                    navController.navigate(PrivateStorageRoute)
                },
                onNavigateToCloudStorage = {
                    navController.navigate(CloudStorageRoute)
                },
                onNavigateToRecentFiles = {
                    navController.navigate(RecentFilesRoute) { launchSingleTop = true }
                },
                onNavigateToTrash = {
                    navController.navigate(TrashRoute)
                },
                onNavigateToImageViewer = { folderPath, index ->
                    navController.navigate(ImageViewerRoute(folderPath = folderPath, startIndex = index))
                },
                onNavigateToVideoPlayer = { filePath ->
                    navController.navigate(VideoPlayerRoute(filePath = filePath))
                },
                onNavigateToPdfViewer = { filePath ->
                    navController.navigate(PdfViewerRoute(filePath = filePath))
                },
                onNavigateToAudioPlayer = { folderPath, index ->
                    navController.navigate(AudioPlayerRoute(folderPath = folderPath, startIndex = index))
                },
                onNavigateToImageEditor = { filePath ->
                    navController.navigate(ImageEditorRoute(filePath = filePath))
                },
                onNavigateToAllTools = {
                    navController.navigate(AllToolsRoute) { launchSingleTop = true }
                },
                onNavigateToPdfMerge = {
                    navController.navigate(PdfMergeRoute)
                },
                onNavigateToImageCompress = {
                    navController.navigate(ImageCompressRoute)
                },
                onNavigateToStorageAnalysis = {
                    navController.navigate(StorageAnalysisRoute)
                },
                onNavigateToLocalTransfer = {
                    navController.navigate(LocalTransferRoute())
                },
                onNavigateToBarcodeScanner = {
                    navController.navigate(BarcodeScannerRoute)
                },
                onNavigateToDocumentViewer = { filePath ->
                    navController.navigate(DocumentViewerRoute(filePath = filePath))
                },
                onNavigateToApkInstaller = { filePath ->
                    FileUtils.installApk(context, File(filePath))
                },
                onNavigateToDocToPdf = { mode ->
                    navController.navigate(DocToPdfRoute(mode = mode))
                },
                onNavigateToUtilityTool = { toolId ->
                    navController.navigate(UtilityToolRoute(toolId = toolId))
                },
                onNavigateToPremium = {
                    navController.navigate(PremiumRoute)
                },
                onNavigateToThemes = {
                    navController.navigate(ThemesRoute)
                },
                bottomBar = {
                    AppBottomNavigationBar(
                        activeTab = "home",
                        onNavigateRecents = { navController.navigateBottomTab(RecentFilesRoute) },
                        onNavigateShare = { navController.navigateBottomTab(LocalTransferRoute()) },
                        onNavigateTools = { navController.navigateBottomTab(AllToolsRoute) }
                    )
                }
            )
        }

        composable<BrowserRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<BrowserRoute>()
            BrowserScreen(
                initialPath = route.path,
                isZip = route.isZip,
                categoryName = route.categoryName,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToBrowser = { path, isZip ->
                    navController.navigate(BrowserRoute(path = path, isZip = isZip))
                },
                onNavigateToImageViewer = { folderPath, index ->
                    navController.navigate(ImageViewerRoute(folderPath = folderPath, startIndex = index))
                },
                onNavigateToVideoPlayer = { filePath ->
                    navController.navigate(VideoPlayerRoute(filePath = filePath))
                },
                onNavigateToAudioPlayer = { folderPath, index ->
                    navController.navigate(AudioPlayerRoute(folderPath = folderPath, startIndex = index))
                },
                onNavigateToPdfViewer = { filePath ->
                    navController.navigate(PdfViewerRoute(filePath = filePath))
                },
                onNavigateToDocumentViewer = { filePath ->
                    navController.navigate(DocumentViewerRoute(filePath = filePath))
                },
                onNavigateToApkInstaller = { filePath ->
                    FileUtils.installApk(context, File(filePath))
                },
                onNavigateToSearch = {
                    navController.navigate(SearchRoute)
                }
            )
        }

        composable<ImageViewerRoute>(
            enterTransition = {
                scaleIn(initialScale = 0.92f, animationSpec = tween(220, easing = SmoothEasing)) +
                    fadeIn(animationSpec = tween(180))
            },
            popExitTransition = {
                scaleOut(targetScale = 0.92f, animationSpec = tween(200, easing = SmoothEasing)) +
                    fadeOut(animationSpec = tween(160))
            }
        ) { backStackEntry ->
            val route = backStackEntry.toRoute<ImageViewerRoute>()
            ImageViewerScreen(
                folderPath = route.folderPath,
                startIndex = route.startIndex,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToImageEditor = { filePath ->
                    navController.navigate(ImageEditorRoute(filePath = filePath))
                }
            )
        }

        composable<ImageEditorRoute>(
            enterTransition = {
                scaleIn(initialScale = 0.94f, animationSpec = tween(220, easing = SmoothEasing)) +
                    fadeIn(animationSpec = tween(180))
            },
            popExitTransition = {
                scaleOut(targetScale = 0.94f, animationSpec = tween(200, easing = SmoothEasing)) +
                    fadeOut(animationSpec = tween(160))
            }
        ) { backStackEntry ->
            val route = backStackEntry.toRoute<ImageEditorRoute>()
            ImageEditorScreen(
                filePath = route.filePath,
                onNavigateBack = { navController.popBackStack() },
                onImageSaved = { navController.popBackStack() }
            )
        }

        composable<AllToolsRoute> {
            AllToolsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToPremium = { navController.navigate(PremiumRoute) },
                onLaunchTool = { tool ->
                    when (tool) {
                        AppTool.PDF_MERGE -> navController.navigate(PdfMergeRoute)
                        AppTool.IMAGE_COMPRESS -> navController.navigate(ImageCompressRoute)
                        AppTool.WORD_TO_PDF -> navController.navigate(DocToPdfRoute(mode = "word"))
                        AppTool.DOCX_TO_PDF -> navController.navigate(DocToPdfRoute(mode = "docx"))
                        AppTool.LOCAL_TRANSFER -> navController.navigate(LocalTransferRoute())
                        AppTool.IMAGE_FORMAT_CONVERTER,
                        AppTool.PPT_TO_PDF,
                        AppTool.PDF_COMPRESSOR,
                        AppTool.PDF_TO_IMAGES,
                        AppTool.PDF_EDITOR,
                        AppTool.VIDEO_TO_MP3,
                        AppTool.SECURE_SHREDDER -> navController.navigate(UtilityToolRoute(toolId = tool.id))
                        AppTool.QR_SCANNER -> navController.navigate(BarcodeScannerRoute)
                        else -> {
                            navController.previousBackStackEntry
                                ?.savedStateHandle
                                ?.set("pending_tool_id", tool.id)
                            navController.popBackStack()
                        }
                    }
                },
                bottomBar = {
                    AppBottomNavigationBar(
                        activeTab = "tools",
                        onNavigateRecents = { navController.navigateBottomTab(RecentFilesRoute) },
                        onNavigateShare = { navController.navigateBottomTab(LocalTransferRoute()) },
                        onNavigateTools = {}
                    )
                }
            )
        }

        composable<StorageAnalysisRoute> {
            StorageAnalyzerScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToBrowser = { path ->
                    navController.navigate(BrowserRoute(path = path))
                }
            )
        }

        composable<BarcodeScannerRoute> {
            BarcodeScannerScreen(
                onNavigateBack = { navController.popBackStack() },
                onOpenLocalTransferReceive = { url ->
                    navController.popBackStack()
                    navController.navigate(LocalTransferRoute(receiveUrl = url))
                },
                onOpenDownloader = {}
            )
        }

        composable<DocumentViewerRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<DocumentViewerRoute>()
            val ext = java.io.File(route.filePath).extension.lowercase()
            when (ext) {
                "ppt", "pptx", "odp" -> PresentationViewerScreen(
                    filePath = route.filePath,
                    onNavigateBack = { navController.popBackStack() }
                )
                "doc", "docx", "odt", "rtf", "epub" -> WordDocumentViewerScreen(
                    filePath = route.filePath,
                    onNavigateBack = { navController.popBackStack() }
                )
                "xls", "xlsx", "ods", "csv", "tsv" -> SpreadsheetViewerScreen(
                    filePath = route.filePath,
                    onNavigateBack = { navController.popBackStack() }
                )
                else -> CodeAndTextViewerScreen(
                    filePath = route.filePath,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }

        composable<DocToPdfRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<DocToPdfRoute>()
            DocumentToPdfScreen(
                mode = route.mode,
                onNavigateBack = { navController.popBackStack() },
                onOpenPdf = { path ->
                    navController.navigate(PdfViewerRoute(filePath = path))
                },
                onNavigateToPremium = { navController.navigate(PremiumRoute) }
            )
        }

        composable<UtilityToolRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<UtilityToolRoute>()
            UtilityToolRouterScreen(
                toolId = route.toolId,
                onNavigateBack = { navController.popBackStack() },
                onOpenPdf = { path ->
                    navController.navigate(PdfViewerRoute(filePath = path))
                },
                onNavigateToPremium = { navController.navigate(PremiumRoute) }
            )
        }

        composable<LocalTransferRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<LocalTransferRoute>()
            LocalTransferScreen(
                initialReceiveUrl = route.receiveUrl,
                onNavigateBack = { navController.popBackStack() },
                onOpenScanner = { navController.navigate(BarcodeScannerRoute) }
            )
        }

        composable<PdfMergeRoute> {
            PdfMergeToolScreen(
                onNavigateBack = { navController.popBackStack() },
                onPdfMerged = { path ->
                    navController.navigate(PdfViewerRoute(filePath = path))
                },
                onNavigateToPremium = { navController.navigate(PremiumRoute) }
            )
        }

        composable<ImageCompressRoute> {
            ImageCompressScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToPremium = { navController.navigate(PremiumRoute) }
            )
        }

        composable<VideoPlayerRoute>(
            enterTransition = {
                scaleIn(initialScale = 0.92f, animationSpec = tween(220, easing = SmoothEasing)) +
                    fadeIn(animationSpec = tween(180))
            },
            popExitTransition = {
                scaleOut(targetScale = 0.92f, animationSpec = tween(200, easing = SmoothEasing)) +
                    fadeOut(animationSpec = tween(160))
            }
        ) { backStackEntry ->
            val route = backStackEntry.toRoute<VideoPlayerRoute>()
            VideoPlayerScreen(
                filePath = route.filePath,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable<PdfViewerRoute>(
            enterTransition = {
                scaleIn(initialScale = 0.94f, animationSpec = tween(220, easing = SmoothEasing)) +
                    fadeIn(animationSpec = tween(180))
            },
            popExitTransition = {
                scaleOut(targetScale = 0.94f, animationSpec = tween(200, easing = SmoothEasing)) +
                    fadeOut(animationSpec = tween(160))
            }
        ) { backStackEntry ->
            val route = backStackEntry.toRoute<PdfViewerRoute>()
            PdfViewerScreen(
                filePath = route.filePath,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable<AudioPlayerRoute>(
            enterTransition = {
                scaleIn(initialScale = 0.94f, animationSpec = tween(220, easing = SmoothEasing)) +
                    fadeIn(animationSpec = tween(180))
            },
            popExitTransition = {
                scaleOut(targetScale = 0.94f, animationSpec = tween(200, easing = SmoothEasing)) +
                    fadeOut(animationSpec = tween(160))
            }
        ) { backStackEntry ->
            val route = backStackEntry.toRoute<AudioPlayerRoute>()
            AudioPlayerScreen(
                folderPath = route.folderPath,
                startIndex = route.startIndex,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable<CloudStorageRoute> {
            com.chiezy.filemanager.ui.cloud.CloudStorageScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable<PrivateStorageRoute> {
            PrivateStorageScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToImageViewer = { folderPath, startIndex ->
                    navController.navigate(ImageViewerRoute(folderPath = folderPath, startIndex = startIndex))
                },
                onNavigateToVideoPlayer = { filePath ->
                    navController.navigate(VideoPlayerRoute(filePath = filePath))
                },
                onNavigateToPdfViewer = { filePath ->
                    navController.navigate(PdfViewerRoute(filePath = filePath))
                },
                onNavigateToAudioPlayer = { folderPath, startIndex ->
                    navController.navigate(AudioPlayerRoute(folderPath = folderPath, startIndex = startIndex))
                },
                onNavigateToPrivateVaultSettings = {
                    navController.navigate(PrivateVaultSettingsRoute)
                }
            )
        }

        composable<CleanerRoute> {
            CleanerScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable<SearchRoute> {
            SearchScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToBrowser = { path ->
                    navController.navigate(BrowserRoute(path = path))
                },
                onFileSelected = { selectedPath ->
                    val file = File(selectedPath)
                    when {
                        file.isDirectory -> navController.navigate(BrowserRoute(path = file.absolutePath))
                        FileUtils.isImage(file) -> {
                            navController.navigate(ImageViewerRoute(folderPath = file.absolutePath, startIndex = 0))
                        }
                        FileUtils.isVideo(file) -> {
                            navController.navigate(VideoPlayerRoute(filePath = file.absolutePath))
                        }
                        FileUtils.isAudio(file) -> {
                            navController.navigate(AudioPlayerRoute(folderPath = file.parent ?: "", startIndex = 0))
                        }
                        FileUtils.isPdf(file) -> {
                            navController.navigate(PdfViewerRoute(filePath = file.absolutePath))
                        }
                        FileUtils.isApk(file) -> {
                            FileUtils.installApk(context, file)
                        }
                        FileUtils.isInAppDocument(file) -> {
                            navController.navigate(DocumentViewerRoute(filePath = file.absolutePath))
                        }
                        else -> {
                            val targetPath = file.parent ?: selectedPath
                            navController.navigate(BrowserRoute(path = targetPath))
                        }
                    }
                }
            )
        }

        composable<SettingsRoute> {
            SettingsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToPrivateVaultSettings = { navController.navigate(PrivateVaultSettingsRoute) },
                onNavigateToVault = { navController.navigate(PrivateStorageRoute) },
                onNavigateToPremium = { navController.navigate(PremiumRoute) },
                onNavigateToPrivacyPolicy = { navController.navigate(PrivacyPolicyRoute) }
            )
        }

        composable<PrivacyPolicyRoute> {
            com.chiezy.filemanager.ui.settings.PrivacyPolicyScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable<PremiumRoute> {
            com.chiezy.filemanager.ui.premium.PremiumScreen(
                onNavigateBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(HomeRoute) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                }
            )
        }

        composable<ThemesRoute> {
            com.chiezy.filemanager.ui.theme.ThemesScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToPremium = { navController.navigate(PremiumRoute) }
            )
        }

        composable<PrivateVaultSettingsRoute> {
            PrivateVaultSettingsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToVault = { navController.navigate(PrivateStorageRoute) }
            )
        }

        composable<TrashRoute> {
            TrashScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToImageViewer = { folderPath, index ->
                    navController.navigate(ImageViewerRoute(folderPath = folderPath, startIndex = index))
                },
                onNavigateToVideoPlayer = { filePath ->
                    navController.navigate(VideoPlayerRoute(filePath = filePath))
                },
                onNavigateToAudioPlayer = { folderPath, index ->
                    navController.navigate(AudioPlayerRoute(folderPath = folderPath, startIndex = index))
                },
                onNavigateToPdfViewer = { filePath ->
                    navController.navigate(PdfViewerRoute(filePath = filePath))
                }
            )
        }

        composable<RecentFilesRoute> {
            RecentFilesScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToImageViewer = { folderPath, index ->
                    navController.navigate(ImageViewerRoute(folderPath = folderPath, startIndex = index))
                },
                onNavigateToVideoPlayer = { filePath ->
                    navController.navigate(VideoPlayerRoute(filePath = filePath))
                },
                onNavigateToAudioPlayer = { folderPath, index ->
                    navController.navigate(AudioPlayerRoute(folderPath = folderPath, startIndex = index))
                },
                onNavigateToBrowser = { rootPath ->
                    navController.navigate(BrowserRoute(path = rootPath))
                },
                bottomBar = {
                    AppBottomNavigationBar(
                        activeTab = "recents",
                        onNavigateRecents = {},
                        onNavigateShare = { navController.navigateBottomTab(LocalTransferRoute()) },
                        onNavigateTools = { navController.navigateBottomTab(AllToolsRoute) }
                    )
                }
            )
        }
    }
}

private fun NavHostController.navigateBottomTab(route: Any) {
    navigate(route) {
        popUpTo(HomeRoute) {
            inclusive = false
        }
        launchSingleTop = true
    }
}
