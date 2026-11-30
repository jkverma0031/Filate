package com.chiezy.filemanager.ui.components

import android.os.Environment
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.chiezy.filemanager.data.repository.StorageDevice
import com.chiezy.filemanager.data.repository.StorageRepository
import com.chiezy.filemanager.data.repository.StorageVolumeKind
import java.io.File

@Composable
fun StorageFolderPickerDialog(
    title: String = "Select Destination Folder",
    initialPath: String = Environment.getExternalStorageDirectory().absolutePath,
    onDismiss: () -> Unit,
    onFolderSelected: (File) -> Unit
) {
    val context = LocalContext.current
    val storageRepo = remember { StorageRepository(context) }
    val storageDevices = remember { mutableStateListOf<StorageDevice>() }

    LaunchedEffect(Unit) {
        val loaded = storageRepo.getStorageDevices()
        storageDevices.clear()
        storageDevices.addAll(loaded)
    }

    val primaryInternal = remember { Environment.getExternalStorageDirectory() }
    var activeDevice by remember(storageDevices.size) {
        val initialFile = File(initialPath)
        val matched = storageDevices.firstOrNull { dev ->
            initialPath.startsWith(dev.path)
        }
        mutableStateOf(matched ?: storageDevices.firstOrNull() ?: StorageDevice(
            id = "internal_0",
            name = "Internal Storage",
            path = primaryInternal.absolutePath,
            isRemovable = false,
            storageInfo = com.chiezy.filemanager.data.model.StorageInfo(),
            kind = StorageVolumeKind.INTERNAL
        ))
    }

    var currentDir by remember(initialPath, activeDevice.path) {
        val f = File(initialPath)
        if (f.exists() && f.isDirectory && f.absolutePath.startsWith(activeDevice.path)) {
            mutableStateOf(f)
        } else {
            mutableStateOf(File(activeDevice.path))
        }
    }

    var refreshTrigger by remember { mutableIntStateOf(0) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    val folders = remember(currentDir.absolutePath, refreshTrigger) {
        currentDir.listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.sortedBy { it.name.lowercase() }
            ?: emptyList()
    }

    val isAtVolumeRoot = remember(currentDir.absolutePath, activeDevice.path) {
        try {
            currentDir.canonicalPath == File(activeDevice.path).canonicalPath
        } catch (_: Exception) {
            currentDir.absolutePath == activeDevice.path
        }
    }
    val canGoUp = !isAtVolumeRoot && currentDir.parentFile != null

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(vertical = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (canGoUp) {
                        IconButton(onClick = { currentDir.parentFile?.let { currentDir = it } }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Up")
                        }
                    } else {
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val displayPath = remember(currentDir.absolutePath, activeDevice.name) {
                            val rel = currentDir.absolutePath.removePrefix(activeDevice.path)
                            if (rel.isBlank()) activeDevice.name else "${activeDevice.name}$rel"
                        }
                        Text(
                            text = displayPath,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!isAtVolumeRoot) {
                        TextButton(onClick = { currentDir = File(activeDevice.path) }) {
                            Text("Root", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    IconButton(onClick = {
                        newFolderName = ""
                        showNewFolderDialog = true
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.CreateNewFolder,
                            contentDescription = "New Folder",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                HorizontalDivider()

                // Storage Volume Switcher Chips (Internal, SD, USB Drive 1, USB Drive 2, etc.)
                if (storageDevices.size > 1) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) {
                        items(storageDevices, key = { it.id }) { dev ->
                            val isSelected = dev.path == activeDevice.path
                            val icon = when (dev.kind) {
                                StorageVolumeKind.INTERNAL -> Icons.Rounded.PhoneAndroid
                                StorageVolumeKind.USB_DRIVE -> Icons.Rounded.Build
                                StorageVolumeKind.SD_CARD, StorageVolumeKind.EXTERNAL -> Icons.Rounded.SdCard
                            }
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    activeDevice = dev
                                    currentDir = File(dev.path)
                                },
                                label = { Text(dev.name, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                leadingIcon = {
                                    Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                    }
                    HorizontalDivider()
                }

                // Folder List
                if (folders.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No subfolders in ${activeDevice.name}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .padding(vertical = 4.dp)
                    ) {
                        items(folders, key = { it.absolutePath }) { folder ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { currentDir = folder }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = Color(0xFFF5A623),
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Footer Actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onFolderSelected(currentDir) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Select Here")
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("New Folder") },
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
                        val trimmed = newFolderName.trim()
                        if (trimmed.isNotEmpty()) {
                            val newDir = File(currentDir, trimmed)
                            if (!newDir.exists()) newDir.mkdirs()
                            currentDir = newDir
                            refreshTrigger++
                        }
                        showNewFolderDialog = false
                    }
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
}
