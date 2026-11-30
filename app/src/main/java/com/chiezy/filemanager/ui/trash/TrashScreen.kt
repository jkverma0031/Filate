package com.chiezy.filemanager.ui.trash

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import com.chiezy.filemanager.ui.components.dragSelectList
import com.chiezy.filemanager.ui.theme.shortListStretch
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chiezy.filemanager.data.model.FileItem
import com.chiezy.filemanager.data.repository.TrashItem
import com.chiezy.filemanager.ui.components.FileThumbnail
import com.chiezy.filemanager.ui.components.SelectionTopBar
import com.chiezy.filemanager.util.FileCategory
import com.chiezy.filemanager.util.FileUtils
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    onNavigateBack: () -> Unit,
    onNavigateToImageViewer: (String, Int) -> Unit = { _, _ -> },
    onNavigateToVideoPlayer: (String) -> Unit = {},
    onNavigateToAudioPlayer: (String, Int) -> Unit = { _, _ -> },
    onNavigateToPdfViewer: (String) -> Unit = {},
    viewModel: TrashViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showEmptyConfirmDialog by remember { mutableStateOf(false) }
    var showDeleteSelectedDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = uiState.isSelectMode) {
        viewModel.clearSelection()
    }

    Scaffold(
        topBar = {
            if (uiState.isSelectMode) {
                SelectionTopBar(
                    selectedCount = uiState.selectedIds.size,
                    isAllSelected = uiState.items.isNotEmpty() && uiState.selectedIds.size == uiState.items.size,
                    onCloseClick = { viewModel.clearSelection() },
                    onSelectAllClick = { viewModel.selectAll() }
                )
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text("Trash")
                            Text(
                                text = "${uiState.items.size} items",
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
                        if (uiState.items.isNotEmpty()) {
                            TextButton(
                                onClick = { showEmptyConfirmDialog = true },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                            ) {
                                Text("Empty Trash")
                            }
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
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.navigationBarsPadding()) {
                        HorizontalDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.restoreSelected() },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Restore (${uiState.selectedIds.size})")
                            }
                            Button(
                                onClick = { showDeleteSelectedDialog = true },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                )
                            ) {
                                Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Delete (${uiState.selectedIds.size})")
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                uiState.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                uiState.items.isEmpty() -> {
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
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Trash is Empty",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                else -> {
                    val listState = rememberLazyListState()
                    val itemIds = remember(uiState.items) { uiState.items.map { it.id } }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .shortListStretch { listState.canScrollForward || listState.canScrollBackward }
                            .dragSelectList(
                                listState = listState,
                                itemKeys = itemIds,
                                selectedKeys = uiState.selectedIds,
                                onSelectionChange = { viewModel.setSelection(it) }
                            ),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(uiState.items, key = { it.id }) { item ->
                            val trashFile = remember(item.id) { viewModel.getTrashFile(item) }
                            val fileItem = remember(item.id) { buildTrashFileItem(item, trashFile) }
                            val isSelected = uiState.selectedIds.contains(item.id)

                            TrashItemCard(
                                item = item,
                                fileItem = fileItem,
                                isSelectMode = uiState.isSelectMode,
                                isSelected = isSelected,
                                onClick = {
                                    if (uiState.isSelectMode) {
                                        viewModel.toggleSelection(item.id)
                                    } else {
                                        openTrashFile(
                                            fileItem = fileItem,
                                            trashFile = trashFile,
                                            context = context,
                                            onNavigateToImageViewer = onNavigateToImageViewer,
                                            onNavigateToVideoPlayer = onNavigateToVideoPlayer,
                                            onNavigateToAudioPlayer = onNavigateToAudioPlayer,
                                            onNavigateToPdfViewer = onNavigateToPdfViewer
                                        )
                                    }
                                },
                                onLongClick = { viewModel.toggleSelection(item.id) },
                                onRestore = { viewModel.restore(item) },
                                onDelete = { viewModel.deletePermanently(item) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteSelectedDialog) {
        val count = uiState.selectedIds.size
        AlertDialog(
            onDismissRequest = { showDeleteSelectedDialog = false },
            title = { Text("Delete Permanently?") },
            text = { Text("Permanently delete $count selected item(s)? This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteSelectedDialog = false
                        viewModel.deleteSelectedPermanently()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteSelectedDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showEmptyConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showEmptyConfirmDialog = false },
            title = { Text("Empty Recently Deleted?") },
            text = { Text("All ${uiState.items.size} items in the trash will be permanently deleted. This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.emptyTrash()
                        showEmptyConfirmDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun buildTrashFileItem(item: TrashItem, trashFile: File): FileItem {
    val ext = item.originalName.substringAfterLast('.', "").lowercase()
    val isDir = trashFile.exists() && trashFile.isDirectory
    val nameFile = File(item.originalName)
    val mime = FileUtils.getMimeType(nameFile)
    val category = when {
        isDir -> FileCategory.OTHER
        FileUtils.isImage(nameFile) -> FileCategory.IMAGES
        FileUtils.isVideo(nameFile) -> FileCategory.VIDEOS
        FileUtils.isAudio(nameFile) -> FileCategory.AUDIO
        ext in setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz") -> FileCategory.ARCHIVES
        FileUtils.isApk(nameFile) -> FileCategory.APKS
        ext in setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "rtf", "md") -> FileCategory.DOCUMENTS
        else -> FileCategory.OTHER
    }
    return FileItem(
        name = item.originalName,
        path = trashFile.absolutePath,
        size = item.size,
        lastModified = item.dateDeleted,
        isDirectory = isDir,
        mimeType = mime,
        category = category,
        extension = ext
    )
}

private fun openTrashFile(
    fileItem: FileItem,
    trashFile: File,
    context: android.content.Context,
    onNavigateToImageViewer: (String, Int) -> Unit,
    onNavigateToVideoPlayer: (String) -> Unit,
    onNavigateToAudioPlayer: (String, Int) -> Unit,
    onNavigateToPdfViewer: (String) -> Unit
) {
    if (!trashFile.exists()) {
        Toast.makeText(context, "Trashed file is unavailable", Toast.LENGTH_SHORT).show()
        return
    }
    if (trashFile.isDirectory) {
        Toast.makeText(context, "Restore folder to browse its contents", Toast.LENGTH_SHORT).show()
        return
    }
    when {
        fileItem.category == FileCategory.IMAGES -> onNavigateToImageViewer(trashFile.absolutePath, 0)
        fileItem.category == FileCategory.VIDEOS -> onNavigateToVideoPlayer(trashFile.absolutePath)
        fileItem.category == FileCategory.AUDIO -> onNavigateToAudioPlayer(trashFile.parent ?: "", 0)
        fileItem.extension.equals("pdf", ignoreCase = true) -> onNavigateToPdfViewer(trashFile.absolutePath)
        else -> {
            try {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", trashFile)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, fileItem.mimeType)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Open with"))
            } catch (_: Exception) {
                Toast.makeText(context, "No app available to open this file", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrashItemCard(
    item: TrashItem,
    fileItem: FileItem,
    isSelectMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(12.dp),
        border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelectMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onClick() },
                    modifier = Modifier.padding(end = 6.dp)
                )
            }

            FileThumbnail(item = fileItem, size = 44.dp)

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.originalName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.formattedSize}  ·  Deleted ${item.formattedDate}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = item.originalPath,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!isSelectMode) {
                IconButton(onClick = onRestore) {
                    Icon(Icons.Default.Restore, contentDescription = "Restore", tint = MaterialTheme.colorScheme.primary)
                }

                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.DeleteForever, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
