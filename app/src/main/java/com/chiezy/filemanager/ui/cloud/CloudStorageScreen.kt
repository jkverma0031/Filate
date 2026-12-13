package com.chiezy.filemanager.ui.cloud

import android.accounts.AccountManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.provider.Settings
import android.text.format.Formatter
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chiezy.filemanager.data.cloud.CloudProvider

private const val PREFS_NAME = "cloud_provider_docs_prefs"
private const val KEY_ACCOUNT_PREFIX = "account_"
private const val KEY_URIS_PREFIX = "uris_"

private data class CloudDocumentEntry(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    val mimeType: String
)

private fun providerAuthorities(provider: CloudProvider): List<String> = when (provider) {
    CloudProvider.GOOGLE_DRIVE -> listOf("com.google.android.apps.docs.storage")
    CloudProvider.ONEDRIVE -> listOf("com.microsoft.skydrive.content.StorageAccessProvider")
    CloudProvider.DROPBOX -> listOf("com.dropbox.android.provider.document", "com.dropbox.android.FileCache")
}

private fun providerAccountTypes(provider: CloudProvider): Array<String> = when (provider) {
    CloudProvider.GOOGLE_DRIVE -> arrayOf("com.google")
    CloudProvider.ONEDRIVE -> arrayOf("com.microsoft.msa", "com.microsoft.workaccount", "com.microsoft.outlook.account")
    CloudProvider.DROPBOX -> arrayOf("com.dropbox.android.account")
}

private fun providerPackageName(provider: CloudProvider): String = when (provider) {
    CloudProvider.GOOGLE_DRIVE -> "com.google.android.apps.docs"
    CloudProvider.ONEDRIVE -> "com.microsoft.skydrive"
    CloudProvider.DROPBOX -> "com.dropbox.android"
}

private fun resolveProviderRootsUri(context: Context, provider: CloudProvider): Uri? {
    val pm = context.packageManager
    val authority = providerAuthorities(provider).firstOrNull { auth ->
        pm.resolveContentProvider(auth, 0) != null
    } ?: return null
    return DocumentsContract.buildRootsUri(authority)
}

private fun saveAccountName(context: Context, provider: CloudProvider, accountName: String) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit().putString(KEY_ACCOUNT_PREFIX + provider.id, accountName).apply()
}

private fun loadAccountName(context: Context, provider: CloudProvider): String? {
    return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_ACCOUNT_PREFIX + provider.id, null)
}

private fun saveProviderUris(context: Context, provider: CloudProvider, uris: List<Uri>) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val current = (prefs.getStringSet(KEY_URIS_PREFIX + provider.id, emptySet()) ?: emptySet()).toMutableSet()
    uris.forEach { current.add(it.toString()) }
    prefs.edit().putStringSet(KEY_URIS_PREFIX + provider.id, current).apply()
}

private fun removeProviderUri(context: Context, provider: CloudProvider, uri: Uri) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val current = (prefs.getStringSet(KEY_URIS_PREFIX + provider.id, emptySet()) ?: emptySet()).toMutableSet()
    current.remove(uri.toString())
    prefs.edit().putStringSet(KEY_URIS_PREFIX + provider.id, current).apply()
}

