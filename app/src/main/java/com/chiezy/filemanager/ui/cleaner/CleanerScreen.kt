package com.chiezy.filemanager.ui.cleaner

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chiezy.filemanager.data.model.CleanerCategoryType
import com.chiezy.filemanager.data.model.CleanerItem
import com.chiezy.filemanager.data.model.DuplicateGroup
import com.chiezy.filemanager.util.FormatUtils
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CleanerScreen(
    onNavigateBack: () -> Unit = {},
    viewModel: CleanerViewModel = viewModel()
) {
    val scanResult by viewModel.scanResult.collectAsStateWithLifecycle()
    val selectedFiles by viewModel.selectedFiles.collectAsStateWithLifecycle()

    var showConfirmCleanDialog by remember { mutableStateOf(false) }

    // Expanded state for the 4 categories
    var junkExpanded by remember { mutableStateOf(true) }
    var duplicatesExpanded by remember { mutableStateOf(true) }
    var largeFilesExpanded by remember { mutableStateOf(false) }
    var emptyFoldersExpanded by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Storage Cleaner") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        bottomBar = {
            if (!scanResult.isScanning && selectedFiles.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Button(
                            onClick = { showConfirmCleanDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Clean Now (${viewModel.formattedSelectedBytes})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (scanResult.isScanning) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(modifier = Modifier.size(54.dp))
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = "Analyzing storage...",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Finding junk, duplicates, and large files",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Top Summary Header Card
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.CleaningServices,
                                contentDescription = null,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "${scanResult.formattedTotalRecoverable} can be cleaned",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${selectedFiles.size} items selected",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                // ── Category 1: Junk & Temp Files ──
                item {
                    val junkBytes = scanResult.junkFiles.sumOf { it.size }
                    val isAllJunkSelected = scanResult.junkFiles.isNotEmpty() &&
                            scanResult.junkFiles.all { selectedFiles.contains(it.file) }

                    ExpandableCategoryCard(
                        title = "Junk & Temporary Files",
                        subtitle = "${scanResult.junkFiles.size} files · ${FormatUtils.formatBytes(junkBytes)}",
                        icon = Icons.Default.DeleteSweep,
                        iconTint = Color(0xFFF44336),
                        isExpanded = junkExpanded,
                        onHeaderClick = { junkExpanded = !junkExpanded },
                        isChecked = isAllJunkSelected,
                        onCheckedChange = { viewModel.toggleCategorySelection(CleanerCategoryType.JUNK, it) }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            scanResult.junkFiles.forEach { item ->
                                val isSelected = selectedFiles.contains(item.file)
                                CleanerFileRow(
                                    name = item.file.name,
                                    subtitle = item.formattedSize,
                                    isSelected = isSelected,
                                    onToggle = { viewModel.toggleFileSelection(item.file) }
                                )
                            }
                        }
                    }
                }

                // ── Category 2: Duplicate Files ──
                item {
                    val dupBytes = scanResult.duplicateGroups.sumOf { it.totalDuplicateBytes }
                    val totalDupFiles = scanResult.duplicateGroups.sumOf { it.duplicates.size }
                    val isAllDupsSelected = scanResult.duplicateGroups.isNotEmpty() &&
                            scanResult.duplicateGroups.all { g -> g.duplicates.all { selectedFiles.contains(it) } }

                    ExpandableCategoryCard(
                        title = "Duplicate Files",
                        subtitle = "$totalDupFiles duplicates · ${FormatUtils.formatBytes(dupBytes)}",
                        icon = Icons.Default.ContentCopy,
                        iconTint = Color(0xFFFF9800),
                        isExpanded = duplicatesExpanded,
                        onHeaderClick = { duplicatesExpanded = !duplicatesExpanded },
                        isChecked = isAllDupsSelected,
                        onCheckedChange = { viewModel.toggleCategorySelection(CleanerCategoryType.DUPLICATES, it) }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            scanResult.duplicateGroups.forEach { group ->
                                Card(
                                    shape = RoundedCornerShape(10.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "Original: ${group.original.name}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = FormatUtils.formatBytes(group.sizePerFile),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        group.duplicates.forEach { dupFile ->
                                            val isSelected = selectedFiles.contains(dupFile)
                                            CleanerFileRow(
                                                name = "Duplicate: ${dupFile.name}",
                                                subtitle = dupFile.parent ?: "",
                                                isSelected = isSelected,
                                                onToggle = { viewModel.toggleFileSelection(dupFile) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ── Category 3: Large Files (> 100 MB) ──
                item {
                    val largeBytes = scanResult.largeFiles.sumOf { it.size }
                    val isAllLargeSelected = scanResult.largeFiles.isNotEmpty() &&
                            scanResult.largeFiles.all { selectedFiles.contains(it.file) }

                    ExpandableCategoryCard(
                        title = "Large Files (> 100 MB)",
                        subtitle = "${scanResult.largeFiles.size} files · ${FormatUtils.formatBytes(largeBytes)}",
                        icon = Icons.AutoMirrored.Filled.InsertDriveFile,
                        iconTint = Color(0xFF2196F3),
                        isExpanded = largeFilesExpanded,
                        onHeaderClick = { largeFilesExpanded = !largeFilesExpanded },
                        isChecked = isAllLargeSelected,
                        onCheckedChange = { viewModel.toggleCategorySelection(CleanerCategoryType.LARGE_FILES, it) }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            scanResult.largeFiles.forEach { item ->
                                val isSelected = selectedFiles.contains(item.file)
                                CleanerFileRow(
                                    name = item.file.name,
                                    subtitle = item.formattedSize,
                                    isSelected = isSelected,
                                    onToggle = { viewModel.toggleFileSelection(item.file) }
                                )
                            }
                        }
                    }
                }

                // ── Category 4: Empty Folders ──
                item {
                    val isAllEmptySelected = scanResult.emptyFolders.isNotEmpty() &&
                            scanResult.emptyFolders.all { selectedFiles.contains(it.file) }

                    ExpandableCategoryCard(
                        title = "Empty Folders",
                        subtitle = "${scanResult.emptyFolders.size} folders",
                        icon = Icons.Default.FolderOpen,
                        iconTint = Color(0xFF9C27B0),
                        isExpanded = emptyFoldersExpanded,
                        onHeaderClick = { emptyFoldersExpanded = !emptyFoldersExpanded },
                        isChecked = isAllEmptySelected,
                        onCheckedChange = { viewModel.toggleCategorySelection(CleanerCategoryType.EMPTY_FOLDERS, it) }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            scanResult.emptyFolders.forEach { item ->
                                val isSelected = selectedFiles.contains(item.file)
                                CleanerFileRow(
                                    name = item.file.name,
                                    subtitle = item.file.path,
                                    isSelected = isSelected,
                                    onToggle = { viewModel.toggleFileSelection(item.file) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Clean Confirmation Dialog
    if (showConfirmCleanDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmCleanDialog = false },
            title = { Text("Clean Selected Items?") },
            text = {
                Text(
                    "You are about to delete ${selectedFiles.size} selected items (${viewModel.formattedSelectedBytes}). This action cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmCleanDialog = false
                        viewModel.cleanSelected {
                            // Handled via ViewModel toast
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Clean Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmCleanDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ExpandableCategoryCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    isExpanded: Boolean,
    onHeaderClick: () -> Unit,
    isChecked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onHeaderClick),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(iconTint.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Checkbox(
                    checked = isChecked,
                    onCheckedChange = onCheckedChange
                )

                Icon(
                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    HorizontalDivider(modifier = Modifier.padding(bottom = 10.dp))
                    content()
                }
            }
        }
    }
}

@Composable
private fun CleanerFileRow(
    name: String,
    subtitle: String,
    isSelected: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = isSelected,
            onCheckedChange = { onToggle() },
            modifier = Modifier.size(32.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
