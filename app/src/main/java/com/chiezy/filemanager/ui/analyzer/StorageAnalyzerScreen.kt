package com.chiezy.filemanager.ui.analyzer

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chiezy.filemanager.data.repository.RecycleBinRepository
import com.chiezy.filemanager.data.repository.StorageDevice
import com.chiezy.filemanager.data.repository.StorageRepository
import com.chiezy.filemanager.ui.theme.LocalThemeStyle
import com.chiezy.filemanager.ui.theme.shortListStretch
import com.chiezy.filemanager.util.FileCategory
import com.chiezy.filemanager.util.FileUtils
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private data class CategoryBreakdownItem(
    val label: String,
    val bytes: Long,
    val count: Int,
    val color: Color,
    val icon: ImageVector
)

private data class FolderSizeItem(
    val name: String,
    val path: String,
    val bytes: Long,
    val fileCount: Int
)

private data class LargeFileEntry(
    val name: String,
    val path: String,
    val bytes: Long
)

private data class StorageAnalysisReport(
    val scannedBytes: Long,
    val categories: List<CategoryBreakdownItem>,
    val topFolders: List<FolderSizeItem>,
    val largeFiles: List<LargeFileEntry>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageAnalyzerScreen(
    onNavigateBack: () -> Unit,
    onNavigateToBrowser: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val storageRepo = remember { StorageRepository(context) }

    var devices by remember { mutableStateOf<List<StorageDevice>>(emptyList()) }
    var selectedDeviceIndex by remember { mutableIntStateOf(0) }
    var isScanning by remember { mutableStateOf(true) }
    var report by remember { mutableStateOf<StorageAnalysisReport?>(null) }
    var filePendingDelete by remember { mutableStateOf<LargeFileEntry?>(null) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        devices = storageRepo.getStorageDevices()
    }

    val activeDevice = devices.getOrNull(selectedDeviceIndex)

    LaunchedEffect(activeDevice?.path, refreshTrigger) {
        val dev = activeDevice ?: return@LaunchedEffect
        isScanning = true
        report = scanVolumeStorage(File(dev.path))
        isScanning = false
    }

    val listState = rememberLazyListState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.PieChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Storage Analysis", fontWeight = FontWeight.Bold)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { refreshTrigger++ }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Rescan")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (devices.size > 1) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(devices.indices.toList()) { idx ->
                        val dev = devices[idx]
                        FilterChip(
                            selected = idx == selectedDeviceIndex,
                            onClick = { selectedDeviceIndex = idx },
                            label = { Text(dev.name) }
                        )
                    }
                }
            }

            if (isScanning) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator()
                        Text("Analyzing storage folders & files...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else {
                val rep = report
                val dev = activeDevice
                if (rep != null && dev != null) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .shortListStretch { listState.canScrollForward || listState.canScrollBackward },
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Summary & Stacked Breakdown Bar
                        item {
                            StorageBreakdownSummaryCard(device = dev, report = rep)
                        }

                        // Category Breakdown
                        item {
                            Text(
                                text = "By File Category",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        items(rep.categories, key = { it.label }) { cat ->
                            val pct = if (rep.scannedBytes > 0L) ((cat.bytes * 100f) / rep.scannedBytes).toInt() else 0
                            CategoryBreakdownRow(cat, pct)
                        }

                        // Largest Folders
                        if (rep.topFolders.isNotEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Largest Folders",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            items(rep.topFolders, key = { it.path }) { folder ->
                                FolderUsageRow(
                                    folder = folder,
                                    totalScanned = rep.scannedBytes.coerceAtLeast(1L),
                                    onClick = { onNavigateToBrowser(folder.path) }
                                )
                            }
                        }

                        // Largest Files
                        if (rep.largeFiles.isNotEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Largest Files",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            items(rep.largeFiles, key = { it.path }) { fileEntry ->
                                LargeFileRow(
                                    entry = fileEntry,
                                    onOpenFolder = {
                                        File(fileEntry.path).parentFile?.let { onNavigateToBrowser(it.absolutePath) }
                                    },
                                    onDelete = { filePendingDelete = fileEntry }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    filePendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { filePendingDelete = null },
            title = { Text("Move to Trash?", fontWeight = FontWeight.Bold) },
            text = { Text("Move \"${target.name}\" (${FormatUtils.formatBytes(target.bytes)}) to Trash?") },
            confirmButton = {
                Button(
                    onClick = {
                        filePendingDelete = null
                        scope.launch(Dispatchers.IO) {
                            val res = RecycleBinRepository(context).moveToTrash(File(target.path))
                            withContext(Dispatchers.Main) {
                                if (res.isSuccess) {
                                    Toast.makeText(context, "Moved to Trash", Toast.LENGTH_SHORT).show()
                                    refreshTrigger++
                                } else {
                                    Toast.makeText(context, "Failed to move to Trash", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { filePendingDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StorageBreakdownSummaryCard(
    device: StorageDevice,
    report: StorageAnalysisReport
) {
    val themeStyle = LocalThemeStyle.current
    Surface(
        shape = themeStyle.tileShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(themeStyle.cardBorderWidth, themeStyle.cardBorderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(device.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${device.storageInfo.usedFormatted} used of ${device.storageInfo.totalFormatted}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${(device.storageInfo.progress * 100).toInt()}%",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Segmented stacked bar
            val totalScanned = report.scannedBytes.coerceAtLeast(1L).toFloat()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                report.categories.filter { it.bytes > 0L }.forEach { cat ->
                    val weight = (cat.bytes / totalScanned).coerceAtLeast(0.02f)
                    Box(
                        modifier = Modifier
                            .weight(weight)
                            .fillMaxHeight()
                            .background(cat.color)
                    )
                }
            }

            Text(
                text = "Analyzed ${FormatUtils.formatBytes(report.scannedBytes)} across accessible files · ${device.storageInfo.freeFormatted} free",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CategoryBreakdownRow(item: CategoryBreakdownItem, percent: Int) {
    val themeStyle = LocalThemeStyle.current
    Surface(
        shape = themeStyle.tileShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(themeStyle.cardBorderWidth, themeStyle.cardBorderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(themeStyle.iconContainerShape)
                    .background(item.color.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(item.icon, contentDescription = null, tint = item.color, modifier = Modifier.size(19.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text("${item.count} files · $percent%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                text = FormatUtils.formatBytes(item.bytes),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun FolderUsageRow(folder: FolderSizeItem, totalScanned: Long, onClick: () -> Unit) {
    val themeStyle = LocalThemeStyle.current
    val pct = ((folder.bytes.toFloat() / totalScanned) * 100f).toInt().coerceIn(0, 100)
    Surface(
        onClick = onClick,
        shape = themeStyle.tileShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(themeStyle.cardBorderWidth, themeStyle.cardBorderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Folder, contentDescription = null, tint = Color(0xFFF5A623), modifier = Modifier.size(26.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(folder.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${folder.fileCount} items · $pct%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(FormatUtils.formatBytes(folder.bytes), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun LargeFileRow(entry: LargeFileEntry, onOpenFolder: () -> Unit, onDelete: () -> Unit) {
    val themeStyle = LocalThemeStyle.current
    Surface(
        shape = themeStyle.tileShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(themeStyle.cardBorderWidth, themeStyle.cardBorderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenFolder)
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.InsertDriveFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(entry.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(FormatUtils.formatBytes(entry.bytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Move to Trash", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

private suspend fun scanVolumeStorage(root: File): StorageAnalysisReport = withContext(Dispatchers.IO) {
    var videoBytes = 0L; var videoCount = 0
    var imageBytes = 0L; var imageCount = 0
    var audioBytes = 0L; var audioCount = 0
    var docBytes = 0L; var docCount = 0
    var apkBytes = 0L; var apkCount = 0
    var archiveBytes = 0L; var archiveCount = 0
    var otherBytes = 0L; var otherCount = 0

    val topLevelFolders = mutableListOf<FolderSizeItem>()
    val largeFiles = mutableListOf<LargeFileEntry>()

    fun walkDir(dir: File, depth: Int): Pair<Long, Int> {
        if (depth > 8) return 0L to 0
        val children = dir.listFiles() ?: return 0L to 0
        var dirBytes = 0L
        var dirCount = 0
        for (child in children) {
            if (child.name == ".RecycleBin" || child.name == ".PrivateVault") continue
            if (child.isDirectory) {
                val (subBytes, subCount) = walkDir(child, depth + 1)
                dirBytes += subBytes
                dirCount += subCount
                if (depth == 0 && subBytes > 0L) {
                    topLevelFolders.add(FolderSizeItem(child.name, child.absolutePath, subBytes, subCount))
                }
            } else {
                val len = child.length().coerceAtLeast(0L)
                dirBytes += len
                dirCount++
                if (len >= 512 * 1024L) {
                    largeFiles.add(LargeFileEntry(child.name, child.absolutePath, len))
                }
                when (FileUtils.getCategory(child)) {
                    FileCategory.VIDEOS -> { videoBytes += len; videoCount++ }
                    FileCategory.IMAGES -> { imageBytes += len; imageCount++ }
                    FileCategory.AUDIO -> { audioBytes += len; audioCount++ }
                    FileCategory.DOCUMENTS -> { docBytes += len; docCount++ }
                    FileCategory.APKS -> { apkBytes += len; apkCount++ }
                    FileCategory.ARCHIVES -> { archiveBytes += len; archiveCount++ }
                    else -> { otherBytes += len; otherCount++ }
                }
            }
        }
        return dirBytes to dirCount
    }

    val (totalScanned, _) = walkDir(root, 0)

    val categories = listOf(
        CategoryBreakdownItem("Videos", videoBytes, videoCount, Color(0xFFE91E63), Icons.Rounded.Videocam),
        CategoryBreakdownItem("Images", imageBytes, imageCount, Color(0xFF4CAF50), Icons.Rounded.Image),
        CategoryBreakdownItem("Documents", docBytes, docCount, Color(0xFF2196F3), Icons.Rounded.Description),
        CategoryBreakdownItem("Audio", audioBytes, audioCount, Color(0xFF9C27B0), Icons.Rounded.AudioFile),
        CategoryBreakdownItem("Archives", archiveBytes, archiveCount, Color(0xFFFF9800), Icons.Rounded.FolderZip),
        CategoryBreakdownItem("APKs", apkBytes, apkCount, Color(0xFF00BFA5), Icons.Rounded.Android),
        CategoryBreakdownItem("Other", otherBytes, otherCount, Color(0xFF64748B), Icons.Rounded.InsertDriveFile)
    ).sortedByDescending { it.bytes }

    StorageAnalysisReport(
        scannedBytes = totalScanned,
        categories = categories,
        topFolders = topLevelFolders.sortedByDescending { it.bytes }.take(15),
        largeFiles = largeFiles.sortedByDescending { it.bytes }.take(25)
    )
}
