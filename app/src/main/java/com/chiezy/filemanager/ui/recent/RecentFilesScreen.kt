package com.chiezy.filemanager.ui.recent

import android.content.Intent
import android.os.Environment
import android.widget.Toast
import com.chiezy.filemanager.data.datastore.ThemePreferences
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import com.chiezy.filemanager.ui.components.dragSelectGrid
import com.chiezy.filemanager.ui.components.dragSelectList
import com.chiezy.filemanager.ui.theme.shortListStretch
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chiezy.filemanager.data.model.FileItem
import com.chiezy.filemanager.data.repository.VaultRepository
import com.chiezy.filemanager.ui.components.FileItemGrid
import com.chiezy.filemanager.ui.components.FileItemRow
import com.chiezy.filemanager.ui.components.SelectionBottomBar
import com.chiezy.filemanager.ui.components.SelectionTopBar
import com.chiezy.filemanager.util.FileCategory
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentFilesScreen(
    onNavigateBack: () -> Unit,
    onNavigateToImageViewer: (String, Int) -> Unit,
    onNavigateToVideoPlayer: (String) -> Unit,
    onNavigateToAudioPlayer: (String, Int) -> Unit,
    onNavigateToBrowser: (String) -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    viewModel: RecentFilesViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameTextFieldValue by remember { mutableStateOf(TextFieldValue("")) }
    var showPropertiesDialog by remember { mutableStateOf(false) }
    var propertiesMap by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    BackHandler(enabled = uiState.isSelectMode) {
        viewModel.clearSelection()
    }

    Scaffold(
        topBar = {
            if (uiState.isSelectMode) {
                SelectionTopBar(
                    selectedCount = uiState.selectedPaths.size,
                    isAllSelected = uiState.files.isNotEmpty() && uiState.selectedPaths.size == uiState.files.size,
                    onCloseClick = { viewModel.clearSelection() },
                    onSelectAllClick = { viewModel.selectAll() }
                )
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text("Recent Files")
                            Text(
                                text = "${uiState.files.size} items",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.toggleViewMode() }) {
                            Icon(
                                imageVector = if (uiState.isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                                contentDescription = "Toggle Grid/List"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        },
        bottomBar = {
            if (uiState.isSelectMode) {
                SelectionBottomBar(
                    selectedCount = uiState.selectedPaths.size,
                    onCopy = {
                        viewModel.startCopy()
                        val root = Environment.getExternalStorageDirectory().absolutePath
                        onNavigateToBrowser(root)
                    },
                    onMove = {
                        viewModel.startMove()
                        val root = Environment.getExternalStorageDirectory().absolutePath
                        onNavigateToBrowser(root)
                    },
                    onMoveToPrivate = {
                        val vaultRepo = VaultRepository(context)
                        scope.launch {
                            var count = 0
                            uiState.selectedPaths.forEach { path ->
                                if (vaultRepo.hideFile(File(path)).isSuccess) count++
                            }
                            viewModel.clearSelection()
                            viewModel.loadRecentFiles()
                            Toast.makeText(
                                context,
                                if (count > 0) "Moved $count item(s) to Private Vault" else "Failed to move to Private Vault",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onShare = {
                        shareRecentFiles(context, uiState.selectedPaths.map { File(it) })
                    },
                    onDelete = { showDeleteConfirmDialog = true },
                    onRename = {
                        val singleFile = File(uiState.selectedPaths.first())
                        val dotIndex = singleFile.name.lastIndexOf('.')
                        val baseLength = if (dotIndex > 0) dotIndex else singleFile.name.length
                        renameTextFieldValue = TextFieldValue(
                            text = singleFile.name,
                            selection = TextRange(0, baseLength)
                        )
                        showRenameDialog = true
                    },
                    onCompress = {
                        Toast.makeText(context, "Open folder in Storage to compress files", Toast.LENGTH_SHORT).show()
                    },
                    onProperties = {
                        scope.launch {
                            propertiesMap = viewModel.getProperties(File(uiState.selectedPaths.first()))
                            showPropertiesDialog = true
                        }
                    },
                    onPin = { viewModel.togglePinSelected() },
                    isPinned = uiState.selectedPaths.isNotEmpty() && uiState.selectedPaths.all { ThemePreferences.isPathPinned(it, uiState.pinnedPaths) }
                )
            } else {
                bottomBar()
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Category Filter Chips
            val categories = listOf(
                null to "All",
                FileCategory.IMAGES to "Images",
                FileCategory.VIDEOS to "Videos",
                FileCategory.AUDIO to "Audio",
                FileCategory.DOCUMENTS to "Documents",
                FileCategory.APKS to "APKs",
                FileCategory.ARCHIVES to "Archives"
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories) { (cat, label) ->
                    val isSelected = uiState.selectedCategory == cat
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.selectCategory(cat) },
                        label = { Text(label) }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
            ) {
                when {
                    uiState.isLoading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    uiState.files.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccessTime,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "No Recent Files Found",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Files created, downloaded, or modified recently on your device will appear here.",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    uiState.isGridView -> {
                        val gridState = rememberLazyGridState()
                        val itemKeys = remember(uiState.files) { uiState.files.map { it.path } }
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Adaptive(minSize = 105.dp),
                            contentPadding = PaddingValues(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .shortListStretch { gridState.canScrollForward || gridState.canScrollBackward }
                                .dragSelectGrid(
                                    gridState = gridState,
                                    itemKeys = itemKeys,
                                    selectedKeys = uiState.selectedPaths,
                                    isSelectMode = uiState.isSelectMode,
                                    onSelectionChange = { viewModel.setSelection(it) }
                                )
                        ) {
                            items(
                                items = uiState.files,
                                key = { it.path },
                                contentType = { it.category.name }
                            ) { item ->
                                val isSelected = uiState.selectedPaths.contains(item.path)
                                FileItemGrid(
                                    item = item,
                                    isSelectMode = uiState.isSelectMode,
                                    isSelected = isSelected,
                                    modifier = Modifier.animateItem(),
                                    onClick = {
                                        if (uiState.isSelectMode) {
                                            viewModel.toggleSelection(item.path)
                                        } else {
                                            openRecentFile(
                                                item = item,
                                                allFiles = uiState.files,
                                                context = context,
                                                onNavigateToImageViewer = onNavigateToImageViewer,
                                                onNavigateToVideoPlayer = onNavigateToVideoPlayer,
                                                onNavigateToAudioPlayer = onNavigateToAudioPlayer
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
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .shortListStretch { listState.canScrollForward || listState.canScrollBackward }
                                .dragSelectList(
                                    listState = listState,
                                    itemKeys = itemKeys,
                                    selectedKeys = uiState.selectedPaths,
                                    onSelectionChange = { viewModel.setSelection(it) }
                                )
                        ) {
                            items(
                                items = uiState.files,
                                key = { it.path },
                                contentType = { it.category.name }
                            ) { item ->
                                val isSelected = uiState.selectedPaths.contains(item.path)
                                FileItemRow(
                                    item = item,
                                    isSelectMode = uiState.isSelectMode,
                                    isSelected = isSelected,
                                    modifier = Modifier.animateItem(),
                                    onClick = {
                                        if (uiState.isSelectMode) {
                                            viewModel.toggleSelection(item.path)
                                        } else {
                                            openRecentFile(
                                                item = item,
                                                allFiles = uiState.files,
                                                context = context,
                                                onNavigateToImageViewer = onNavigateToImageViewer,
                                                onNavigateToVideoPlayer = onNavigateToVideoPlayer,
                                                onNavigateToAudioPlayer = onNavigateToAudioPlayer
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
    }

    if (showDeleteConfirmDialog) {
        val count = uiState.selectedPaths.size
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Move to Trash?") },
            text = {
                Text(
                    if (count == 1) "Are you sure you want to move this file to Trash? It will be retained for 30 days."
                    else "Are you sure you want to move $count items to Trash? They will be retained for 30 days."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmDialog = false
                        viewModel.deleteSelected()
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename") },
            text = {
                OutlinedTextField(
                    value = renameTextFieldValue,
                    onValueChange = { renameTextFieldValue = it },
                    label = { Text("New name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val oldFile = File(uiState.selectedPaths.first())
                        val newName = renameTextFieldValue.text.trim()
                        if (newName.isNotEmpty() && newName != oldFile.name) {
                            viewModel.renameFile(oldFile, newName)
                        }
                        showRenameDialog = false
                    }
                ) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showPropertiesDialog) {
        AlertDialog(
            onDismissRequest = { showPropertiesDialog = false },
            title = { Text("Properties") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    propertiesMap.forEach { (key, value) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(0.35f)
                            )
                            Text(
                                text = value,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(0.65f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPropertiesDialog = false }) { Text("Close") }
            }
        )
    }
}

private fun shareRecentFiles(context: android.content.Context, files: List<File>) {
    try {
        val uris = ArrayList<android.net.Uri>()
        files.forEach { file ->
            if (file.exists()) {
                uris.add(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
            }
        }
        if (uris.isEmpty()) return
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = "*/*"
                putExtra(Intent.EXTRA_STREAM, uris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        context.startActivity(Intent.createChooser(intent, "Share via"))
    } catch (e: Exception) {
        Toast.makeText(context, "Unable to share files", Toast.LENGTH_SHORT).show()
    }
}

private fun openRecentFile(
    item: FileItem,
    allFiles: List<FileItem>,
    context: android.content.Context,
    onNavigateToImageViewer: (String, Int) -> Unit,
    onNavigateToVideoPlayer: (String) -> Unit,
    onNavigateToAudioPlayer: (String, Int) -> Unit
) {
    val file = File(item.path)
    if (!file.exists() || file.length() == 0L) {
        Toast.makeText(context, "File no longer exists or is empty", Toast.LENGTH_SHORT).show()
        return
    }

    val parentPath = item.path.substringBeforeLast('/')

    when (item.category) {
        FileCategory.IMAGES -> {
            onNavigateToImageViewer(item.path, 0)
        }
        FileCategory.VIDEOS -> {
            onNavigateToVideoPlayer(item.path)
        }
        FileCategory.AUDIO -> {
            val audioList = allFiles.filter { it.category == FileCategory.AUDIO }
            val index = audioList.indexOfFirst { it.path == item.path }.coerceAtLeast(0)
            onNavigateToAudioPlayer(parentPath, index)
        }
        else -> {
            try {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, item.mimeType)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Open with"))
            } catch (e: Exception) {
                Toast.makeText(context, "No app available to open this file", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
