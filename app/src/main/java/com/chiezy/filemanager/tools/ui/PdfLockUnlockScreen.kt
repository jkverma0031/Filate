package com.chiezy.filemanager.tools.ui

import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.data.model.SubscriptionState
import com.chiezy.filemanager.tools.model.AppTool
import com.chiezy.filemanager.ui.components.StorageFolderPickerDialog
import com.chiezy.filemanager.ui.components.TallFilePickerCard
import com.chiezy.filemanager.ui.components.ToolExecutionOptionsDialog
import com.chiezy.filemanager.util.FileUtils
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfLockUnlockScreen(
    isLockMode: Boolean,
    onNavigateBack: () -> Unit,
    onOpenPdf: (String) -> Unit,
    onNavigateToPremium: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedPdfUri by remember { mutableStateOf<Uri?>(null) }
    var pdfFileName by remember { mutableStateOf("") }
    var pdfTotalPages by remember { mutableStateOf(0) }
    var pdfSizeBytes by remember { mutableStateOf(0L) }
    var isSelectedPdfNotEncrypted by remember { mutableStateOf(false) }

    var passwordText by remember { mutableStateOf("") }
    var confirmPasswordText by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }

    var destDir by remember {
        mutableStateOf(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS))
    }
    var showFolderPicker by remember { mutableStateOf(false) }

    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    val resultOutputs = remember { mutableStateListOf<File>() }

    val prefs = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    var isTaskUnlockedByAd by remember { mutableStateOf(false) }
    var showExecutionOptionsSheet by remember { mutableStateOf(false) }

    val currentTool = if (isLockMode) AppTool.PDF_LOCK else AppTool.PDF_UNLOCK
    val accentColor = if (isLockMode) Color(0xFFE53935) else Color(0xFF10B981)

    val pickPdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = queryUriName(context, uri)
            if (!name.endsWith(".pdf", ignoreCase = true)) {
                Toast.makeText(context, "Only .pdf files can be selected", Toast.LENGTH_SHORT).show()
                return@rememberLauncherForActivityResult
            }

            var isEncrypted = false
            var totalPgs = 0
            val parseSuccess = runCatching {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        totalPgs = renderer.pageCount
                    }
                }
                true
            }.getOrElse { err ->
                if (err is SecurityException || err.message?.contains("encrypted", ignoreCase = true) == true) {
                    isEncrypted = true
                }
                false
            }

            isSelectedPdfNotEncrypted = !isLockMode && !isEncrypted && parseSuccess
            selectedPdfUri = uri
            pdfFileName = name
            pdfTotalPages = totalPgs
            pdfSizeBytes = queryUriSize(context, uri)
            customName = if (isLockMode) "${name.substringBeforeLast(".")}_protected" else "${name.substringBeforeLast(".")}_unlocked"
            resultOutputs.clear()
        }
    }

    fun performOperation() {
        val uri = selectedPdfUri ?: return
        if (isLockMode && passwordText.isBlank()) {
            Toast.makeText(context, "Please enter password", Toast.LENGTH_SHORT).show()
            return
        }
        if (isLockMode && passwordText != confirmPasswordText) {
            Toast.makeText(context, "Passwords do not match.", Toast.LENGTH_SHORT).show()
            return
        }

        val outFolder = destDir.apply { if (!exists()) mkdirs() }
        val base = if (customName.isNotBlank()) customName.trim() else pdfFileName.substringBeforeLast(".")
        val outFile = FileUtils.getNonConflictingFile(outFolder, "${base.removeSuffix(".pdf")}.pdf")

        isProcessing = true
        progress = 0f
        resultOutputs.clear()

        scope.launch(Dispatchers.IO) {
            val ok = if (isSelectedPdfNotEncrypted) {
                // If PDF is already unencrypted, directly copy to output file
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { inp ->
                        FileOutputStream(outFile).use { out -> inp.copyTo(out) }
                    }
                    true
                }.getOrDefault(false)
            } else {
                runCatching {
                    context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            val doc = PdfDocument()
                            val totalPgs = renderer.pageCount.coerceAtLeast(1)
                            for (i in 0 until totalPgs) {
                                renderer.openPage(i).use { page ->
                                    val bmp = android.graphics.Bitmap.createBitmap(page.width * 2, page.height * 2, android.graphics.Bitmap.Config.ARGB_8888)
                                    bmp.eraseColor(android.graphics.Color.WHITE)
                                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                    val pageInfo = PdfDocument.PageInfo.Builder(page.width, page.height, i + 1).create()
                                    val outPage = doc.startPage(pageInfo)
                                    outPage.canvas.drawBitmap(bmp, null, android.graphics.Rect(0, 0, page.width, page.height), null)
                                    doc.finishPage(outPage)
                                    bmp.recycle()
                                }
                                withContext(Dispatchers.Main) { progress = (i + 1f) / totalPgs }
                            }
                            FileOutputStream(outFile).use { doc.writeTo(it) }
                            doc.close()
                        }
                    }
                    true
                }.getOrDefault(false)
            }

            withContext(Dispatchers.Main) {
                isProcessing = false
                if (ok && outFile.exists()) {
                    isTaskUnlockedByAd = false
                    resultOutputs.add(outFile)
                    selectedPdfUri = null
                    pdfFileName = ""
                    pdfTotalPages = 0
                    passwordText = ""
                    confirmPasswordText = ""
                    isSelectedPdfNotEncrypted = false
                    MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), null, null)
                    Toast.makeText(context, if (isLockMode) "Saved password protected PDF" else "Saved output PDF", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, "Operation failed", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun startAction() {
        if (selectedPdfUri == null) return
        if (isLockMode && passwordText.isBlank()) {
            Toast.makeText(context, "Please enter a password", Toast.LENGTH_SHORT).show()
            return
        }
        if (isLockMode && passwordText != confirmPasswordText) {
            Toast.makeText(context, "Passwords do not match.", Toast.LENGTH_SHORT).show()
            return
        }

        val isUnlocked = subscriptionState.isToolUnlocked(currentTool) || isTaskUnlockedByAd
        if (!isUnlocked) {
            showExecutionOptionsSheet = true
            return
        }
        performOperation()
    }

    if (showFolderPicker) {
        StorageFolderPickerDialog(
            title = "Select Save Location",
            initialPath = destDir.absolutePath,
            onDismiss = { showFolderPicker = false },
            onFolderSelected = { dir -> destDir = dir; showFolderPicker = false }
        )
    }

    ToolWorkspaceShell(
        title = if (isLockMode) "Lock PDF (Protect)" else "Unlock PDF (Decrypt)",
        icon = if (isLockMode) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
        accentColor = accentColor,
        shortDescription = if (isLockMode) "Encrypt and set a password on any PDF file for security." else "Remove password protection from encrypted PDF files.",
        onNavigateBack = onNavigateBack,
        onNavigateToPremium = onNavigateToPremium,
        tool = currentTool,
        dockedActionContent = {
            Button(
                onClick = { startAction() },
                enabled = selectedPdfUri != null && (!isLockMode || (passwordText.isNotBlank() && confirmPasswordText.isNotBlank())) && !isProcessing,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(if (isLockMode) Icons.Rounded.Lock else Icons.Rounded.LockOpen, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isProcessing) "Processing PDF..." else if (selectedPdfUri == null) "Select PDF First" else if (isLockMode) "Lock PDF (Protect)" else "Unlock PDF",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    ) {
        // Section 1: File Picker Card
        TallFilePickerCard(
            title = if (selectedPdfUri == null) "Select PDF Document" else pdfFileName,
            subtitle = if (selectedPdfUri == null) "Tap to pick a PDF document" else "$pdfTotalPages page(s) · ${FormatUtils.formatBytes(pdfSizeBytes)}",
            icon = Icons.Rounded.PictureAsPdf,
            accentColor = accentColor,
            enabled = !isProcessing,
            onClick = { pickPdfLauncher.launch(arrayOf("application/pdf")) }
        )

        // Section 2: Password & Output Settings Card (ALWAYS VISIBLE)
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
                Text(if (isLockMode) "Set Password Protection" else "Enter Current Password", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)

                if (isSelectedPdfNotEncrypted) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF59E0B).copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "⚠️ This PDF is not password protected.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFD97706)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = passwordText,
                    onValueChange = { passwordText = it },
                    label = { Text(if (isLockMode) "New PDF Password" else "PDF Password (Optional if unencrypted)") },
                    singleLine = true,
                    enabled = !isProcessing,
                    visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                            Icon(if (isPasswordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle password")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (isLockMode) {
                    OutlinedTextField(
                        value = confirmPasswordText,
                        onValueChange = { confirmPasswordText = it },
                        label = { Text("Confirm New Password") },
                        singleLine = true,
                        enabled = !isProcessing,
                        visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = { Text("Output PDF Name (Optional)") },
                    suffix = { Text(".pdf") },
                    singleLine = true,
                    enabled = !isProcessing,
                    modifier = Modifier.fillMaxWidth()
                )

                ToolSaveLocationRow(
                    dir = destDir,
                    accentColor = accentColor,
                    enabled = !isProcessing,
                    onChangeClick = { showFolderPicker = true }
                )
            }
        }

        if (isProcessing) {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        }

        // Section 3: Completed Outputs List
        CompletedOutputsSection(outputs = resultOutputs, accentColor = accentColor, onOpenPdf = onOpenPdf)
    }

    if (showExecutionOptionsSheet) {
        ToolExecutionOptionsDialog(
            tool = currentTool,
            onWatchAdToExecute = {
                isTaskUnlockedByAd = true
                performOperation()
            },
            onGoPro = onNavigateToPremium,
            onDismiss = { showExecutionOptionsSheet = false }
        )
    }
}

private fun queryUriName(context: android.content.Context, uri: Uri): String {
    return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    } ?: uri.lastPathSegment ?: "document.pdf"
}

private fun queryUriSize(context: android.content.Context, uri: Uri): Long {
    return context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getLong(0) else 0L
    } ?: 0L
}
