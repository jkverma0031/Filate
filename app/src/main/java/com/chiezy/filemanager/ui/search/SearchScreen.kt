package com.chiezy.filemanager.ui.search

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.chiezy.filemanager.data.datastore.ThemePreferences
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import com.chiezy.filemanager.ui.theme.shortListStretch
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chiezy.filemanager.ui.components.FileItemRow
import com.chiezy.filemanager.ui.components.SelectionBottomBar
import com.chiezy.filemanager.ui.components.SelectionTopBar
import com.chiezy.filemanager.util.FileCategory
import com.chiezy.filemanager.util.FileUtils
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onNavigateBack: () -> Unit = {},
    onFileSelected: (String) -> Unit = {},
    onNavigateToBrowser: (String) -> Unit = {},
    viewModel: SearchViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
    val selectedPaths by viewModel.selectedPaths.collectAsStateWithLifecycle()
    val isSelectMode by viewModel.isSelectMode.collectAsStateWithLifecycle()
    val pinnedPaths by viewModel.pinnedPaths.collectAsStateWithLifecycle()

    val focusRequester = remember { FocusRequester() }

    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameTextFieldValue by remember { mutableStateOf(TextFieldValue("")) }
    var showPropertiesDialog by remember { mutableStateOf(false) }
    var propertiesMap by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var showExtractZipDialog by remember { mutableStateOf(false) }
    var extractTargetZip by remember { mutableStateOf<File?>(null) }
    var extractZipPassword by remember { mutableStateOf("") }

    val selectedZipFile = remember(selectedPaths) {
        if (selectedPaths.size == 1) {
            val f = File(selectedPaths.first())
            if (FileUtils.isZipFile(f)) f else null
        } else null
    }

    LaunchedEffect(Unit) {
        if (!isSelectMode) {
            focusRequester.requestFocus()
        }
    }

    BackHandler(enabled = isSelectMode) {
        viewModel.clearSelection()
    }

    Scaffold(
        topBar = {
            if (isSelectMode) {
                SelectionTopBar(
                    selectedCount = selectedPaths.size,
                    isAllSelected = selectedPaths.size == searchResults.size && searchResults.isNotEmpty(),
                    onSelectAllClick = {
                        if (selectedPaths.size == searchResults.size) {
                            viewModel.clearSelection()
                        } else {
                            viewModel.selectAll()
                        }
                    },
                    onCloseClick = { viewModel.clearSelection() },
                    onExtractClick = if (selectedZipFile != null) {
                        {
                            viewModel.triggerExtractZip(selectedZipFile) {
                                extractTargetZip = it
                                extractZipPassword = ""
                                showExtractZipDialog = true
                            }
                        }
                    } else null
                )
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TopAppBar(
                        navigationIcon = {
                            IconButton(onClick = onNavigateBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back"
                                )
                            }
                        },
                        title = {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { viewModel.updateQuery(it) },
                                placeholder = { Text("Search files & folders...") },
                                singleLine = true,
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { viewModel.clearQuery() }) {
                                            Icon(Icons.Default.Clear, contentDescription = "Clear")
                                        }
                                    }
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color.Transparent,
                                    unfocusedBorderColor = Color.Transparent
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester)
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                            titleContentColor = MaterialTheme.colorScheme.onSurface,
                            actionIconContentColor = MaterialTheme.colorScheme.onSurface
                        )
                    )

                    // Category filter chips
                    val filterScrollState = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(filterScrollState)
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val filterCategories = listOf(
                            null to "All",
                            FileCategory.IMAGES to "Images",
                            FileCategory.VIDEOS to "Videos",
                            FileCategory.AUDIO to "Audio",
                            FileCategory.DOCUMENTS to "Documents",
                            FileCategory.ARCHIVES to "Archives"
                        )

                        filterCategories.forEach { (cat, label) ->
                            val isSelected = selectedCategory == cat
                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.selectCategory(cat) },
                                label = { Text(label) },
                                shape = RoundedCornerShape(20.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }

                    HorizontalDivider()
                }
            }
        },
        bottomBar = {
            if (isSelectMode) {
                SelectionBottomBar(
                    selectedCount = selectedPaths.size,
                    onCopy = {
                        viewModel.startCopy()
                        val root = android.os.Environment.getExternalStorageDirectory().absolutePath
                        onNavigateToBrowser(root)
                    },
                    onMove = {
                        viewModel.startMove()
                        val root = android.os.Environment.getExternalStorageDirectory().absolutePath
                        onNavigateToBrowser(root)
                    },
                    onMoveToPrivate = {
                        Toast.makeText(context, "Open Vault directly to import files", Toast.LENGTH_SHORT).show()
                    },
                    onShare = {
                        val files = selectedPaths.map { File(it) }
                        shareSearchFiles(context, files)
                    },
                    onDelete = {
                        showDeleteConfirmDialog = true
                    },
                    onRename = {
                        val singleFile = File(selectedPaths.first())
                        val dotIndex = singleFile.name.lastIndexOf('.')
                        val baseLength = if (dotIndex > 0) dotIndex else singleFile.name.length
                        renameTextFieldValue = TextFieldValue(
                            text = singleFile.name,
                            selection = TextRange(0, baseLength)
                        )
                        showRenameDialog = true
                    },
                    onCompress = {
                        Toast.makeText(context, "Navigate to Storage to create archives", Toast.LENGTH_SHORT).show()
                    },
                    onProperties = {
                        scope.launch {
                            val target = File(selectedPaths.first())
                            propertiesMap = viewModel.getProperties(target)
                            showPropertiesDialog = true
                        }
                    },
                    onPin = { viewModel.togglePinSelected() },
                    isPinned = selectedPaths.isNotEmpty() && selectedPaths.all { ThemePreferences.isPathPinned(it, pinnedPaths) },
                    onExtract = if (selectedZipFile != null) {
                        {
                            viewModel.triggerExtractZip(selectedZipFile) {
                                extractTargetZip = it
                                extractZipPassword = ""
                                showExtractZipDialog = true
                            }
                        }
                    } else null
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                isSearching -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                searchQuery.isBlank() -> {
                    if (searchHistory.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Recent Searches",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    TextButton(onClick = { viewModel.clearHistory() }) {
                                        Text("Clear All")
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            items(searchHistory) { queryItem ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { viewModel.updateQuery(queryItem) }
                                        .padding(vertical = 10.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.History,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = queryItem,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.removeHistoryItem(queryItem) },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(64.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Search across all storage",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                searchResults.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "No results found for \"$searchQuery\"",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                else -> {
                    val listState = rememberLazyListState()
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .shortListStretch { listState.canScrollForward || listState.canScrollBackward },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(
                            items = searchResults,
                            key = { it.path },
                            contentType = { if (it.isDirectory) "dir" else it.category.name }
                        ) { item ->
                            val isSelected = selectedPaths.contains(item.path)
                            FileItemRow(
                                item = item,
                                isSelectMode = isSelectMode,
                                isSelected = isSelected,
                                onClick = {
                                    if (isSelectMode) {
                                        viewModel.toggleSelection(item.path)
                                    } else {
                                        onFileSelected(item.path)
                                    }
                                },
                                onLongClick = {
                                    viewModel.toggleSelection(item.path)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // ── Delete Confirmation Dialog (Simplified: Delete & Cancel) ──
    if (showDeleteConfirmDialog) {
        val count = selectedPaths.size
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Move to Trash?") },
            text = {
                Text(
                    text = if (count == 1) {
                        "Are you sure you want to move this file to Trash? It will be retained for 30 days."
                    } else {
                        "Are you sure you want to move $count items to Trash? They will be retained for 30 days."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmDialog = false
                        viewModel.deleteSelected()
                    }
                ) {
                    Text(
                        text = "Delete",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // ── Rename Dialog ──
    if (showRenameDialog) {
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
                        val newName = renameTextFieldValue.text.trim()
                        if (newName.isNotEmpty() && selectedPaths.isNotEmpty()) {
                            val targetFile = File(selectedPaths.first())
                            viewModel.renameFile(targetFile, newName) {
                                showRenameDialog = false
                            }
                        }
                    }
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

    // ── Properties Sheet / Dialog ──
    if (showPropertiesDialog) {
        AlertDialog(
            onDismissRequest = { showPropertiesDialog = false },
            title = { Text("File Details") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    propertiesMap.forEach { (key, value) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = value,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPropertiesDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    // ── ZIP Password Dialog ──
    if (showExtractZipDialog && extractTargetZip != null) {
        AlertDialog(
            onDismissRequest = {
                showExtractZipDialog = false
                extractTargetZip = null
            },
            icon = { Icon(Icons.Default.Lock, contentDescription = null) },
            title = { Text("Encrypted ZIP") },
            text = {
                Column {
                    Text(
                        text = "Enter password for ${extractTargetZip?.name}:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = extractZipPassword,
                        onValueChange = { extractZipPassword = it },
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
                        val file = extractTargetZip ?: return@TextButton
                        val pwd = extractZipPassword
                        showExtractZipDialog = false
                        extractTargetZip = null
                        viewModel.extractZipDirectly(file, pwd.ifEmpty { null })
                    }
                ) {
                    Text("Extract")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showExtractZipDialog = false
                        extractTargetZip = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun shareSearchFiles(context: Context, files: List<File>) {
    if (files.isEmpty()) return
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
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        context.startActivity(Intent.createChooser(intent, "Share files"))
    } catch (e: Exception) {
        Toast.makeText(context, "Cannot share files: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
    }
}
