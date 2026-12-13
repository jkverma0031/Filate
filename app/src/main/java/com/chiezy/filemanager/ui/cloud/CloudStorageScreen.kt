package com.chiezy.filemanager.ui.cloud

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val CLOUD_PREFS = "cloud_storage_prefs"
private const val KEY_CLOUD_URIS = "connected_cloud_uris"

private fun loadConnectedCloudUris(context: Context): List<Uri> {
    val prefs = context.getSharedPreferences(CLOUD_PREFS, Context.MODE_PRIVATE)
    val raw = prefs.getStringSet(KEY_CLOUD_URIS, emptySet()) ?: emptySet()
    val persisted = context.contentResolver.persistedUriPermissions.map { it.uri.toString() }.toSet()
    return raw.filter { it in persisted }.mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
}

private fun saveConnectedCloudUri(context: Context, uri: Uri) {
    val prefs = context.getSharedPreferences(CLOUD_PREFS, Context.MODE_PRIVATE)
    val current = (prefs.getStringSet(KEY_CLOUD_URIS, emptySet()) ?: emptySet()).toMutableSet()
    current.add(uri.toString())
    prefs.edit().putStringSet(KEY_CLOUD_URIS, current).apply()
}

private fun removeConnectedCloudUri(context: Context, uri: Uri) {
    val prefs = context.getSharedPreferences(CLOUD_PREFS, Context.MODE_PRIVATE)
    val current = (prefs.getStringSet(KEY_CLOUD_URIS, emptySet()) ?: emptySet()).toMutableSet()
    current.remove(uri.toString())
    prefs.edit().putStringSet(KEY_CLOUD_URIS, current).apply()
    runCatching {
        context.contentResolver.releasePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudStorageScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var connectedRoots by remember { mutableStateOf(loadConnectedCloudUris(context)) }
    val navStack = remember { mutableStateListOf<DocumentFile>() }
    var currentEntries by remember { mutableStateOf<List<DocumentFile>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableStateOf(0) }

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<DocumentFile?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<DocumentFile?>(null) }

    val currentDir = navStack.lastOrNull()

    LaunchedEffect(currentDir, refreshTick) {
        if (currentDir == null) {
            currentEntries = emptyList()
            return@LaunchedEffect
        }
        isLoading = true
        currentEntries = withContext(Dispatchers.IO) {
            currentDir.listFiles()
                .sortedWith(compareByDescending<DocumentFile> { it.isDirectory }.thenBy { it.name?.lowercase() ?: "" })
        }
        isLoading = false
    }

    val connectCloudLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }.onFailure {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            saveConnectedCloudUri(context, uri)
            connectedRoots = loadConnectedCloudUris(context)
            DocumentFile.fromTreeUri(context, uri)?.let { root ->
                navStack.clear()
                navStack.add(root)
            }
        }
    }

    val uploadFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { sourceUri ->
        val dir = currentDir ?: return@rememberLauncherForActivityResult
        if (sourceUri != null) {
            scope.launch(Dispatchers.IO) {
                val mime = context.contentResolver.getType(sourceUri) ?: "application/octet-stream"
                var displayName = "uploaded_file"
                context.contentResolver.query(sourceUri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        displayName = c.getString(0) ?: displayName
                    }
                }
                val created = dir.createFile(mime, displayName)
                val ok = if (created != null) {
                    runCatching {
                        context.contentResolver.openInputStream(sourceUri)?.use { input ->
                            context.contentResolver.openOutputStream(created.uri)?.use { output ->
                                input.copyTo(output)
                            }
                        }
                        true
                    }.getOrDefault(false)
                } else false

                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        context,
                        if (ok) "Uploaded $displayName" else "Failed to upload file",
                        Toast.LENGTH_SHORT
                    ).show()
                    if (ok) refreshTick++
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = currentDir?.name ?: "Cloud Storage",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (navStack.isNotEmpty()) {
                            navStack.removeAt(navStack.lastIndex)
                        } else {
                            onNavigateBack()
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (currentDir != null) {
                        IconButton(onClick = {
                            newFolderName = ""
                            showNewFolderDialog = true
                        }) {
                            Icon(Icons.Rounded.CreateNewFolder, contentDescription = "New Folder")
                        }
                        IconButton(onClick = { uploadFileLauncher.launch(arrayOf("*/*")) }) {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = "Upload File")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (currentDir == null) {
                FloatingActionButton(onClick = { connectCloudLauncher.launch(null) }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Connect Cloud Drive")
                }
            }
        }
    ) { padding ->
        if (currentDir == null) {
            if (connectedRoots.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cloud,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(64.dp)
                        )
                        Text(
                            text = "Connect Your Cloud Drive",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Sign in to Google Drive, OneDrive, Dropbox, or any cloud provider on your device to browse, open, rename, upload, and delete real cloud files.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(onClick = { connectCloudLauncher.launch(null) }) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sign In & Connect Cloud Folder")
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(connectedRoots, key = { it.toString() }) { rootUri ->
                        val doc = remember(rootUri) { DocumentFile.fromTreeUri(context, rootUri) }
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (doc != null) {
                                        navStack.clear()
                                        navStack.add(doc)
                                    }
                                },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Cloud,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(30.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = doc?.name ?: rootUri.authority ?: "Cloud Drive",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = rootUri.authority ?: "Connected Cloud Storage",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = {
                                    removeConnectedCloudUri(context, rootUri)
                                    connectedRoots = loadConnectedCloudUris(context)
                                }) {
                                    Icon(Icons.Rounded.LinkOff, contentDescription = "Disconnect")
                                }
                            }
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = { connectCloudLauncher.launch(null) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Connect Another Cloud Account")
                        }
                    }
                }
            }
        } else {
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (currentEntries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "This cloud folder is empty",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(currentEntries, key = { it.uri.toString() }) { entry ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (entry.isDirectory) {
                                        navStack.add(entry)
                                    } else {
                                        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(entry.uri, entry.type ?: "*/*")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        runCatching { context.startActivity(viewIntent) }
                                            .onFailure {
                                                Toast.makeText(context, "No app available to open this file", Toast.LENGTH_SHORT).show()
                                            }
                                    }
                                },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.InsertDriveFile,
                                    contentDescription = null,
                                    tint = if (entry.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.name ?: "Unnamed",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!entry.isDirectory) {
                                        Text(
                                            text = android.text.format.Formatter.formatShortFileSize(context, entry.length()),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = {
                                    renameTarget = entry
                                    renameText = entry.name ?: ""
                                }) {
                                    Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = "Rename")
                                }
                                IconButton(onClick = { deleteTarget = entry }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewFolderDialog && currentDir != null) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("New Cloud Folder") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Folder name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = newFolderName.trim()
                    showNewFolderDialog = false
                    if (name.isNotEmpty()) {
                        scope.launch(Dispatchers.IO) {
                            val created = currentDir.createDirectory(name) != null
                            withContext(Dispatchers.Main) {
                                Toast.makeText(
                                    context,
                                    if (created) "Created $name" else "Could not create folder",
                                    Toast.LENGTH_SHORT
                                ).show()
                                if (created) refreshTick++
                            }
                        }
                    }
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") }
            }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("New name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = renameText.trim()
                    renameTarget = null
                    if (name.isNotEmpty()) {
                        scope.launch(Dispatchers.IO) {
                            val ok = target.renameTo(name)
                            withContext(Dispatchers.Main) {
                                Toast.makeText(
                                    context,
                                    if (ok) "Renamed to $name" else "Rename not supported by provider",
                                    Toast.LENGTH_SHORT
                                ).show()
                                if (ok) refreshTick++
                            }
                        }
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete ${target.name ?: "item"}?") },
            text = { Text("This will delete the item from your cloud storage.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    scope.launch(Dispatchers.IO) {
                        val ok = target.delete()
                        withContext(Dispatchers.Main) {
                            Toast.makeText(
                                context,
                                if (ok) "Deleted" else "Delete failed",
                                Toast.LENGTH_SHORT
                            ).show()
                            if (ok) refreshTick++
                        }
                    }
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }
}
