package com.chiezy.filemanager.ui.home

import android.content.Intent
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.toMutableStateList
import com.chiezy.filemanager.ui.theme.shortListStretch
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BrandingWatermark
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WorkspacePremium
import com.chiezy.filemanager.data.billing.BillingManager
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.data.model.DesignerTheme
import com.chiezy.filemanager.data.model.SubscriptionState
import com.chiezy.filemanager.tools.model.AppTool
import com.chiezy.filemanager.ui.components.FileThumbnail
import com.chiezy.filemanager.ui.components.InAppDocumentPickerDialog
import com.chiezy.filemanager.ui.components.PdfStudioDialog
import com.chiezy.filemanager.ui.components.StorageAndCleanerCard
import com.chiezy.filemanager.ui.components.ToolUnlockSheet
import com.chiezy.filemanager.ui.theme.LocalThemeStyle
import com.chiezy.filemanager.ui.theme.ThemeStyle
import com.chiezy.filemanager.ui.theme.ThemeTileOrnament
import com.chiezy.filemanager.ui.theme.ThemedIconBadgeFrame
import com.chiezy.filemanager.util.DocumentToPdfConverter
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.SdCard
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.chiezy.filemanager.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.chiezy.filemanager.data.model.FileItem
import com.chiezy.filemanager.data.model.StorageInfo
import com.chiezy.filemanager.data.model.ThemeMode
import com.chiezy.filemanager.data.repository.StorageDevice
import com.chiezy.filemanager.data.repository.StorageVolumeKind
import com.chiezy.filemanager.ui.components.FileThumbnail
import com.chiezy.filemanager.ui.components.StorageAndCleanerCard
import com.chiezy.filemanager.util.FileCategory
import com.chiezy.filemanager.util.FileUtils
import com.chiezy.filemanager.util.ImageToPdfConverter
import com.chiezy.filemanager.util.PermissionUtils
import com.chiezy.filemanager.util.ScanFilter
import com.chiezy.filemanager.util.ScannedPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    pendingToolId: String? = null,
    onConsumePendingTool: () -> Unit = {},
    onNavigateToBrowser: (String) -> Unit = {},
    onNavigateToCategory: (String) -> Unit = {},
    onNavigateToSearch: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onNavigateToCleaner: () -> Unit = {},
    onNavigateToPrivateStorage: () -> Unit = {},
    onNavigateToRecentFiles: () -> Unit = {},
    onNavigateToTrash: () -> Unit = {},
    onNavigateToImageViewer: (String, Int) -> Unit = { _, _ -> },
    onNavigateToVideoPlayer: (String) -> Unit = {},
    onNavigateToPdfViewer: (String) -> Unit = {},
    onNavigateToAudioPlayer: (String, Int) -> Unit = { _, _ -> },
    onNavigateToImageEditor: (String) -> Unit = {},
    onNavigateToAllTools: () -> Unit = {},
    onNavigateToPdfMerge: () -> Unit = {},
    onNavigateToImageCompress: () -> Unit = {},
    onNavigateToStorageAnalysis: () -> Unit = {},
    onNavigateToLocalTransfer: () -> Unit = {},
    onNavigateToBarcodeScanner: () -> Unit = {},
    onNavigateToDocumentViewer: (String) -> Unit = {},
    onNavigateToApkInstaller: (String) -> Unit = {},
    onNavigateToDocToPdf: (String) -> Unit = {},
    onNavigateToUtilityTool: (String) -> Unit = {},
    onNavigateToPremium: () -> Unit = {},
    onNavigateToThemes: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    viewModel: HomeViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val themeConfig by viewModel.themeConfig.collectAsStateWithLifecycle()
    val securityConfig by viewModel.securityConfig.collectAsStateWithLifecycle()
    val pinnedItems by viewModel.pinnedItems.collectAsStateWithLifecycle()
    val isSystemDark = isSystemInDarkTheme()
    val context = LocalContext.current
    val themePreferences = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by themePreferences.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    val homeSections by themePreferences.homeSectionsFlow.collectAsStateWithLifecycle(initialValue = ThemePreferences.DEFAULT_HOME_SECTIONS)

    var showCloudDialog by remember { mutableStateOf(false) }
    var showHomeLayoutSheet by remember { mutableStateOf(false) }
    var isConvertingPdf by remember { mutableStateOf(false) }
    var lockedToolForSheet by remember { mutableStateOf<AppTool?>(null) }
    var showEditorStartDialog by remember { mutableStateOf(false) }
    val toolProducts by BillingManager.toolProducts.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    val imageEditorPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val targetPath = withContext(Dispatchers.IO) {
                    try {
                        val cacheDir = File(context.cacheDir, "editor_inputs").apply { if (!exists()) mkdirs() }
                        val ext = resolveUriDisplayName(context, uri)
                            ?.substringAfterLast('.', "jpg")
                            ?.lowercase()
                            ?.takeIf { it in setOf("jpg", "jpeg", "png", "webp", "bmp") }
                            ?: "jpg"
                        val outFile = File(cacheDir, "edit_${System.currentTimeMillis()}.$ext")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            outFile.outputStream().use { output -> input.copyTo(output) }
                        }
                        if (outFile.exists() && outFile.length() > 0L) outFile.absolutePath else null
                    } catch (_: Exception) {
                        null
                    }
                }
                if (targetPath != null) {
                    onNavigateToImageEditor(targetPath)
                } else {
                    Toast.makeText(context, "Could not open image", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val scannedPages = remember { mutableStateListOf<ScannedPage>() }
    var showScannerDialog by remember { mutableStateOf(false) }
    var isStudioScanMode by remember { mutableStateOf(true) }
    var scanTempFile by remember { mutableStateOf<File?>(null) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val added = withContext(Dispatchers.IO) {
                    val studioCache = File(context.cacheDir, "pdf_studio").apply { if (!exists()) mkdirs() }
                    uris.mapIndexedNotNull { index, uri ->
                        try {
                            val temp = File(studioCache, "img_${System.currentTimeMillis()}_$index.jpg")
                            context.contentResolver.openInputStream(uri)?.use { input ->
                                temp.outputStream().use { output -> input.copyTo(output) }
                            }
                            if (temp.exists() && temp.length() > 0L) ScannedPage(temp) else null
                        } catch (_: Exception) { null }
                    }
                }
                if (added.isNotEmpty()) {
                    scannedPages.addAll(added)
                    if (!showScannerDialog) isStudioScanMode = false
                    showScannerDialog = true
                }
            }
        }
    }

    val wordDocPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val pickedName = resolveUriDisplayName(context, uri)
            if (pickedName != null && !pickedName.endsWith(".doc", ignoreCase = true) && !pickedName.endsWith(".rtf", ignoreCase = true)) {
                Toast.makeText(context, "Only .doc Word files are supported here", Toast.LENGTH_SHORT).show()
                return@rememberLauncherForActivityResult
            }
            scope.launch {
                isConvertingPdf = true
                try {
                    val docsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
                    if (!docsDir.exists()) docsDir.mkdirs()
                    val outPdf = File(docsDir, "Word_${System.currentTimeMillis()}.pdf")
                    val result = DocumentToPdfConverter.convertWordDocToPdf(context, uri, outPdf)
                    result.onSuccess { pdfFile ->
                        Toast.makeText(context, "Word converted: ${pdfFile.name}", Toast.LENGTH_LONG).show()
                        onNavigateToPdfViewer(pdfFile.absolutePath)
                    }.onFailure { err ->
                        Toast.makeText(context, "Conversion failed: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                    }
                } finally {
                    isConvertingPdf = false
                }
            }
        }
    }

    val docxPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val pickedName = resolveUriDisplayName(context, uri)
            if (pickedName != null && !pickedName.endsWith(".docx", ignoreCase = true)) {
                Toast.makeText(context, "Only .docx files are supported here", Toast.LENGTH_SHORT).show()
                return@rememberLauncherForActivityResult
            }
            scope.launch {
                isConvertingPdf = true
                try {
                    val docsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
                    if (!docsDir.exists()) docsDir.mkdirs()
                    val outPdf = File(docsDir, "DOCX_${System.currentTimeMillis()}.pdf")
                    val result = DocumentToPdfConverter.convertDocxToPdf(context, uri, outPdf)
                    result.onSuccess { pdfFile ->
                        Toast.makeText(context, "DOCX converted: ${pdfFile.name}", Toast.LENGTH_LONG).show()
                        onNavigateToPdfViewer(pdfFile.absolutePath)
                    }.onFailure { err ->
                        Toast.makeText(context, "Conversion failed: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                    }
                } finally {
                    isConvertingPdf = false
                }
            }
        }
    }

    var showWordPickerDialog by remember { mutableStateOf(false) }
    var showDocxPickerDialog by remember { mutableStateOf(false) }

    val cameraBatch = remember { mutableStateListOf<File>() }
    var showCameraBatchDialog by remember { mutableStateOf(false) }

    val cameraScannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && scanTempFile != null && scanTempFile!!.exists() && scanTempFile!!.length() > 0) {
            cameraBatch.add(scanTempFile!!)
            showCameraBatchDialog = true
        }
    }

    fun triggerCameraSnap() {
        try {
            val cacheDir = File(context.cacheDir, "scans")
            if (!cacheDir.exists()) cacheDir.mkdirs()
            val tempFile = File(cacheDir, "scan_${System.currentTimeMillis()}.jpg")
            scanTempFile = tempFile
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                tempFile
            )
            cameraScannerLauncher.launch(uri)
        } catch (e: Exception) {
            Toast.makeText(context, "Cannot open camera: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            triggerCameraSnap()
        } else {
            Toast.makeText(context, "Camera permission is required to scan documents", Toast.LENGTH_SHORT).show()
        }
    }

    fun launchScanPdf() {
        if (!PermissionUtils.hasCameraPermission(context)) {
            cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
        } else {
            triggerCameraSnap()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.loadData()
    }

    LaunchedEffect(pendingToolId) {
        if (!pendingToolId.isNullOrBlank()) {
            when (pendingToolId) {
                AppTool.WORD_TO_PDF.id -> onNavigateToDocToPdf("word")
                AppTool.DOCX_TO_PDF.id -> onNavigateToDocToPdf("docx")
                AppTool.IMAGE_COMPRESS.id -> onNavigateToImageCompress()
                AppTool.PDF_MERGE.id -> onNavigateToPdfMerge()
            }
            onConsumePendingTool()
        }
    }

    val homeThemeStyle = LocalThemeStyle.current
    val isHomeProTheme = homeThemeStyle.designerTheme != DesignerTheme.CLASSIC

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            if (subscriptionState.isProActive) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFD4AF37)
                                ) {
                                    Text(
                                        text = "PRO",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.Black,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        // Search Action
                        IconButton(onClick = onNavigateToSearch) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search"
                            )
                        }

                        // Separate Themes Store Action
                        IconButton(onClick = onNavigateToThemes) {
                            Icon(
                                imageVector = Icons.Default.Palette,
                                contentDescription = "Themes Store"
                            )
                        }

                        // Premium Crown Action
                        IconButton(onClick = onNavigateToPremium) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = "Filate Pro",
                                tint = Color(0xFFD4AF37)
                            )
                        }

                        // Home Layout Customizer Action
                        IconButton(onClick = { showHomeLayoutSheet = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Edit Home Layout"
                            )
                        }

                        // Settings Action
                        IconButton(onClick = onNavigateToSettings) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = if (isHomeProTheme) {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        actionIconContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
                if (isHomeProTheme) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color.Transparent,
                                        homeThemeStyle.gradientStart.copy(alpha = 0.65f),
                                        homeThemeStyle.gradientEnd.copy(alpha = 0.55f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                }
            }
        },
        bottomBar = bottomBar
    ) { padding ->
        if (uiState.isLoading && uiState.storageInfo.totalBytes == 0L) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            val homeScrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .shortListStretch { homeScrollState.canScrollForward || homeScrollState.canScrollBackward }
                    .verticalScroll(homeScrollState)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // ── Storage & Cleaner Top Summary Card ──
                StorageAndCleanerCard(
                    storageInfo = uiState.storageInfo,
                    onCardClick = { onNavigateToBrowser(viewModel.getInternalStoragePath()) },
                    onCleanClick = onNavigateToCleaner
                )

                // ── Pinned Items Row (if present) ──
                if (pinnedItems.isNotEmpty()) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.PushPin,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Pinned",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            TextButton(
                                onClick = {
                                    viewModel.clearAllPinned()
                                    Toast.makeText(context, "Cleared all pinned items", Toast.LENGTH_SHORT).show()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Clear All",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        PinnedRow(
                            items = pinnedItems,
                            onItemClick = { item ->
                                val file = File(item.path)
                                if (item.isDirectory) {
                                    onNavigateToBrowser(item.path)
                                } else {
                                    when {
                                        FileUtils.isImage(file) -> onNavigateToImageViewer(item.path, 0)
                                        FileUtils.isVideo(file) -> onNavigateToVideoPlayer(item.path)
                                        FileUtils.isPdf(file) -> onNavigateToPdfViewer(item.path)
                                        FileUtils.isAudio(file) -> onNavigateToAudioPlayer(file.parent ?: "", 0)
                                        FileUtils.isApk(file) -> FileUtils.installApk(context, file)
                                        FileUtils.isInAppDocument(file) -> onNavigateToDocumentViewer(item.path)
                                        else -> FileUtils.openFile(context, file)
                                    }
                                }
                            },
                            onUnpin = { item -> viewModel.unpinItem(item.path) }
                        )
                    }
                }

                // ── Dynamic Reorderable Sections (Default: TOOLS, STORAGE, CATEGORIES, QUICK_ACCESS) ──
                homeSections.forEach { sectionKey ->
                    when (sectionKey) {
                        "TOOLS" -> {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Tools",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.weight(1f))
                                    TextButton(
                                        onClick = onNavigateToAllTools,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "View All",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                PdfToolsSection(
                                    subscriptionState = subscriptionState,
                                    onImageEditorClick = { showEditorStartDialog = true },
                                    onImgToPdfClick = { imagePickerLauncher.launch("image/*") },
                                    onScanPdfClick = { launchScanPdf() },
                                    onWordToPdfClick = {
                                        if (subscriptionState.isToolUnlocked(AppTool.WORD_TO_PDF)) {
                                            onNavigateToDocToPdf("word")
                                        } else {
                                            lockedToolForSheet = AppTool.WORD_TO_PDF
                                        }
                                    },
                                    onDocxToPdfClick = {
                                        if (subscriptionState.isToolUnlocked(AppTool.DOCX_TO_PDF)) {
                                            onNavigateToDocToPdf("docx")
                                        } else {
                                            lockedToolForSheet = AppTool.DOCX_TO_PDF
                                        }
                                    },
                                    onMergePdfClick = {
                                        if (subscriptionState.isToolUnlocked(AppTool.PDF_MERGE)) {
                                            onNavigateToPdfMerge()
                                        } else {
                                            lockedToolForSheet = AppTool.PDF_MERGE
                                        }
                                    },
                                    onCompressClick = {
                                        if (subscriptionState.isToolUnlocked(AppTool.IMAGE_COMPRESS)) {
                                            onNavigateToImageCompress()
                                        } else {
                                            lockedToolForSheet = AppTool.IMAGE_COMPRESS
                                        }
                                    },
                                    onBarcodeScannerClick = onNavigateToBarcodeScanner,
                                    onPdfEditorClick = {
                                        if (subscriptionState.isToolUnlocked(AppTool.PDF_EDITOR)) {
                                            onNavigateToUtilityTool(AppTool.PDF_EDITOR.id)
                                        } else {
                                            lockedToolForSheet = AppTool.PDF_EDITOR
                                        }
                                    },
                                    onPdfCompressClick = {
                                        if (subscriptionState.isToolUnlocked(AppTool.PDF_COMPRESSOR)) {
                                            onNavigateToUtilityTool(AppTool.PDF_COMPRESSOR.id)
                                        } else {
                                            lockedToolForSheet = AppTool.PDF_COMPRESSOR
                                        }
                                    },
                                    onWatermarkClick = {
                                        if (subscriptionState.isToolUnlocked(AppTool.IMAGE_WATERMARK)) {
                                            onNavigateToUtilityTool(AppTool.IMAGE_WATERMARK.id)
                                        } else {
                                            lockedToolForSheet = AppTool.IMAGE_WATERMARK
                                        }
                                    },
                                    onVideoToMp3Click = {
                                        if (subscriptionState.isToolUnlocked(AppTool.VIDEO_TO_MP3)) {
                                            onNavigateToUtilityTool(AppTool.VIDEO_TO_MP3.id)
                                        } else {
                                            lockedToolForSheet = AppTool.VIDEO_TO_MP3
                                        }
                                    }
                                )
                            }
                        }

                        "STORAGE" -> {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Storage",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.weight(1f))
                                    TextButton(
                                        onClick = onNavigateToStorageAnalysis,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Icon(Icons.Rounded.PieChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Analyze",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                StorageSection(
                                    storageInfo = uiState.storageInfo,
                                    devices = uiState.devices,
                                    isVaultHidden = securityConfig.privateVaultHiddenFromHome,
                                    onInternalClick = { onNavigateToBrowser(viewModel.getInternalStoragePath()) },
                                    onSdCardClick = { path ->
                                        if (path.isNotEmpty()) {
                                            onNavigateToBrowser(path)
                                        } else {
                                            Toast.makeText(context, "No external storage connected", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onCloudClick = { showCloudDialog = true },
                                    onPrivateVaultClick = onNavigateToPrivateStorage
                                )
                            }
                        }

                        "CATEGORIES" -> {
                            Column {
                                Text(
                                    text = "Categories",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                CategoriesGrid(
                                    categoryCounts = uiState.categoryCounts,
                                    onCategoryClick = { category ->
                                        when (category) {
                                            FileCategory.DOWNLOADS -> {
                                                val dir = File(viewModel.getDownloadsPath())
                                                if (!dir.exists()) dir.mkdirs()
                                                onNavigateToBrowser(dir.absolutePath)
                                            }
                                            else -> onNavigateToCategory(category.name)
                                        }
                                    }
                                )
                            }
                        }

                        "QUICK_ACCESS" -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                val themeStyle = LocalThemeStyle.current
                                val recentTint = resolveTileColor(themeStyle, 0, MaterialTheme.colorScheme.primary)
                                val trashTint = resolveTileColor(themeStyle, 1, MaterialTheme.colorScheme.error)
                                val transferTint = resolveTileColor(themeStyle, 2, Color(0xFF00897B))
                                val analyzeTint = resolveTileColor(themeStyle, 3, Color(0xFF8E24AA))
                                Text(
                                    text = "Quick Access",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    QuickAccessTile(
                                        icon = Icons.Default.AccessTime,
                                        iconTint = recentTint,
                                        title = "Recent Files",
                                        subtitle = "View recent activity",
                                        onClick = onNavigateToRecentFiles,
                                        modifier = Modifier.weight(1f)
                                    )

                                    QuickAccessTile(
                                        icon = Icons.Default.Delete,
                                        iconTint = trashTint,
                                        title = "Trash",
                                        subtitle = "Restore or empty",
                                        onClick = onNavigateToTrash,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    QuickAccessTile(
                                        icon = Icons.Rounded.SwapHoriz,
                                        iconTint = transferTint,
                                        title = "Share Files",
                                        subtitle = "Filate P2P direct share",
                                        onClick = onNavigateToLocalTransfer,
                                        modifier = Modifier.weight(1f)
                                    )

                                        QuickAccessTile(
                                        icon = Icons.Rounded.PieChart,
                                        iconTint = analyzeTint,
                                        title = "Storage Analysis",
                                        subtitle = "Folders & large files",
                                        onClick = onNavigateToStorageAnalysis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showHomeLayoutSheet) {
        HomeLayoutEditorSheet(
            currentSections = homeSections,
            onSaveSections = { newSections ->
                scope.launch { themePreferences.updateHomeSections(newSections) }
            },
            onResetDefault = {
                scope.launch { themePreferences.updateHomeSections(ThemePreferences.DEFAULT_HOME_SECTIONS) }
            },
            onDismiss = { showHomeLayoutSheet = false }
        )
    }

    if (showWordPickerDialog) {
        com.chiezy.filemanager.ui.components.InAppDocumentPickerDialog(
            title = "Select Word File (.doc)",
            allowedExtensions = setOf("doc", "rtf"),
            onDismiss = { showWordPickerDialog = false },
            onFileSelected = { file ->
                showWordPickerDialog = false
                scope.launch {
                    isConvertingPdf = true
                    try {
                        val docsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
                        if (!docsDir.exists()) docsDir.mkdirs()
                        val outPdf = File(docsDir, "${file.nameWithoutExtension}_${System.currentTimeMillis()}.pdf")
                        val result = DocumentToPdfConverter.convertWordDocToPdf(context, android.net.Uri.fromFile(file), outPdf)
                        result.onSuccess { pdfFile ->
                            Toast.makeText(context, "Word converted: ${pdfFile.name}", Toast.LENGTH_LONG).show()
                            onNavigateToPdfViewer(pdfFile.absolutePath)
                        }.onFailure { err ->
                            Toast.makeText(context, "Conversion failed: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                        }
                    } finally {
                        isConvertingPdf = false
                    }
                }
            }
        )
    }

    if (showDocxPickerDialog) {
        com.chiezy.filemanager.ui.components.InAppDocumentPickerDialog(
            title = "Select DOCX File (.docx)",
            allowedExtensions = setOf("docx"),
            onDismiss = { showDocxPickerDialog = false },
            onFileSelected = { file ->
                showDocxPickerDialog = false
                scope.launch {
                    isConvertingPdf = true
                    try {
                        val docsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
                        if (!docsDir.exists()) docsDir.mkdirs()
                        val outPdf = File(docsDir, "${file.nameWithoutExtension}_${System.currentTimeMillis()}.pdf")
                        val result = DocumentToPdfConverter.convertDocxToPdf(context, android.net.Uri.fromFile(file), outPdf)
                        result.onSuccess { pdfFile ->
                            Toast.makeText(context, "DOCX converted: ${pdfFile.name}", Toast.LENGTH_LONG).show()
                            onNavigateToPdfViewer(pdfFile.absolutePath)
                        }.onFailure { err ->
                            Toast.makeText(context, "Conversion failed: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                        }
                    } finally {
                        isConvertingPdf = false
                    }
                }
            }
        )
    }

    // Multi-Shot Camera Collector Dialog (keeps collecting photos until user taps Done)
    if (showCameraBatchDialog) {
        AlertDialog(
            onDismissRequest = {
                showCameraBatchDialog = false
                cameraBatch.clear()
            },
            title = {
                Text(
                    text = "${cameraBatch.size} Photo${if (cameraBatch.size == 1) "" else "s"} Captured",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Tap Add More to take another photo, or Done to open them in the PDF editor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(cameraBatch) { idx, file ->
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.Black)
                            ) {
                                AsyncImage(
                                    model = file,
                                    contentDescription = "Captured ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                IconButton(
                                    onClick = { cameraBatch.removeAt(idx) },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(22.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                    Button(
                        onClick = { triggerCameraSnap() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Add More")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val added = cameraBatch.map { ScannedPage(it) }
                        cameraBatch.clear()
                        showCameraBatchDialog = false
                        scannedPages.addAll(added)
                        if (!showScannerDialog) isStudioScanMode = true
                        showScannerDialog = true
                    },
                    enabled = cameraBatch.isNotEmpty()
                ) {
                    Text("Done")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showCameraBatchDialog = false
                        cameraBatch.clear()
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Full-Featured PDF Studio Dialog (for both Image-to-PDF & Scan PDF)
    if (showScannerDialog) {
        com.chiezy.filemanager.ui.components.PdfStudioDialog(
            title = if (isStudioScanMode) "Document Scanner" else "Image to PDF Studio",
            pages = scannedPages,
            defaultFileName = if (isStudioScanMode) "Scanned_${System.currentTimeMillis()}" else "Images_${System.currentTimeMillis()}",
            defaultFilter = ScanFilter.ORIGINAL,
            onAddImagesClick = { imagePickerLauncher.launch("image/*") },
            onTakePhotoClick = { launchScanPdf() },
            onDismiss = {
                showScannerDialog = false
                scannedPages.clear()
            },
            onExportPdf = { pagesToConvert, outName, outputDir, globalFilter, pageSize, margin ->
                showScannerDialog = false
                scannedPages.clear()
                scope.launch {
                    isConvertingPdf = true
                    try {
                        if (!outputDir.exists()) outputDir.mkdirs()
                        val safeName = if (outName.endsWith(".pdf", ignoreCase = true)) outName else "$outName.pdf"
                        val outPdf = File(outputDir, safeName)
                        val result = ImageToPdfConverter.convertScannedPagesToPdf(
                            context = context,
                            pages = pagesToConvert,
                            outputPdfFile = outPdf,
                            filter = globalFilter,
                            pageSize = pageSize,
                            margin = margin
                        )
                        result.onSuccess { pdfFile ->
                            Toast.makeText(context, "PDF saved: ${pdfFile.name}", Toast.LENGTH_LONG).show()
                            onNavigateToPdfViewer(pdfFile.absolutePath)
                        }.onFailure { err ->
                            Toast.makeText(context, "PDF creation failed: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                        }
                    } finally {
                        isConvertingPdf = false
                    }
                }
            }
        )
    }

    if (isConvertingPdf) {
        AlertDialog(
            onDismissRequest = {},
            icon = {
                CircularProgressIndicator(modifier = Modifier.size(36.dp))
            },
            title = { Text("Converting Images to PDF", fontWeight = FontWeight.Bold) },
            text = { Text("Creating your PDF document. Please wait...") },
            confirmButton = {}
        )
    }

    if (showCloudDialog) {
        AlertDialog(
            onDismissRequest = { showCloudDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Cloud,
                    contentDescription = null,
                    tint = Color(0xFF0288D1),
                    modifier = Modifier.size(36.dp)
                )
            },
            title = { Text("Cloud Storage", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Connect or launch your preferred cloud drive to sync and access online files:",
                        style = MaterialTheme.typography.bodyMedium
                    )

                    fun launchCloud(pkg: String, webFallback: String) {
                        showCloudDialog = false
                        val intent = context.packageManager.getLaunchIntentForPackage(pkg)
                        if (intent != null) {
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        } else {
                            try {
                                val marketIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=$pkg")).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(marketIntent)
                            } catch (_: Exception) {
                                val webIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(webFallback)).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(webIntent)
                            }
                        }
                    }

                    CloudServiceTile(
                        name = "Google Drive",
                        packageName = "com.google.android.apps.docs",
                        onLaunch = { pkg ->
                            launchCloud(pkg, "https://drive.google.com")
                        }
                    )

                    CloudServiceTile(
                        name = "Microsoft OneDrive",
                        packageName = "com.microsoft.skydrive",
                        onLaunch = { pkg ->
                            launchCloud(pkg, "https://onedrive.live.com")
                        }
                    )

                    CloudServiceTile(
                        name = "Dropbox",
                        packageName = "com.dropbox.android",
                        onLaunch = { pkg ->
                            launchCloud(pkg, "https://www.dropbox.com")
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showCloudDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showEditorStartDialog) {
        AlertDialog(
            onDismissRequest = { showEditorStartDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
            },
            title = { Text("Image Editor", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Start by choosing an existing photo or create on a blank white canvas:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = {
                            showEditorStartDialog = false
                            imageEditorPickerLauncher.launch("image/*")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pick Photo from Device")
                    }
                    androidx.compose.material3.OutlinedButton(
                        onClick = {
                            showEditorStartDialog = false
                            onNavigateToImageEditor("blank:1080:1080:#FFFFFF")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Blank White Canvas (1:1)")
                    }
                    androidx.compose.material3.OutlinedButton(
                        onClick = {
                            showEditorStartDialog = false
                            onNavigateToImageEditor("blank:1080:1920:#FFFFFF")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Blank White Canvas (9:16 Story)")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showEditorStartDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showHomeLayoutSheet) {
        HomeLayoutEditorSheet(
            currentSections = homeSections,
            onSaveSections = { newSections ->
                scope.launch { themePreferences.updateHomeSections(newSections) }
            },
            onResetDefault = {
                scope.launch { themePreferences.updateHomeSections(ThemePreferences.DEFAULT_HOME_SECTIONS) }
            },
            onDismiss = { showHomeLayoutSheet = false }
        )
    }

    lockedToolForSheet?.let { tool ->
        val priceText = toolProducts[tool]?.oneTimePurchaseOfferDetails?.formattedPrice
        ToolUnlockSheet(
            tool = tool,
            toolPriceText = priceText,
            onPurchaseTool = {
                val activity = context as? android.app.Activity
                if (activity != null) {
                    BillingManager.launchToolPurchase(activity, tool)
                }
                lockedToolForSheet = null
            },
            onGoPro = {
                lockedToolForSheet = null
                onNavigateToPremium()
            },
            onDismiss = { lockedToolForSheet = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeLayoutEditorSheet(
    currentSections: List<String>,
    onSaveSections: (List<String>) -> Unit,
    onResetDefault: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sectionsList = remember(currentSections) { currentSections.toMutableStateList() }

    val sectionLabels = remember {
        mapOf(
            "TOOLS" to "Tools Grid (4x2 Quick Tools)",
            "STORAGE" to "Storage Cards (Internal, SD, Vault)",
            "CATEGORIES" to "Categories Grid (Images, Video, Doc, etc)",
            "QUICK_ACCESS" to "Quick Access Shortcuts (Recents, Trash, Share)"
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Customize Home Layout", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Reorder home screen sections", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = {
                    onResetDefault()
                    onDismiss()
                }) {
                    Text("Reset Default")
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(sectionsList, key = { idx, item -> "${idx}_$item" }) { idx, sectionKey ->
                    val label = sectionLabels[sectionKey] ?: sectionKey
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                IconButton(
                                    onClick = {
                                        if (idx > 0) {
                                            val tmp = sectionsList[idx]
                                            sectionsList[idx] = sectionsList[idx - 1]
                                            sectionsList[idx - 1] = tmp
                                        }
                                    },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move Up", modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = {
                                        if (idx < sectionsList.lastIndex) {
                                            val tmp = sectionsList[idx]
                                            sectionsList[idx] = sectionsList[idx + 1]
                                            sectionsList[idx + 1] = tmp
                                        }
                                    },
                                    enabled = idx < sectionsList.lastIndex,
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move Down", modifier = Modifier.size(16.dp))
                                }
                            }

                            Spacer(Modifier.width(10.dp))

                            Text(
                                text = "${idx + 1}. $label",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    onSaveSections(sectionsList.toList())
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Save Layout", fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun resolveTileColor(
    themeStyle: ThemeStyle,
    index: Int,
    classicFallback: Color
): Color {
    return if (themeStyle.designerTheme != DesignerTheme.CLASSIC && themeStyle.tileColors.isNotEmpty()) {
        themeStyle.tileColors[index % themeStyle.tileColors.size]
    } else {
        classicFallback
    }
}

// ──────────────── Pinned Horizontal Row ────────────────

@Composable
private fun PinnedRow(
    items: List<FileItem>,
    onItemClick: (FileItem) -> Unit,
    onUnpin: (FileItem) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 2.dp)
    ) {
        itemsIndexed(items, key = { _, item -> item.path }) { index, item ->
            PinnedItemCard(
                item = item,
                index = index,
                onClick = { onItemClick(item) },
                onUnpin = { onUnpin(item) }
            )
        }
    }
}

@Composable
private fun PinnedItemCard(
    item: FileItem,
    index: Int = 0,
    onClick: () -> Unit,
    onUnpin: () -> Unit
) {
    val themeStyle = LocalThemeStyle.current
    val accentTint = resolveTileColor(themeStyle, index, MaterialTheme.colorScheme.primary)
    val isProTheme = themeStyle.designerTheme != DesignerTheme.CLASSIC

    Card(
        modifier = Modifier
            .width(115.dp)
            .clip(themeStyle.tileShape)
            .clickable(onClick = onClick),
        shape = themeStyle.tileShape,
        border = BorderStroke(themeStyle.cardBorderWidth, themeStyle.bevelBorderBrush(accentTint)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            ThemeTileOrnament(
                ornament = themeStyle.ornamentType,
                tint = accentTint,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 4.dp, top = 4.dp)
                    .size(28.dp)
                    .graphicsLayer { scaleX = -1f }
            )

            // Unpin button
            IconButton(
                onClick = onUnpin,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(24.dp)
                    .padding(2.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Unpin",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(14.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(themeStyle.iconContainerShape)
                        .background(
                            if (isProTheme) accentTint.copy(alpha = 0.10f) else Color.Transparent,
                            themeStyle.iconContainerShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    FileThumbnail(
                        item = item,
                        size = 46.dp,
                        showBackground = false
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

// ──────────────── Cloud Service Launcher Tile ────────────────

@Composable
private fun CloudServiceTile(
    name: String,
    packageName: String,
    onLaunch: (String) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onLaunch(packageName) },
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Cloud,
                contentDescription = null,
                tint = Color(0xFF0288D1),
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

// ──────────────── Categories Grid ────────────────

@Composable
private fun CategoriesGrid(
    categoryCounts: Map<FileCategory, com.chiezy.filemanager.data.model.CategoryCount>,
    onCategoryClick: (FileCategory) -> Unit
) {
    val themeStyle = LocalThemeStyle.current
    val categories = remember {
        listOf(
            CategoryUiItem(FileCategory.IMAGES, "Images", Icons.Default.Image, Color(0xFF4CAF50)),
            CategoryUiItem(FileCategory.VIDEOS, "Videos", Icons.Default.Videocam, Color(0xFFE91E63)),
            CategoryUiItem(FileCategory.AUDIO, "Audio", Icons.Default.Headphones, Color(0xFF9C27B0)),
            CategoryUiItem(FileCategory.DOCUMENTS, "Documents", Icons.Default.Description, Color(0xFF2196F3)),
            CategoryUiItem(FileCategory.DOWNLOADS, "Downloads", Icons.Default.Download, Color(0xFFFF9800)),
            CategoryUiItem(FileCategory.ARCHIVES, "Archives", Icons.Default.FolderZip, Color(0xFF009688))
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        categories.chunked(3).forEachIndexed { rowIndex, rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEachIndexed { colIndex, item ->
                    val globalIndex = rowIndex * 3 + colIndex
                    val count = categoryCounts[item.category]?.count ?: 0
                    val accentColor = resolveTileColor(themeStyle, globalIndex, item.color)
                    CategoryCard(
                        item = item,
                        accentColor = accentColor,
                        count = count,
                        onClick = { onCategoryClick(item.category) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

private data class CategoryUiItem(
    val category: FileCategory,
    val title: String,
    val icon: ImageVector,
    val color: Color
)

@Composable
private fun CategoryCard(
    item: CategoryUiItem,
    accentColor: Color,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeStyle = LocalThemeStyle.current
    val isProTheme = themeStyle.designerTheme != DesignerTheme.CLASSIC

    Card(
        modifier = modifier
            .clip(themeStyle.tileShape)
            .clickable(onClick = onClick),
        shape = themeStyle.tileShape,
        border = BorderStroke(themeStyle.cardBorderWidth, themeStyle.bevelBorderBrush(accentColor)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            ThemeTileOrnament(
                ornament = themeStyle.ornamentType,
                tint = accentColor,
                modifier = Modifier.matchParentSize()
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ThemedIconBadgeFrame(
                    theme = themeStyle.designerTheme,
                    accentColor = accentColor,
                    modifier = Modifier.size(46.dp)
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.title,
                        tint = accentColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$count files",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ──────────────── Storage Section (2x2 Grid) ────────────────

@Composable
private fun StorageSection(
    storageInfo: StorageInfo,
    devices: List<StorageDevice>,
    isVaultHidden: Boolean = false,
    onInternalClick: () -> Unit,
    onSdCardClick: (String) -> Unit,
    onCloudClick: () -> Unit,
    onPrivateVaultClick: () -> Unit
) {
    val themeStyle = LocalThemeStyle.current
    val externals = devices.filter { it.isRemovable }

    val internalTint = resolveTileColor(themeStyle, 0, MaterialTheme.colorScheme.primary)
    val externalTint = resolveTileColor(themeStyle, 1, Color(0xFFFF9800))
    val usbTint = resolveTileColor(themeStyle, 2, Color(0xFF10B981))
    val cloudTint = resolveTileColor(themeStyle, 3, Color(0xFF0288D1))
    val vaultTint = resolveTileColor(themeStyle, 4, MaterialTheme.colorScheme.error)

    data class StorageSlot(
        val icon: ImageVector,
        val tint: Color,
        val title: String,
        val subtitle: String,
        val onClick: () -> Unit
    )

    val slots = buildList {
        add(
            StorageSlot(
                icon = Icons.Default.PhoneAndroid,
                tint = internalTint,
                title = "Internal Storage",
                subtitle = if (storageInfo.totalBytes > 0) "${storageInfo.freeFormatted} free" else "/storage/emulated/0",
                onClick = onInternalClick
            )
        )
        if (externals.isEmpty()) {
            add(
                StorageSlot(
                    icon = Icons.Default.SdCard,
                    tint = externalTint,
                    title = "SD / USB Drive",
                    subtitle = "Not connected",
                    onClick = { onSdCardClick("") }
                )
            )
        } else {
            externals.forEach { ext ->
                val isUsb = ext.kind == StorageVolumeKind.USB_DRIVE
                add(
                    StorageSlot(
                        icon = if (isUsb) Icons.Default.Build else Icons.Default.SdCard,
                        tint = if (isUsb) usbTint else externalTint,
                        title = ext.name,
                        subtitle = "${ext.storageInfo.freeFormatted} free",
                        onClick = { onSdCardClick(ext.path) }
                    )
                )
            }
        }
        add(
            StorageSlot(
                icon = Icons.Default.Cloud,
                tint = cloudTint,
                title = "Cloud Storage",
                subtitle = "Google Drive...",
                onClick = onCloudClick
            )
        )
        if (!isVaultHidden) {
            add(
                StorageSlot(
                    icon = Icons.Default.Shield,
                    tint = vaultTint,
                    title = "Private Vault",
                    subtitle = "Encrypted Vault",
                    onClick = onPrivateVaultClick
                )
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        slots.chunked(2).forEach { rowSlots ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowSlots.forEach { slot ->
                    StorageGridTile(
                        icon = slot.icon,
                        iconTint = slot.tint,
                        title = slot.title,
                        subtitle = slot.subtitle,
                        onClick = slot.onClick,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowSlots.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun StorageGridTile(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ThemedHorizontalTile(
        icon = icon,
        iconTint = iconTint,
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
private fun QuickAccessTile(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ThemedHorizontalTile(
        icon = icon,
        iconTint = iconTint,
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
private fun ThemedHorizontalTile(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeStyle = LocalThemeStyle.current
    val isProTheme = themeStyle.designerTheme != DesignerTheme.CLASSIC

    Card(
        modifier = modifier
            .clip(themeStyle.tileShape)
            .clickable(onClick = onClick),
        shape = themeStyle.tileShape,
        border = BorderStroke(themeStyle.cardBorderWidth, themeStyle.bevelBorderBrush(iconTint)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            ThemeTileOrnament(
                ornament = themeStyle.ornamentType,
                tint = iconTint,
                modifier = Modifier.matchParentSize()
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ThemedIconBadgeFrame(
                    theme = themeStyle.designerTheme,
                    accentColor = iconTint,
                    modifier = Modifier.size(42.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

// ──────────────── Tools Grid (4 per row, important tools only) ────────────────

@Composable
private fun PdfToolsSection(
    subscriptionState: SubscriptionState,
    onImageEditorClick: () -> Unit,
    onImgToPdfClick: () -> Unit,
    onScanPdfClick: () -> Unit,
    onWordToPdfClick: () -> Unit,
    onDocxToPdfClick: () -> Unit,
    onMergePdfClick: () -> Unit,
    onCompressClick: () -> Unit,
    onBarcodeScannerClick: () -> Unit,
    onPdfEditorClick: () -> Unit,
    onPdfCompressClick: () -> Unit,
    onWatermarkClick: () -> Unit,
    onVideoToMp3Click: () -> Unit
) {
    val themeStyle = LocalThemeStyle.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Row 1 (4 tools)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompactPdfToolTile(
                icon = Icons.Default.PictureAsPdf,
                iconTint = resolveTileColor(themeStyle, 0, Color(0xFFE53935)),
                title = "Img to PDF",
                isLocked = false,
                onClick = onImgToPdfClick,
                modifier = Modifier.weight(1f)
            )
            CompactPdfToolTile(
                icon = Icons.Default.DocumentScanner,
                iconTint = resolveTileColor(themeStyle, 1, Color(0xFF1E88E5)),
                title = "Scan PDF",
                isLocked = false,
                onClick = onScanPdfClick,
                modifier = Modifier.weight(1f)
            )
            CompactPdfToolTile(
                icon = Icons.Default.Edit,
                iconTint = resolveTileColor(themeStyle, 2, Color(0xFF8E24AA)),
                title = "Img Editor",
                isLocked = false,
                onClick = onImageEditorClick,
                modifier = Modifier.weight(1f)
            )
            CompactPdfToolTile(
                icon = Icons.Default.Description,
                iconTint = resolveTileColor(themeStyle, 3, Color(0xFF2B579A)),
                title = "Word to PDF",
                isLocked = !subscriptionState.isToolUnlocked(AppTool.WORD_TO_PDF),
                onClick = onWordToPdfClick,
                modifier = Modifier.weight(1f)
            )
        }

        // Row 2 (4 tools)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompactPdfToolTile(
                icon = Icons.Default.Description,
                iconTint = resolveTileColor(themeStyle, 4, Color(0xFF00897B)),
                title = "DOCX to PDF",
                isLocked = !subscriptionState.isToolUnlocked(AppTool.DOCX_TO_PDF),
                onClick = onDocxToPdfClick,
                modifier = Modifier.weight(1f)
            )
            CompactPdfToolTile(
                icon = Icons.Default.PictureAsPdf,
                iconTint = resolveTileColor(themeStyle, 5, Color(0xFFD81B60)),
                title = "Merge PDF",
                isLocked = !subscriptionState.isToolUnlocked(AppTool.PDF_MERGE),
                onClick = onMergePdfClick,
                modifier = Modifier.weight(1f)
            )
            CompactPdfToolTile(
                icon = Icons.Default.Image,
                iconTint = resolveTileColor(themeStyle, 0, Color(0xFF43A047)),
                title = "Compress",
                isLocked = !subscriptionState.isToolUnlocked(AppTool.IMAGE_COMPRESS),
                onClick = onCompressClick,
                modifier = Modifier.weight(1f)
            )
            CompactPdfToolTile(
                icon = Icons.Rounded.QrCodeScanner,
                iconTint = resolveTileColor(themeStyle, 1, Color(0xFFFB8C00)),
                title = "QR Scanner",
                isLocked = false,
                onClick = onBarcodeScannerClick,
                modifier = Modifier.weight(1f)
            )
        }

        // Row 3 (4 tools — 4x3 flagship grid)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompactPdfToolTile(
                icon = Icons.Rounded.AutoFixHigh,
                iconTint = resolveTileColor(themeStyle, 2, Color(0xFFEC4899)),
                title = "PDF Editor",
                isLocked = !subscriptionState.isToolUnlocked(AppTool.PDF_EDITOR),
                onClick = onPdfEditorClick,
                modifier = Modifier.weight(1f)
            )
            CompactPdfToolTile(
                icon = Icons.Rounded.Compress,
                iconTint = resolveTileColor(themeStyle, 3, Color(0xFF10B981)),
                title = "PDF Size",
                isLocked = !subscriptionState.isToolUnlocked(AppTool.PDF_COMPRESSOR),
                onClick = onPdfCompressClick,
                modifier = Modifier.weight(1f)
            )
            CompactPdfToolTile(
                icon = Icons.Rounded.BrandingWatermark,
                iconTint = resolveTileColor(themeStyle, 4, Color(0xFF8B5CF6)),
                title = "Watermark",
                isLocked = !subscriptionState.isToolUnlocked(AppTool.IMAGE_WATERMARK),
                onClick = onWatermarkClick,
                modifier = Modifier.weight(1f)
            )
            CompactPdfToolTile(
                icon = Icons.Rounded.Headphones,
                iconTint = resolveTileColor(themeStyle, 5, Color(0xFFD81B60)),
                title = "Video to MP3",
                isLocked = !subscriptionState.isToolUnlocked(AppTool.VIDEO_TO_MP3),
                onClick = onVideoToMp3Click,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CompactPdfToolTile(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    isLocked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeStyle = LocalThemeStyle.current
    val isProTheme = themeStyle.designerTheme != DesignerTheme.CLASSIC
    Surface(
        onClick = onClick,
        shape = themeStyle.tileShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            themeStyle.cardBorderWidth,
            themeStyle.bevelBorderBrush(iconTint)
        ),
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            ThemeTileOrnament(
                ornament = themeStyle.ornamentType,
                tint = iconTint,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 3.dp, top = 3.dp)
                    .size(26.dp)
                    .graphicsLayer { scaleX = -1f }
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(themeStyle.iconContainerShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    iconTint.copy(alpha = if (isProTheme) 0.28f else 0.15f),
                                    iconTint.copy(alpha = 0.09f)
                                )
                            ),
                            themeStyle.iconContainerShape
                        )
                        .then(
                            if (isProTheme) {
                                Modifier.border(
                                    width = 0.9.dp,
                                    color = iconTint.copy(alpha = 0.45f),
                                    shape = themeStyle.iconContainerShape
                                )
                            } else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
            if (isLocked) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFD4AF37),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(18.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Pro",
                            tint = Color.Black,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun resolveUriDisplayName(context: android.content.Context, uri: android.net.Uri): String? {
    return try {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: uri.lastPathSegment
    } catch (_: Exception) {
        uri.lastPathSegment
    }
}