private fun loadProviderDocs(context: Context, provider: CloudProvider): List<CloudDocumentEntry> {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val raw = prefs.getStringSet(KEY_URIS_PREFIX + provider.id, emptySet()) ?: emptySet()
    return raw.mapNotNull { str ->
        val uri = runCatching { Uri.parse(str) }.getOrNull() ?: return@mapNotNull null
        var name = uri.lastPathSegment ?: "Cloud File"
        var size = 0L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    c.getString(0)?.let { if (it.isNotBlank()) name = it }
                    size = c.getLong(1)
                }
            }
        }
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull() ?: "*/*"
        CloudDocumentEntry(uri = uri, name = name, sizeBytes = size, mimeType = mime)
    }.sortedBy { it.name.lowercase() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudStorageScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    var activeProvider by remember { mutableStateOf<CloudProvider?>(null) }
    var pendingPickerProvider by remember { mutableStateOf<CloudProvider?>(null) }
    var pendingAccountProvider by remember { mutableStateOf<CloudProvider?>(null) }
    var docs by remember { mutableStateOf<List<CloudDocumentEntry>>(emptyList()) }
    var renameTarget by remember { mutableStateOf<CloudDocumentEntry?>(null) }
    var renameText by remember { mutableStateOf("") }
    var accountDialogProvider by remember { mutableStateOf<CloudProvider?>(null) }

    fun refreshDocs(provider: CloudProvider?) {
        docs = if (provider != null) loadProviderDocs(context, provider) else emptyList()
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val provider = pendingPickerProvider ?: activeProvider ?: return@rememberLauncherForActivityResult
        val data = result.data ?: return@rememberLauncherForActivityResult
        val pickedUris = buildList {
            data.clipData?.let { clip ->
                for (i in 0 until clip.itemCount) {
                    clip.getItemAt(i)?.uri?.let { add(it) }
                }
            }
            data.data?.let { add(it) }
        }.distinct()

        if (pickedUris.isNotEmpty()) {
            pickedUris.forEach { uri ->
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
            }
            saveProviderUris(context, provider, pickedUris)
            activeProvider = provider
            refreshDocs(provider)
        }
    }

    fun openCloudPicker(provider: CloudProvider) {
        pendingPickerProvider = provider
        val rootsUri = resolveProviderRootsUri(context, provider)
        if (rootsUri == null) {
            val pkg = providerPackageName(provider)
            val appIntent = context.packageManager.getLaunchIntentForPackage(pkg)
            if (appIntent != null) {
                Toast.makeText(
                    context,
                    "Please sign in to ${provider.displayName} first, then pick your files.",
                    Toast.LENGTH_LONG
                ).show()
                appIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(appIntent)
            } else {
                Toast.makeText(
                    context,
                    "${provider.displayName} app is not installed on this device.",
                    Toast.LENGTH_LONG
                ).show()
            }
            return
        }
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            putExtra(DocumentsContract.EXTRA_INITIAL_URI, rootsUri)
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            )
        }
        documentPickerLauncher.launch(intent)
    }

    val accountChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val provider = pendingAccountProvider ?: return@rememberLauncherForActivityResult
        val accountName = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
        if (!accountName.isNullOrBlank()) {
            saveAccountName(context, provider, accountName)
            Toast.makeText(context, "Signed in as $accountName", Toast.LENGTH_SHORT).show()
            activeProvider = provider
            refreshDocs(provider)
        }
    }

    fun launchProviderSignIn(provider: CloudProvider) {
        accountDialogProvider = provider
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = activeProvider?.displayName ?: "Cloud Storage",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (activeProvider != null) {
                            activeProvider = null
                            docs = emptyList()
                        } else {
                            onNavigateBack()
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    activeProvider?.let { provider ->
                        IconButton(onClick = { openCloudPicker(provider) }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add Cloud Files")
                        }
                    }
                }
            )
        }
    ) { padding ->
        val currentProvider = activeProvider
        if (currentProvider == null) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(
                        text = "Cloud Accounts",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Sign in to Google Drive, Microsoft OneDrive, or Dropbox to access and edit your cloud files.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                items(CloudProvider.entries, key = { it.id }) { provider ->
                    val brandColor = Color(provider.brandColorHex)
                    val savedAccount = remember(provider, docs) { loadAccountName(context, provider) }
                    val savedCount = remember(provider, docs) { loadProviderDocs(context, provider).size }
                    val isSignedIn = !savedAccount.isNullOrBlank() || savedCount > 0

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = brandColor.copy(alpha = 0.14f),
                                    modifier = Modifier.size(46.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Cloud,
                                            contentDescription = null,
                                            tint = brandColor,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = provider.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = when {
                                            savedAccount != null && savedCount > 0 -> "$savedAccount • $savedCount files"
                                            savedAccount != null -> "Signed in: $savedAccount"
                                            savedCount > 0 -> "$savedCount cloud files connected"
                                            else -> "Sign in to ${provider.displayName}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isSignedIn) brandColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (isSignedIn) {
                                            activeProvider = provider
                                            refreshDocs(provider)
                                        } else {
                                            launchProviderSignIn(provider)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = brandColor),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isSignedIn) "Open Files" else "Sign In")
                                }
                                if (isSignedIn) {
                                    OutlinedButton(onClick = { launchProviderSignIn(provider) }) {
                                        Text("Switch Account")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (docs.isEmpty()) {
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
                        Text(
                            text = "No ${currentProvider.displayName} files selected yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Pick files from your ${currentProvider.displayName} account to view, edit, or rename them here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { openCloudPicker(currentProvider) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(currentProvider.brandColorHex))
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Select ${currentProvider.displayName} Files")
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(docs, key = { it.uri.toString() }) { entry ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(entry.uri, entry.mimeType)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching { context.startActivity(viewIntent) }
                                        .onFailure {
                                            Toast.makeText(context, "No app available to open ${entry.name}", Toast.LENGTH_SHORT).show()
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
                                    imageVector = Icons.AutoMirrored.Rounded.InsertDriveFile,
                                    contentDescription = null,
                                    tint = Color(currentProvider.brandColorHex),
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (entry.sizeBytes > 0L) {
                                        Text(
                                            text = Formatter.formatShortFileSize(context, entry.sizeBytes),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = {
                                    val editIntent = Intent(Intent.ACTION_EDIT).apply {
                                        setDataAndType(entry.uri, entry.mimeType)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                                    }
                                    runCatching { context.startActivity(editIntent) }
                                        .onFailure {
                                            Toast.makeText(context, "No editor available for ${entry.name}", Toast.LENGTH_SHORT).show()
                                        }
                                }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit")
                                }
                                IconButton(onClick = {
                                    renameTarget = entry
                                    renameText = entry.name
                                }) {
                                    Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = "Rename")
                                }
                                IconButton(onClick = {
                                    removeProviderUri(context, currentProvider, entry.uri)
                                    refreshDocs(currentProvider)
                                }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    accountDialogProvider?.let { provider ->
        val deviceAccounts = remember(provider) {
            val am = AccountManager.get(context)
            val fromManager = providerAccountTypes(provider).flatMap { type ->
                runCatching { am.getAccountsByType(type).map { it.name } }.getOrDefault(emptyList())
            }
            val saved = loadAccountName(context, provider)
            (fromManager + listOfNotNull(saved)).distinct()
        }
        AlertDialog(
            onDismissRequest = { accountDialogProvider = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text("Sign in to ${provider.displayName}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (deviceAccounts.isNotEmpty()) {
                        deviceAccounts.forEach { email ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        accountDialogProvider = null
                                        saveAccountName(context, provider, email)
                                        activeProvider = provider
                                        refreshDocs(provider)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccountCircle,
                                        contentDescription = null,
                                        tint = Color(provider.brandColorHex)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = email,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Choose an existing ${provider.displayName} account or add a new account on your device.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            accountDialogProvider = null
                            pendingAccountProvider = provider
                            val chooserIntent = AccountManager.newChooseAccountIntent(
                                null,
                                null,
                                providerAccountTypes(provider),
                                null,
                                null,
                                null,
                                null
                            )
                            runCatching { accountChooserLauncher.launch(chooserIntent) }
                                .onFailure {
                                    val addIntent = Intent(Settings.ACTION_ADD_ACCOUNT).apply {
                                        putExtra(Settings.EXTRA_ACCOUNT_TYPES, providerAccountTypes(provider))
                                    }
                                    runCatching { context.startActivity(addIntent) }
                                        .onFailure {
                                            Toast.makeText(
                                                context,
                                                "Unable to open account settings for ${provider.displayName}",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Use / Add Another Account")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { accountDialogProvider = null }) { Text("Cancel") }
            }
        )
    }

    renameTarget?.let { target ->
        val provider = activeProvider ?: return@let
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
                    val newName = renameText.trim()
                    renameTarget = null
                    if (newName.isNotEmpty()) {
                        val renamed = runCatching {
                            DocumentsContract.renameDocument(context.contentResolver, target.uri, newName) != null
                        }.getOrDefault(false)
                        Toast.makeText(
                            context,
                            if (renamed) "Renamed to $newName" else "Rename not supported by provider",
                            Toast.LENGTH_SHORT
                        ).show()
                        refreshDocs(provider)
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }
}
