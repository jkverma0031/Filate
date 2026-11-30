package com.chiezy.filemanager.tools.ui

import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import com.chiezy.filemanager.ui.components.StorageFolderPickerDialog
import com.chiezy.filemanager.ui.components.TallFilePickerCard
import com.chiezy.filemanager.util.DocumentToPdfConverter
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private data class PickedPptItem(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PptToPdfScreen(
    onNavigateBack: () -> Unit,
    onOpenPdf: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accentColor = Color(0xFFD97706)

    val selectedPpts = remember { mutableStateListOf<PickedPptItem>() }
    var singleCustomName by remember { mutableStateOf("") }
    var outputDir by remember {
        mutableStateOf(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS))
    }
    var showFolderPicker by remember { mutableStateOf(false) }

    var isConverting by remember { mutableStateOf(false) }
    var convertProgress by remember { mutableFloatStateOf(0f) }

    val multiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            var invalidCount = 0
            uris.forEach { uri ->
                if (selectedPpts.none { it.uri == uri }) {
                    var name = "presentation.pptx"
                    var size = 0L
                    context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                            if (nameIdx >= 0) name = c.getString(nameIdx) ?: name
                            if (sizeIdx >= 0) size = c.getLong(sizeIdx)
                        }
                    }
                    val ext = name.substringAfterLast(".", "").lowercase()
                    if (ext == "ppt" || ext == "pptx") {
                        selectedPpts.add(PickedPptItem(uri, name, size))
                    } else {
                        invalidCount++
                    }
                }
            }
            if (invalidCount > 0) {
                Toast.makeText(context, "Only .ppt and .pptx files can be selected", Toast.LENGTH_SHORT).show()
            }
            if (selectedPpts.size == 1) {
                singleCustomName = selectedPpts.first().name.substringBeforeLast(".")
            }
        }
    }

    if (showFolderPicker) {
        StorageFolderPickerDialog(
            title = "Select PDF Save Directory",
            initialPath = outputDir.absolutePath,
            onDismiss = { showFolderPicker = false },
            onFolderSelected = { picked -> outputDir = picked; showFolderPicker = false }
        )
    }

    fun startConversion() {
        if (selectedPpts.isEmpty() || isConverting) return
        isConverting = true
        convertProgress = 0f

        scope.launch {
            val cleanDir = outputDir.apply { if (!exists()) mkdirs() }
            val count = selectedPpts.size
            var lastCreatedPdf: File? = null

            for ((idx, ppt) in selectedPpts.withIndex()) {
                convertProgress = ((idx + 0.3f) / count.toFloat()).coerceIn(0f, 1f)
                val rawName = if (count == 1 && singleCustomName.isNotBlank()) {
                    singleCustomName.trim()
                } else {
                    ppt.name.substringBeforeLast(".")
                }
                val cleanName = "${rawName.removeSuffix(".pdf")}.pdf"
                val outFile = File(cleanDir, cleanName)

                val res = DocumentToPdfConverter.convertPptToPdf(context, ppt.uri, outFile)
                res.onSuccess { lastCreatedPdf = it }
            }

            isConverting = false
            convertProgress = 1f

            if (lastCreatedPdf != null) {
                Toast.makeText(context, "PPT to PDF Conversion Complete!", Toast.LENGTH_LONG).show()
                onOpenPdf(lastCreatedPdf!!.absolutePath)
            } else {
                Toast.makeText(context, "Conversion failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Slideshow, contentDescription = null, tint = accentColor)
                        Text("PPT / PPTX to PDF", fontWeight = FontWeight.Bold)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                TallFilePickerCard(
                    title = if (selectedPpts.isEmpty()) "Select PPT / PPTX Presentations" else "${selectedPpts.size} Presentation(s) Selected",
                    subtitle = if (selectedPpts.isEmpty()) "Tap to pick PowerPoint files (.ppt, .pptx)" else "Total ${FormatUtils.formatBytes(selectedPpts.sumOf { it.sizeBytes })} · Tap to add more",
                    icon = Icons.Rounded.Slideshow,
                    accentColor = accentColor,
                    enabled = !isConverting,
                    onClick = {
                        val mimes = arrayOf(
                            "application/vnd.ms-powerpoint",
                            "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                        )
                        multiPicker.launch(mimes)
                    }
                )
            }

            if (selectedPpts.isNotEmpty()) {
                itemsIndexed(selectedPpts, key = { idx, d -> "${idx}_${d.uri}" }) { idx, ppt ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Slideshow, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ppt.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(FormatUtils.formatBytes(ppt.sizeBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (!isConverting) {
                                IconButton(onClick = {
                                    selectedPpts.removeAt(idx)
                                    if (selectedPpts.size == 1) {
                                        singleCustomName = selectedPpts.first().name.substringBeforeLast(".")
                                    }
                                }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            if (selectedPpts.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (selectedPpts.size == 1) {
                                OutlinedTextField(
                                    value = singleCustomName,
                                    onValueChange = { singleCustomName = it },
                                    label = { Text("Output PDF Name") },
                                    singleLine = true,
                                    enabled = !isConverting,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Save Location", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            outputDir.absolutePath.replace(Environment.getExternalStorageDirectory().absolutePath, "Internal Storage"),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    TextButton(onClick = { showFolderPicker = true }, enabled = !isConverting) {
                                        Text("Change")
                                    }
                                }
                            }

                            if (isConverting) {
                                LinearProgressIndicator(
                                    progress = { convertProgress },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Button(
                                onClick = { startConversion() },
                                enabled = !isConverting,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isConverting) "Converting to PDF..." else "Convert ${selectedPpts.size} Presentation(s) to PDF",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
