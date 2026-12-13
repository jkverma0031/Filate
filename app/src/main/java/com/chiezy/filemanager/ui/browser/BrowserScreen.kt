package com.chiezy.filemanager.ui.browser

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.chiezy.filemanager.data.datastore.ThemePreferences
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import com.chiezy.filemanager.ui.theme.shortListStretch
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chiezy.filemanager.data.model.FileItem
import com.chiezy.filemanager.data.model.ZipEntryItem
import com.chiezy.filemanager.ui.components.Breadcrumbs
import com.chiezy.filemanager.ui.components.FileItemGrid
import com.chiezy.filemanager.ui.components.FileItemRow
import com.chiezy.filemanager.ui.components.FileThumbnail
import com.chiezy.filemanager.ui.components.PasteBar
import com.chiezy.filemanager.ui.components.SelectionBottomBar
import com.chiezy.filemanager.ui.components.SelectionTopBar
import com.chiezy.filemanager.ui.components.SortMenu
import com.chiezy.filemanager.ui.components.dragSelectGrid
import com.chiezy.filemanager.ui.components.dragSelectList
import com.chiezy.filemanager.util.FileCategory
import com.chiezy.filemanager.util.FileUtils
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    initialPath: String,
    isZip: Boolean = false,
    categoryName: String? = null,
    onNavigateBack: () -> Unit = {},
    onNavigateToBrowser: (String, Boolean) -> Unit = { _, _ -> },
    onNavigateToImageViewer: (String, Int) -> Unit = { _, _ -> },
    onNavigateToVideoPlayer: (String) -> Unit = {},
    onNavigateToAudioPlayer: (String, Int) -> Unit = { _, _ -> },
    onNavigateToPdfViewer: (String) -> Unit = {},
    onNavigateToDocumentViewer: (String) -> Unit = {},
    onNavigateToApkInstaller: (String) -> Unit = {},
    onNavigateToSearch: () -> Unit = {},
    viewModel: BrowserViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pinnedPaths by viewModel.pinnedPaths.collectAsStateWithLifecycle()

    var showFabMenu by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showCompressDialog by remember { mutableStateOf(false) }
    var showPropertiesDialog by remember { mutableStateOf(false) }
    var showZipPasswordDialog by remember { mutableStateOf(false) }
    var isMovingToVault by remember { mutableStateOf(false) }
    var showExtractZipDialog by remember { mutableStateOf(false) }
    var extractTargetFile by remember { mutableStateOf<File?>(null) }
    var extractFolderName by remember { mutableStateOf("") }
    var extractDestParentDir by remember { mutableStateOf<File?>(null) }
    var extractZipIsEncrypted by remember { mutableStateOf(false) }
    var extractZipPassword by remember { mutableStateOf("") }
    var showExtractFolderPicker by remember { mutableStateOf(false) }
    var extractedSuccessDir by remember { mutableStateOf<File?>(null) }

    var newFolderName by remember { mutableStateOf("") }
    var newFileName by remember { mutableStateOf("") }
    var renameTextFieldValue by remember { mutableStateOf(TextFieldValue("")) }
    var zipArchiveName by remember { mutableStateOf("") }
    var compressDestDir by remember { mutableStateOf<File?>(null) }
    var showCompressFolderPicker by remember { mutableStateOf(false) }
    var propertiesMap by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    fun openExtractSetup(zip: File) {
        extractTargetFile = zip
        extractFolderName = zip.nameWithoutExtension
        extractDestParentDir = zip.parentFile ?: android.os.Environment.getExternalStorageDirectory()
        extractZipPassword = ""
        extractZipIsEncrypted = false
        showExtractZipDialog = true
        scope.launch {
            extractZipIsEncrypted = viewModel.isZipEncrypted(zip)
        }
    }

    var hasInitialized by androidx.compose.runtime.saveable.rememberSaveable(initialPath, isZip, categoryName) {
        mutableStateOf(false)
    }

    LaunchedEffect(initialPath, isZip, categoryName) {
        if (hasInitialized) return@LaunchedEffect
        hasInitialized = true
        viewModel.setRootBoundary(initialPath)
        kotlinx.coroutines.delay(240L)
        if (!categoryName.isNullOrEmpty()) {
            try {
                val cat = FileCategory.valueOf(categoryName)
                viewModel.loadCategory(cat)
            } catch (e: Exception) {
                viewModel.loadDirectory(initialPath)
            }
        } else if (isZip) {
            val file = File(initialPath)
            viewModel.openZipArchive(file)
        } else {
            viewModel.loadDirectory(initialPath)
        }
    }

    LaunchedEffect(uiState.zipPasswordRequired) {
        if (uiState.zipPasswordRequired) {
            showZipPasswordDialog = true
        }
    }

    // ── Global Rule #1: Hardware Back Button Priority Stack ──
    BackHandler(enabled = true) {
        when {
            // Priority 1: Dismiss open dialogs / sheets
            showFabMenu -> showFabMenu = false
            showNewFolderDialog -> showNewFolderDialog = false
            showNewFileDialog -> showNewFileDialog = false
            showDeleteConfirmDialog -> showDeleteConfirmDialog = false
            showRenameDialog -> showRenameDialog = false
            showCompressDialog -> showCompressDialog = false
            showPropertiesDialog -> showPropertiesDialog = false
            showZipPasswordDialog -> showZipPasswordDialog = false

            // Priority 2: Exit multi-select mode
            uiState.isSelectMode -> viewModel.clearSelection()

            // Priority 3: Step up inside virtual ZIP archive or exit ZIP
            uiState.isZipMode -> {
                val handled = viewModel.navigateUpZip()
                if (!handled) onNavigateBack()
            }

            // Priority 4: Step up inside category folder or exit category
            uiState.category != null -> {
                val handled = viewModel.navigateUpCategory()
                if (!handled) onNavigateBack()
            }

            // Priority 5: Navigate up one parent directory
            viewModel.canNavigateUp() -> {
                viewModel.getParentPath()?.let { viewModel.loadDirectory(it) }
            }

            // Priority 6: Return to Home / exit
            else -> onNavigateBack()
        }
    }

    val selectedZipFile = remember(uiState.selectedPaths) {
        if (uiState.selectedPaths.size == 1) {
            val f = File(uiState.selectedPaths.first())
            if (FileUtils.isZipFile(f)) f else null
        } else null
    }

    Scaffold(
        topBar = {
            if (uiState.isSelectMode) {
                SelectionTopBar(
                    selectedCount = uiState.selectedPaths.size,
                    isAllSelected = uiState.selectedPaths.size == if (uiState.isZipMode) uiState.zipEntries.size else uiState.files.size,
                    onSelectAllClick = {
                        val total = if (uiState.isZipMode) uiState.zipEntries.size else uiState.files.size
                        if (uiState.selectedPaths.size == total) {
                            viewModel.clearSelection()
                        } else {
                            viewModel.selectAll()
                        }
                    },
                    onCloseClick = { viewModel.clearSelection() },
                    onExtractClick = if (selectedZipFile != null) {
                        { openExtractSetup(selectedZipFile) }
                    } else null
                )
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TopAppBar(
                        title = {
                            val effectivePath = uiState.currentPath.ifEmpty { initialPath }
                            val internalRoot = remember { android.os.Environment.getExternalStorageDirectory().absolutePath }
                            Text(
                                text = when {
                                    uiState.isZipMode -> uiState.zipFile?.name ?: "ZIP Archive"
                                    uiState.category != null -> uiState.categoryFolderName ?: uiState.category?.displayName ?: "Files"
                                    effectivePath == internalRoot || effectivePath == "/storage/emulated/0" -> "Internal Storage"
                                    else -> effectivePath.substringAfterLast('/').ifEmpty { "Storage" }
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = {
                                if (uiState.isZipMode) {
                                    viewModel.navigateUpZip()
                                } else if (uiState.category != null) {
                                    if (!viewModel.navigateUpCategory()) {
                                        onNavigateBack()
                                    }
                                } else if (viewModel.canNavigateUp()) {
                                    viewModel.getParentPath()?.let { viewModel.loadDirectory(it) }
                                } else {
                                    onNavigateBack()
                                }
                            }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back"
                                )
                            }
                        },
                        actions = {
                            if (!uiState.isZipMode) {
                                IconButton(onClick = onNavigateToSearch) {
                                    Icon(Icons.Default.Search, contentDescription = "Search")
                                }
                            }

                            IconButton(onClick = { viewModel.toggleViewMode() }) {
                                Icon(
                                    imageVector = if (uiState.isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                                    contentDescription = "Toggle View Mode"
                                )
                            }

                            SortMenu(
                                currentSort = uiState.sortOrder,
                                onSortChange = { viewModel.updateSortOrder(it) }
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                            titleContentColor = MaterialTheme.colorScheme.onSurface,
                            actionIconContentColor = MaterialTheme.colorScheme.onSurface
                        )
                    )

                    // Breadcrumbs: show when navigating deeper into folders/directories, avoid duplicate title on root category
                    val showBreadcrumbs = uiState.isZipMode ||
                            (uiState.category != null && uiState.categoryFolderName != null) ||
                            (uiState.category == null && uiState.currentPath.isNotEmpty())

                    if (showBreadcrumbs) {
                        val breadcrumbPath = when {
                            uiState.isZipMode -> "${uiState.zipFile?.parent}/${uiState.zipFile?.name}/${uiState.zipVirtualPath}"
                            uiState.category != null -> {
                                "${uiState.category?.displayName} > ${uiState.categoryFolderName}"
                            }
                            else -> uiState.currentPath
                        }
                        Breadcrumbs(
                            currentPath = breadcrumbPath,
                            onSegmentClick = { path ->
                                if (uiState.category != null) {
                                    viewModel.navigateUpCategory()
                                } else if (!uiState.isZipMode) {
                                    viewModel.loadDirectory(path)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        )
                    }

                    // Virtual ZIP Archive Banner
                    if (uiState.isZipMode && uiState.zipArchiveInfo != null) {
                        ZipArchiveBanner(
                            info = uiState.zipArchiveInfo!!,
                            onExtractAll = {
                                uiState.zipFile?.let { openExtractSetup(it) }
                            },
                            onExtractSelected = {
                                uiState.zipFile?.let { openExtractSetup(it) }
                            },
                            hasSelection = uiState.selectedPaths.isNotEmpty()
                        )
                    }

                    HorizontalDivider()
                }
            }
        },
        bottomBar = {
            if (uiState.isSelectMode && !uiState.isZipMode) {
                SelectionBottomBar(
                    selectedCount = uiState.selectedPaths.size,
                    onCopy = { viewModel.startCopy() },
                    onMove = { viewModel.startMove() },
                    onMoveToPrivate = {
                        val vaultRepo = com.chiezy.filemanager.data.repository.VaultRepository(context)
                        scope.launch {
                            isMovingToVault = true
                            try {
                                var count = 0
                                var errorMsg: String? = null
                                uiState.selectedPaths.forEach { path ->
                                    val file = File(path)
                                    val res = vaultRepo.hideFile(file)
                                    if (res.isSuccess) {
                                        count++
                                    } else {
                                        errorMsg = res.exceptionOrNull()?.localizedMessage
                                    }
                                }
                                viewModel.clearSelection()
                                if (uiState.category != null) {
                                    viewModel.refreshCategory(uiState.category!!, uiState.categoryFolderName)
                                } else {
                                    viewModel.loadDirectory(uiState.currentPath)
                                }
                                if (count > 0) {
                                    Toast.makeText(context, "Moved $count item(s) to Private Vault", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Failed to move to vault: ${errorMsg ?: "Unknown error"}", Toast.LENGTH_LONG).show()
                                }
                            } finally {
                                isMovingToVault = false
                            }
                        }
                    },
                    onShare = {
                        shareFiles(context, uiState.selectedPaths.map { File(it) })
                    },
                    onDelete = { showDeleteConfirmDialog = true },
                    onRename = {
                        val singleFile = File(uiState.selectedPaths.first())
                        // Global Rule #3: Pre-select base filename and preserve extension
                        val dotIndex = singleFile.name.lastIndexOf('.')
                        val baseLength = if (dotIndex > 0) dotIndex else singleFile.name.length
                        renameTextFieldValue = TextFieldValue(
                            text = singleFile.name,
                            selection = TextRange(0, baseLength)
                        )
                        showRenameDialog = true
                    },
                    onCompress = {
                        val defaultName = if (uiState.selectedPaths.size == 1) {
                            File(uiState.selectedPaths.first()).nameWithoutExtension
                        } else {
                            "Archive"
                        }
                        zipArchiveName = "$defaultName.zip"
                        compressDestDir = if (uiState.currentPath.isNotEmpty()) {
                            File(uiState.currentPath)
                        } else {
                            File(uiState.selectedPaths.first()).parentFile
                                ?: android.os.Environment.getExternalStorageDirectory()
                        }
                        showCompressDialog = true
                    },
                    onProperties = {
                        scope.launch {
                            val target = File(uiState.selectedPaths.first())
                            propertiesMap = viewModel.getProperties(target)
                            showPropertiesDialog = true
                        }
                    },
                    onPin = { viewModel.togglePinSelected() },
                    isPinned = uiState.selectedPaths.isNotEmpty() && uiState.selectedPaths.all { ThemePreferences.isPathPinned(it, pinnedPaths) },
                    onExtract = if (selectedZipFile != null) {
                        { openExtractSetup(selectedZipFile) }
                    } else null
                )
            } else if (uiState.isZipMode && uiState.zipFile != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (uiState.selectedPaths.isNotEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    uiState.zipFile?.let { openExtractSetup(it) }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Extract Selected (${uiState.selectedPaths.size})")
                            }
                        }
                        Button(
                            onClick = { openExtractSetup(uiState.zipFile!!) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Unarchive,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Extract Files")
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            if (!uiState.isSelectMode && !uiState.isZipMode && uiState.category == null && uiState.clipboardState == null) {
                FloatingActionButton(
                    onClick = { showFabMenu = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add")
                }
            }
        }
    ) { padding ->
    var showLoadingSpinner by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.isLoading) {
        if (uiState.isLoading) {
            kotlinx.coroutines.delay(160L)
            showLoadingSpinner = true
        } else {
            showLoadingSpinner = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
    ) {
        AnimatedContent(
            targetState = "${uiState.currentPath}|${uiState.zipVirtualPath}|${uiState.categoryFolderName}|${uiState.isGridView}",
            transitionSpec = {
                fadeIn(animationSpec = tween(150)) togetherWith fadeOut(animationSpec = tween(100))
            },
            label = "browserContentTransition",
            modifier = Modifier.fillMaxSize()
        ) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                when {
                    uiState.isLoading -> {
                        if (showLoadingSpinner) {
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                        }
                    }
                uiState.isRestricted -> {
                    RestrictedFolderView(modifier = Modifier.align(Alignment.Center))
                }
                uiState.isZipMode -> {
                    // Virtual ZIP browser contents
                    if (uiState.zipEntries.isEmpty()) {
                        EmptyFolderView(modifier = Modifier.align(Alignment.Center))
                    } else if (uiState.isGridView) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(uiState.zipEntries, key = { it.entryPath }) { entry ->
                                val fakeItem = FileItem(
                                    name = entry.name,
                                    path = entry.entryPath,
                                    size = entry.uncompressedSize,
                                    lastModified = 0L,
                                    isDirectory = entry.isDirectory,
                                    mimeType = "",
                                    category = entry.category,
                                    childCount = entry.childCount,
                                    extension = entry.extension
                                )
                                val isSelected = uiState.selectedPaths.contains(entry.entryPath)
                                FileItemGrid(
                                    item = fakeItem,
                                    isSelectMode = uiState.isSelectMode,
                                    isSelected = isSelected,
                                    onClick = {
                                        if (uiState.isSelectMode) {
                                            viewModel.toggleSelection(entry.entryPath)
                                        } else if (entry.isDirectory) {
                                            uiState.zipFile?.let { zf ->
                                                viewModel.openZipArchive(zf, entry.entryPath)
                                            }
                                        } else {
                                            Toast.makeText(context, "Streaming entry preview: ${entry.name}", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onLongClick = {
                                        viewModel.toggleSelection(entry.entryPath)
                                    }
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            items(uiState.zipEntries, key = { it.entryPath }) { entry ->
                                val fakeItem = FileItem(
                                    name = entry.name,
                                    path = entry.entryPath,
                                    size = entry.uncompressedSize,
                                    lastModified = 0L,
                                    isDirectory = entry.isDirectory,
                                    mimeType = "",
                                    category = entry.category,
                                    childCount = entry.childCount,
                                    extension = entry.extension
                                )
                                val isSelected = uiState.selectedPaths.contains(entry.entryPath)
                                FileItemRow(
                                    item = fakeItem,
                                    isSelectMode = uiState.isSelectMode,
                                    isSelected = isSelected,
                                    onClick = {
                                        if (uiState.isSelectMode) {
                                            viewModel.toggleSelection(entry.entryPath)
                                        } else if (entry.isDirectory) {
                                            uiState.zipFile?.let { zf ->
                                                viewModel.openZipArchive(zf, entry.entryPath)
                                            }
                                        } else {
                                            Toast.makeText(context, "Streaming entry preview: ${entry.name}", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onLongClick = {
                                        viewModel.toggleSelection(entry.entryPath)
                                    }
                                )
                            }
                        }
                    }
                }
                uiState.files.isEmpty() -> {
                    EmptyFolderView(modifier = Modifier.align(Alignment.Center))
                }
                uiState.isGridView -> {
                    val gridState = rememberLazyGridState()
                    val itemKeys = remember(uiState.files) { uiState.files.map { it.path } }
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(4),
                        modifier = Modifier
                            .fillMaxSize()
                            .shortListStretch { gridState.canScrollForward || gridState.canScrollBackward }
                            .dragSelectGrid(
                                gridState = gridState,
                                itemKeys = itemKeys,
                                selectedKeys = uiState.selectedPaths,
                                isSelectMode = uiState.isSelectMode,
                                onSelectionChange = { viewModel.setSelection(it) }
                            ),
                        contentPadding = PaddingValues(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(
                            items = uiState.files,
                            key = { it.path },
                            contentType = { if (it.isDirectory) "dir" else it.category.name }
                        ) { item ->
                            val isSelected = uiState.selectedPaths.contains(item.path)
                            FileItemGrid(
                                item = item,
                                isSelectMode = uiState.isSelectMode,
                                isSelected = isSelected,
                                onClick = {
                                    if (uiState.isSelectMode) {
                                        viewModel.toggleSelection(item.path)
                                    } else {
                                        handleItemClick(
                                            item = item,
                                            allFiles = uiState.files,
                                            context = context,
                                            isCategoryFolder = uiState.category != null && uiState.categoryFolderName == null,
                                            onNavigateToCategoryFolder = { viewModel.openCategoryFolder(it) },
                                            onNavigateToDirectory = { viewModel.loadDirectory(it) },
                                            onNavigateToZip = {
                                                val file = File(item.path)
                                                viewModel.openZipArchive(file)
                                            },
                                            onNavigateToImageViewer = onNavigateToImageViewer,
                                            onNavigateToVideoPlayer = onNavigateToVideoPlayer,
                                            onNavigateToAudioPlayer = onNavigateToAudioPlayer,
                                            onNavigateToPdfViewer = onNavigateToPdfViewer,
                                            onNavigateToDocumentViewer = onNavigateToDocumentViewer,
                                            onNavigateToApkInstaller = onNavigateToApkInstaller
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
                else -> {
                    val listState = rememberLazyListState()
                    val itemKeys = remember(uiState.files) { uiState.files.map { it.path } }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .shortListStretch { listState.canScrollForward || listState.canScrollBackward }
                            .dragSelectList(
                                listState = listState,
                                itemKeys = itemKeys,
                                selectedKeys = uiState.selectedPaths,
                                onSelectionChange = { viewModel.setSelection(it) }
                            ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(
                            items = uiState.files,
                            key = { it.path },
                            contentType = { if (it.isDirectory) "dir" else it.category.name }
                        ) { item ->
                            val isSelected = uiState.selectedPaths.contains(item.path)
                            FileItemRow(
                                item = item,
                                isSelectMode = uiState.isSelectMode,
                                isSelected = isSelected,
                                onClick = {
                                    if (uiState.isSelectMode) {
                                        viewModel.toggleSelection(item.path)
                                    } else {
                                        handleItemClick(
                                            item = item,
                                            allFiles = uiState.files,
                                            context = context,
                                            isCategoryFolder = uiState.category != null && uiState.categoryFolderName == null,
                                            onNavigateToCategoryFolder = { viewModel.openCategoryFolder(it) },
                                            onNavigateToDirectory = { viewModel.loadDirectory(it) },
                                            onNavigateToZip = {
                                                val file = File(item.path)
                                                viewModel.openZipArchive(file)
                                            },
                                            onNavigateToImageViewer = onNavigateToImageViewer,
                                            onNavigateToVideoPlayer = onNavigateToVideoPlayer,
                                            onNavigateToAudioPlayer = onNavigateToAudioPlayer,
                                            onNavigateToPdfViewer = onNavigateToPdfViewer,
                                            onNavigateToDocumentViewer = onNavigateToDocumentViewer,
                                            onNavigateToApkInstaller = onNavigateToApkInstaller
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
                }
            }

            // Floating "Paste Here" pill during Copy/Move navigation (only active in Storage window)
            if (uiState.category == null && !uiState.isZipMode && uiState.currentPath.isNotEmpty()) {
                PasteBar(
                    clipboardState = uiState.clipboardState,
                    onPaste = { viewModel.executePaste() },
                    onCancel = { viewModel.cancelClipboard() },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 6.dp)
                )
            }

            // Bottom Popup after successful ZIP extraction asking to View extracted files
            if (extractedSuccessDir != null) {
                val targetDir = extractedSuccessDir!!
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    shadowElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Extraction Complete",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Saved to ${targetDir.name}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = {
                                    extractedSuccessDir = null
                                    viewModel.loadDirectory(targetDir.absolutePath)
                                }
                            ) {
                                Text(
                                    text = "View Files",
                                    color = MaterialTheme.colorScheme.inversePrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            IconButton(
                                onClick = { extractedSuccessDir = null },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // ──────────────── Dialogs ────────────────

    // Loader dialog when moving files to safe
    if (isMovingToVault) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Securing Files...") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(36.dp))
                    Text(
                        text = "Encrypting and moving to Private Safe...",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {}
        )
    }

    // FAB Action Selection Dialog
    if (showFabMenu) {
        Dialog(onDismissRequest = { showFabMenu = false }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(0.85f)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Create New",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CreateNewFolder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.size(12.dp))
                        Text(
                            text = "New Folder",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            showFabMenu = false
                            newFolderName = ""
                            showNewFolderDialog = true
                        }) {
                            Text("Create")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.NoteAdd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.size(12.dp))
                        Text(
                            text = "New Text File",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            showFabMenu = false
                            newFileName = ""
                            showNewFileDialog = true
                        }) {
                            Text("Create")
                        }
                    }
                }
            }
        }
    }

    // New Folder Dialog
    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("Create New Folder") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Folder Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createFolder(newFolderName)
                        showNewFolderDialog = false
                    },
                    enabled = newFolderName.isNotBlank()
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // New Text File Dialog
    if (showNewFileDialog) {
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text("Create New Text File") },
            text = {
                OutlinedTextField(
                    value = newFileName,
                    onValueChange = { newFileName = it },
                    label = { Text("File Name (e.g., notes.txt)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createTextFile(newFileName)
                        showNewFileDialog = false
                    },
                    enabled = newFileName.isNotBlank()
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Delete Confirmation Dialog (Always moves to 30-day Trash)
    if (showDeleteConfirmDialog) {
        val count = uiState.selectedPaths.size
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Delete $count ${if (count == 1) "item" else "items"}?") },
            text = {
                Text("Deleted items will be moved to Trash and kept for 30 days before being permanently removed.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.moveSelectedToTrash()
                        showDeleteConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Rename Dialog (Global Rule #3: preserve .ext and pre-select basename)
    if (showRenameDialog && uiState.selectedPaths.isNotEmpty()) {
        val targetFile = File(uiState.selectedPaths.first())
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename") },
            text = {
                OutlinedTextField(
                    value = renameTextFieldValue,
                    onValueChange = { renameTextFieldValue = it },
                    label = { Text("New Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameFile(targetFile, renameTextFieldValue.text)
                        showRenameDialog = false
                    },
                    enabled = renameTextFieldValue.text.isNotBlank()
                ) {
                    Text("Rename")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Compress to ZIP Dialog (Optional AES-256 password ONLY when enabled by user)
    if (showCompressDialog) {
        var protectWithPassword by remember { mutableStateOf(false) }
        var zipPasswordInput by remember { mutableStateOf("") }
        var showZipPasswordChars by remember { mutableStateOf(false) }
        val destDisplay = compressDestDir?.absolutePath
            ?.replace(android.os.Environment.getExternalStorageDirectory().absolutePath, "Internal Storage")
            ?: "Internal Storage"
        AlertDialog(
            onDismissRequest = { showCompressDialog = false },
            title = { Text("Compress to ZIP", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = zipArchiveName,
                        onValueChange = { zipArchiveName = it },
                        label = { Text("Archive Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Destination",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = destDisplay,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(onClick = { showCompressFolderPicker = true }) {
                                Text("Change")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                protectWithPassword = !protectWithPassword
                                if (!protectWithPassword) zipPasswordInput = ""
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (protectWithPassword) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Protect with password",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        androidx.compose.material3.Checkbox(
                            checked = protectWithPassword,
                            onCheckedChange = { checked ->
                                protectWithPassword = checked
                                if (!checked) zipPasswordInput = ""
                            }
                        )
                    }

                    if (protectWithPassword) {
                        OutlinedTextField(
                            value = zipPasswordInput,
                            onValueChange = { zipPasswordInput = it },
                            label = { Text("ZIP Password (AES-256)") },
                            singleLine = true,
                            visualTransformation = if (showZipPasswordChars) {
                                androidx.compose.ui.text.input.VisualTransformation.None
                            } else {
                                androidx.compose.ui.text.input.PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                TextButton(onClick = { showZipPasswordChars = !showZipPasswordChars }) {
                                    Text(if (showZipPasswordChars) "Hide" else "Show")
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.compressSelectedToZip(
                            zipName = zipArchiveName.trim(),
                            destinationDir = compressDestDir,
                            password = if (protectWithPassword) zipPasswordInput else null
                        )
                        showCompressDialog = false
                    },
                    enabled = zipArchiveName.isNotBlank() && (!protectWithPassword || zipPasswordInput.isNotBlank())
                ) {
                    Text("Compress")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCompressDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showCompressFolderPicker) {
        com.chiezy.filemanager.ui.components.StorageFolderPickerDialog(
            title = "Select ZIP Destination",
            initialPath = android.os.Environment.getExternalStorageDirectory().absolutePath,
            onDismiss = { showCompressFolderPicker = false },
            onFolderSelected = { picked ->
                compressDestDir = picked
                showCompressFolderPicker = false
            }
        )
    }

    // Properties Dialog
    if (showPropertiesDialog) {
        AlertDialog(
            onDismissRequest = { showPropertiesDialog = false },
            title = { Text("Properties") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(propertiesMap.entries.toList()) { (key, value) ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "$key: ",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.width(100.dp)
                            )
                            Text(
                                text = value,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPropertiesDialog = false }) {
                    Text("OK")
                }
            }
        )
    }

    // ZIP Password Dialog
    if (showZipPasswordDialog) {
        var enteredPassword by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = {
                showZipPasswordDialog = false
                viewModel.navigateUpZip()
            },
            title = { Text("Encrypted ZIP Archive") },
            text = {
                Column {
                    Text("This archive is password-protected. Please enter the password to browse entries:")
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = enteredPassword,
                        onValueChange = { enteredPassword = it },
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showZipPasswordDialog = false
                        uiState.zipFile?.let { viewModel.openZipArchive(it, password = enteredPassword) }
                    },
                    enabled = enteredPassword.isNotEmpty()
                ) {
                    Text("Unlock")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showZipPasswordDialog = false
                    viewModel.navigateUpZip()
                }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Extract ZIP Dialog (asks for Folder Name + Destination, plus Password only if encrypted)
    if (showExtractZipDialog && extractTargetFile != null) {
        val zip = extractTargetFile!!
        val destDisplay = extractDestParentDir?.absolutePath
            ?.replace(android.os.Environment.getExternalStorageDirectory().absolutePath, "Internal Storage")
            ?: "Internal Storage"
        AlertDialog(
            onDismissRequest = { showExtractZipDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Unarchive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = { Text("Extract Archive", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = extractFolderName,
                        onValueChange = { extractFolderName = it },
                        label = { Text("Folder Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Destination",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = destDisplay,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(onClick = { showExtractFolderPicker = true }) {
                                Text("Change")
                            }
                        }
                    }
                    if (extractZipIsEncrypted) {
                        OutlinedTextField(
                            value = extractZipPassword,
                            onValueChange = { extractZipPassword = it },
                            label = { Text("ZIP Password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExtractZipDialog = false
                        val pwd = extractZipPassword.ifBlank { null }
                        val parent = extractDestParentDir
                            ?: zip.parentFile
                            ?: android.os.Environment.getExternalStorageDirectory()
                        val folder = extractFolderName.trim().ifEmpty { zip.nameWithoutExtension }
                        val targetDir = File(parent, folder)
                        viewModel.extractZipFile(
                            zipFile = zip,
                            destinationDir = targetDir,
                            password = pwd,
                            onExtracted = { extractedDir ->
                                showExtractZipDialog = false
                                viewModel.loadDirectory(extractedDir.absolutePath)
                                Toast.makeText(context, "Extracted to ${extractedDir.name}", Toast.LENGTH_LONG).show()
                            }
                        )
                    },
                    enabled = extractFolderName.isNotBlank()
                ) {
                    Text("Extract")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExtractZipDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showExtractFolderPicker) {
        com.chiezy.filemanager.ui.components.StorageFolderPickerDialog(
            title = "Select Extract Destination",
            initialPath = android.os.Environment.getExternalStorageDirectory().absolutePath,
            onDismiss = { showExtractFolderPicker = false },
            onFolderSelected = { picked ->
                extractDestParentDir = picked
                showExtractFolderPicker = false
            }
        )
    }
}

// ──────────────── Zip Archive Banner ────────────────

@Composable
private fun ZipArchiveBanner(
    info: com.chiezy.filemanager.data.model.ZipArchiveInfo,
    onExtractAll: () -> Unit,
    onExtractSelected: () -> Unit,
    hasSelection: Boolean
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.FolderZip,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Virtual ZIP Viewer",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${info.compressionRatio}% compressed",
                    style = MaterialTheme.typography.labelSmall
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Compressed: ${FormatUtils.formatBytes(info.totalCompressedSize)}  ·  Uncompressed: ${FormatUtils.formatBytes(info.totalUncompressedSize)}",
                style = MaterialTheme.typography.bodySmall
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onExtractAll,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Unarchive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Extract All", style = MaterialTheme.typography.labelMedium)
                }

                if (hasSelection) {
                    OutlinedButton(
                        onClick = onExtractSelected,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Extract Selected", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

private fun shareFiles(context: android.content.Context, files: List<File>) {
    try {
        val uris = ArrayList<Uri>()
        for (f in files) {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                f
            )
            uris.add(uri)
        }

        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = FileUtils.getMimeType(files.first())
                putExtra(Intent.EXTRA_STREAM, uris.first())
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            }
        }.apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(Intent.createChooser(intent, "Share files via"))
    } catch (e: Exception) {
        Toast.makeText(context, "Failed to share files: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
    }
}

private fun handleItemClick(
    item: FileItem,
    allFiles: List<FileItem>,
    context: android.content.Context,
    isCategoryFolder: Boolean = false,
    onNavigateToCategoryFolder: (String) -> Unit = {},
    onNavigateToDirectory: (String) -> Unit,
    onNavigateToZip: (String) -> Unit,
    onNavigateToImageViewer: (String, Int) -> Unit,
    onNavigateToVideoPlayer: (String) -> Unit,
    onNavigateToAudioPlayer: (String, Int) -> Unit,
    onNavigateToPdfViewer: (String) -> Unit = {},
    onNavigateToDocumentViewer: (String) -> Unit = {},
    onNavigateToApkInstaller: (String) -> Unit = {}
) {
    if (item.isDirectory) {
        if (isCategoryFolder) {
            onNavigateToCategoryFolder(item.name)
        } else {
            onNavigateToDirectory(item.path)
        }
        return
    }

    val parentPath = item.path.substringBeforeLast('/')

    when {
        item.extension == "zip" -> {
            onNavigateToZip(item.path)
        }
        item.extension.equals("pdf", ignoreCase = true) -> {
            onNavigateToPdfViewer(item.path)
        }
        item.category == FileCategory.IMAGES -> {
            onNavigateToImageViewer(item.path, 0)
        }
        item.category == FileCategory.VIDEOS -> {
            onNavigateToVideoPlayer(item.path)
        }
        item.category == FileCategory.AUDIO -> {
            val audioList = allFiles.filter { it.category == FileCategory.AUDIO }
            val index = audioList.indexOfFirst { it.path == item.path }.coerceAtLeast(0)
            onNavigateToAudioPlayer(parentPath, index)
        }
        item.extension.equals("apk", ignoreCase = true) -> {
            onNavigateToApkInstaller(item.path)
        }
        FileUtils.isInAppDocument(File(item.path)) -> {
            onNavigateToDocumentViewer(item.path)
        }
        else -> {
            FileUtils.openFile(context, File(item.path))
        }
    }
}

@Composable
private fun EmptyFolderView(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.FolderOpen,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Folder is empty",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Tap the + button to create a folder or text file.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RestrictedFolderView(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(MaterialTheme.colorScheme.errorContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Restricted by Android OS",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.error
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Android 11+ restricts access to this system folder for security and privacy reasons.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
