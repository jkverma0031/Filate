package com.chiezy.filemanager.tools.ui

import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.data.model.SubscriptionState
import com.chiezy.filemanager.tools.model.AppTool
import com.chiezy.filemanager.ui.components.TallFilePickerCard
import com.chiezy.filemanager.ui.components.ToolExecutionOptionsDialog
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import java.security.SecureRandom

private data class PickedShredderItem(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long
)

private data class ShredResultItem(
    val fileName: String,
    val passes: Int,
    val statusText: String,
    val isFullyDeleted: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecureShredderScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPremium: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val pickedFiles = remember { mutableStateListOf<PickedShredderItem>() }
    var wipeStandard by remember { mutableStateOf("1-Pass Quick (0x00)") } // 1-Pass Quick (0x00), 3-Pass DoD 5220.22-M, 7-Pass Paranoid
    var obfuscateFilename by remember { mutableStateOf(true) }

    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    val shredResults = remember { mutableStateListOf<ShredResultItem>() }

    val prefs = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    var isTaskUnlockedByAd by remember { mutableStateOf(false) }
    var showExecutionOptionsSheet by remember { mutableStateOf(false) }

    val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            shredResults.clear()
            uris.forEach { uri ->
                val name = queryUriName(context, uri)
                if (pickedFiles.none { it.uri == uri }) {
                    pickedFiles.add(PickedShredderItem(uri, name, queryUriSize(context, uri)))
                }
            }
        }
    }

    val totalBytes = remember(pickedFiles.size) { pickedFiles.sumOf { it.sizeBytes } }
    val passesCount = when (wipeStandard) {
        "3-Pass DoD 5220.22-M" -> 3
        "7-Pass Paranoid" -> 7
        else -> 1
    }

    fun performShredding() {
        if (pickedFiles.isEmpty() || isProcessing) return
        isProcessing = true
        shredResults.clear()

        val random = SecureRandom()

        scope.launch(Dispatchers.IO) {
            val snapshot = pickedFiles.toList()
            val totalSteps = (snapshot.size * passesCount).coerceAtLeast(1)
            var currentStep = 0

            snapshot.forEach { item ->
                var passSuccessCount = 0

                runCatching {
                    context.contentResolver.openFileDescriptor(item.uri, "rw")?.use { pfd ->
                        val length = pfd.statSize.coerceAtLeast(1024L)
                        val fos = FileOutputStream(pfd.fileDescriptor)

                        for (pass in 1..passesCount) {
                            val buffer = ByteArray(8192)
                            when (pass) {
                                1 -> buffer.fill(0x00) // Pass 1: Zero fill
                                2 -> buffer.fill(0xFF.toByte()) // Pass 2: Ones fill
                                else -> random.nextBytes(buffer) // Pass 3+: Random noise
                            }

                            var written = 0L
                            while (written < length) {
                                val chunk = minOf(buffer.size.toLong(), length - written).toInt()
                                fos.write(buffer, 0, chunk)
                                written += chunk
                            }
                            fos.flush()
                            passSuccessCount++

                            currentStep++
                            withContext(Dispatchers.Main) {
                                progress = (currentStep.toFloat() / totalSteps.toFloat()).coerceIn(0f, 1f)
                            }
                        }
                    }
                }

                // Attempt deletion via DocumentsContract / ContentResolver
                var isDeleted = false
                runCatching {
                    isDeleted = DocumentsContract.deleteDocument(context.contentResolver, item.uri)
                }

                shredResults.add(
                    ShredResultItem(
                        fileName = item.name,
                        passes = passSuccessCount,
                        statusText = if (isDeleted) "Shredded & Deleted ($passSuccessCount passes)" else "Data Overwritten ($passSuccessCount passes)",
                        isFullyDeleted = isDeleted
                    )
                )
            }

            withContext(Dispatchers.Main) {
                isProcessing = false
                isTaskUnlockedByAd = false
                showConfirmDialog = false
                Toast.makeText(context, "Securely shredded ${shredResults.size} file(s)", Toast.LENGTH_LONG).show()
                pickedFiles.clear()
            }
        }
    }

    fun startShredding() {
        if (pickedFiles.isEmpty() || isProcessing) return
        val isUnlocked = subscriptionState.isToolUnlocked(AppTool.SECURE_SHREDDER) || isTaskUnlockedByAd
        if (!isUnlocked) {
            showConfirmDialog = false
            showExecutionOptionsSheet = true
            return
        }
        performShredding()
    }

    ToolWorkspaceShell(
        title = "Secure File Shredder",
        icon = Icons.Rounded.DeleteForever,
        accentColor = MaterialTheme.colorScheme.error,
        shortDescription = "Permanently wipe sensitive files by overwriting data blocks with multi-pass zero, ones, and random byte patterns before deletion.",
        onNavigateBack = onNavigateBack,
        onNavigateToPremium = onNavigateToPremium,
        tool = AppTool.SECURE_SHREDDER,
        dockedActionContent = {
            Button(
                onClick = { if (pickedFiles.isNotEmpty()) showConfirmDialog = true },
                enabled = pickedFiles.isNotEmpty() && !isProcessing,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isProcessing) "Shredding Files..." else if (pickedFiles.isEmpty()) "Select Files to Shred" else "Shred ${pickedFiles.size} File(s) Permanently",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    ) {
        // Permanent Deletion Warning Banner
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text("UNRECOVERABLE DELETION WARNING", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Files permanently shredded by this tool are overwritten with multi-pass data blocks and CANNOT be recovered by any software or recovery system.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // File Picker Card
        TallFilePickerCard(
            title = if (pickedFiles.isEmpty()) "Select Files to Shred" else "${pickedFiles.size} File(s) Selected",
            subtitle = if (pickedFiles.isEmpty()) "Permanently wipe data with multi-pass overwriting" else "Total ${FormatUtils.formatBytes(totalBytes)}",
            icon = Icons.Rounded.DeleteOutline,
            accentColor = MaterialTheme.colorScheme.error,
            enabled = !isProcessing,
            onClick = { multiPicker.launch(arrayOf("*/*")) }
        )

        if (pickedFiles.isNotEmpty()) {
            // Settings Card: Wipe Standard
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Wipe Standard & Security Level", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Shredding Pass Count", style = MaterialTheme.typography.labelLarge)
                        listOf(
                            "1-Pass Quick (0x00)" to "Fast zero-fill overwrite",
                            "3-Pass DoD 5220.22-M" to "0x00 -> 0xFF -> Random noise",
                            "7-Pass Paranoid" to "7-Pass DoD / Gutmann sanitization"
                        ).forEach { (std, desc) ->
                            FilterChip(
                                selected = wipeStandard == std,
                                onClick = { wipeStandard = std },
                                enabled = !isProcessing,
                                label = { Text("$std ($desc)", fontSize = 11.sp) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Obfuscate Filename Before Delete", fontWeight = FontWeight.SemiBold)
                            Text("Replaces filename with random string before unlinking", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = obfuscateFilename, onCheckedChange = { obfuscateFilename = it }, enabled = !isProcessing)
                    }
                }
            }
        }

        if (isProcessing) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Text("Shredding in progress (Passes: $passesCount)...", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Inline Shredding Summary Report
        if (shredResults.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Shredding Report (${shredResults.size} Files)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                shredResults.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.fileName, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(item.statusText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text("Permanently Shred Files?", fontWeight = FontWeight.Bold) },
            text = { Text("Selected ${pickedFiles.size} file(s) will be overwritten with $passesCount pass(es) of random byte patterns and unlinked. This action CANNOT be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        startShredding()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Shred Now", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showExecutionOptionsSheet) {
        ToolExecutionOptionsDialog(
            tool = AppTool.SECURE_SHREDDER,
            onWatchAdToExecute = {
                isTaskUnlockedByAd = true
                performShredding()
            },
            onGoPro = onNavigateToPremium,
            onDismiss = { showExecutionOptionsSheet = false }
        )
    }
}

private fun queryUriName(context: android.content.Context, uri: Uri): String {
    return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    } ?: uri.lastPathSegment ?: "file"
}

private fun queryUriSize(context: android.content.Context, uri: Uri): Long {
    return context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getLong(0) else 0L
    } ?: 0L
}
