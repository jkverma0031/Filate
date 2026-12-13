package com.chiezy.filemanager.ui.cloud

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Login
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class CloudProvider(
    val id: String,
    val name: String,
    val subtitle: String,
    val brandColor: Color
)

private val CLOUD_PROVIDERS = listOf(
    CloudProvider("google_drive", "Google Drive", "Access your Google Drive files & folders", Color(0xFF4285F4)),
    CloudProvider("onedrive", "Microsoft OneDrive", "Connect your OneDrive cloud storage", Color(0xFF0078D4)),
    CloudProvider("dropbox", "Dropbox", "Sync and manage your Dropbox files", Color(0xFF0061FF))
)

private const val CLOUD_PREFS = "cloud_storage_providers_prefs"

private fun getProviderUri(context: Context, providerId: String): Uri? {
    val prefs = context.getSharedPreferences(CLOUD_PREFS, Context.MODE_PRIVATE)
    val raw = prefs.getString("uri_$providerId", null) ?: return null
    val persisted = context.contentResolver.persistedUriPermissions.map { it.uri.toString() }.toSet()
    return if (raw in persisted) runCatching { Uri.parse(raw) }.getOrNull() else null
}

private fun saveProviderUri(context: Context, providerId: String, uri: Uri) {
    val prefs = context.getSharedPreferences(CLOUD_PREFS, Context.MODE_PRIVATE)
    prefs.edit().putString("uri_$providerId", uri.toString()).apply()
}

private fun removeProviderUri(context: Context, providerId: String) {
    val prefs = context.getSharedPreferences(CLOUD_PREFS, Context.MODE_PRIVATE)
    val raw = prefs.getString("uri_$providerId", null)
    if (raw != null) {
        prefs.edit().remove("uri_$providerId").apply()
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                Uri.parse(raw),
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudStorageScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var connectingProviderId by remember { mutableStateOf<String?>(null) }
    var activeProvider by remember { mutableStateOf<CloudProvider?>(null) }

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
        val pId = connectingProviderId
        if (uri != null && pId != null) {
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
            saveProviderUri(context, pId, uri)
            val provider = CLOUD_PROVIDERS.find { it.id == pId }
            activeProvider = provider
            DocumentFile.fromTreeUri(context, uri)?.let { root ->
                navStack.clear()
                navStack.add(root)
            }
        }
        connectingProviderId = null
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
                        text = if (activeProvider != null) "${activeProvider?.name} ${currentDir?.name?.let { "• $it" } ?: ""}" else "Cloud Storage",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (navStack.size > 1) {
                            navStack.removeAt(navStack.lastIndex)
                        } else if (navStack.size == 1) {
                            navStack.clear()
                            activeProvider = null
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
        }
    ) { padding ->
        if (currentDir == null) {
            // Providers Selection Screen (Google Drive, OneDrive, Dropbox)
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Text(
                        text = "Connect Your Cloud Accounts",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Sign in to view and manage your actual files in Google Drive, OneDrive, or Dropbox.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                items(CLOUD_PROVIDERS, key = { it.id }) { provider ->
                    val savedUri = remember(provider.id, refreshTick) { getProviderUri(context, provider.id) }
                    val isConnected = savedUri != null

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, if (isConnected) provider.brandColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = provider.brandColor.copy(alpha = 0.16f),
                                    modifier = Modifier.size(46.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Cloud,
                                            contentDescription = null,
                                            tint = provider.brandColor,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = provider.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (isConnected) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Connected",
                                                tint = Color(0xFF10B981),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (isConnected) "Signed in · Tap to view cloud files" else provider.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (isConnected && savedUri != null) {
                                    Button(
                                        onClick = {
                                            DocumentFile.fromTreeUri(context, savedUri)?.let { root ->
                                                activeProvider = provider
                                                navStack.clear()
                                                navStack.add(root)
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = provider.brandColor),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("View Files", fontWeight = FontWeight.Bold)
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            removeProviderUri(context, provider.id)
                                            refreshTick++
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.LinkOff, contentDescription = "Sign Out", modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Sign Out")
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            connectingProviderId = provider.id
                                            connectCloudLauncher.launch(null)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = provider.brandColor),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Sign In to ${provider.name}", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Cloud Files & Folders Browser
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
                                    tint = if (entry.isDirectory) (activeProvider?.brandColor ?: MaterialTheme.colorScheme.primary) else MaterialTheme.colorScheme.onSurfaceVariant,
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
