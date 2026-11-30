package com.chiezy.filemanager.ui.downloader

import android.content.ClipboardManager
import android.content.Context
import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.chiezy.filemanager.util.FileUtils
import com.chiezy.filemanager.util.FormatUtils
import com.chiezy.filemanager.util.InAppApkInstaller
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

private data class DownloadedFileItem(
    val file: File,
    val name: String,
    val sizeBytes: Long,
    val isApk: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDownloaderScreen(
    initialUrl: String = "",
    localApkPath: String = "",
    onNavigateBack: () -> Unit,
    onOpenScanner: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var urlInput by remember(initialUrl) { mutableStateOf(initialUrl) }
    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var downloadStatus by remember { mutableStateOf("") }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    var activeApkFile by remember(localApkPath) {
        mutableStateOf(localApkPath.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() })
    }
    var installProgress by remember { mutableFloatStateOf(0f) }
    var isInstalling by remember { mutableStateOf(false) }
    var installStatus by remember { mutableStateOf("") }

    val downloadsList = remember { mutableStateListOf<DownloadedFileItem>() }
    val downloadDir = remember { Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS) }

    fun refreshDownloads() {
        val items = downloadDir.listFiles()
            ?.filter { it.isFile && !it.name.endsWith(".part") }
            ?.sortedByDescending { it.lastModified() }
            ?.take(25)
            ?.map {
                DownloadedFileItem(it, it.name, it.length(), it.extension.equals("apk", true))
            }
            ?: emptyList()
        downloadsList.clear()
        downloadsList.addAll(items)
    }

    LaunchedEffect(Unit) { refreshDownloads() }

    fun startInAppDownload(rawUrl: String) {
        val url = rawUrl.trim()
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
            Toast.makeText(context, "Enter a valid http:// or https:// APK or file link", Toast.LENGTH_SHORT).show()
            return
        }
        activeJob?.cancel()
        isDownloading = true
        downloadProgress = 0f
        downloadStatus = "Connecting..."

        activeJob = scope.launch {
            var tempPart: File? = null
            try {
                val downloaded = withContext(Dispatchers.IO) {
                    if (!downloadDir.exists()) downloadDir.mkdirs()
                    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                        instanceFollowRedirects = true
                        connectTimeout = 15_000
                        readTimeout = 25_000
                        setRequestProperty("User-Agent", "Filate/2.1 Android")
                    }
                    conn.connect()
                    val code = conn.responseCode
                    if (code !in 200..299) throw IllegalStateException("Server returned HTTP $code")

                    val disp = conn.getHeaderField("Content-Disposition")
                    val fromDisp = disp?.let { Regex("filename=\"?([^\";]+)\"?").find(it)?.groupValues?.getOrNull(1) }
                    val fallbackName = url.substringAfterLast('/').substringBefore('?').ifBlank { "download_${System.currentTimeMillis()}.apk" }
                    val fileName = (fromDisp ?: fallbackName).replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    val target = FileUtils.getNonConflictingFile(downloadDir, fileName)
                    val part = File(downloadDir, "${target.name}.part")
                    tempPart = part

                    val totalBytes = conn.contentLengthLong
                    var received = 0L
                    var lastReport = System.currentTimeMillis()
                    var lastBytes = 0L

                    conn.inputStream.use { input ->
                        FileOutputStream(part).use { out ->
                            val buf = ByteArray(32 * 1024)
                            while (isActive) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                out.write(buf, 0, read)
                                received += read
                                val now = System.currentTimeMillis()
                                if (now - lastReport >= 180) {
                                    val speedBps = ((received - lastBytes) * 1000f / (now - lastReport).coerceAtLeast(1L))
                                    val prog = if (totalBytes > 0) (received.toFloat() / totalBytes).coerceIn(0f, 1f) else -1f
                                    withContext(Dispatchers.Main) {
                                        downloadProgress = prog
                                        downloadStatus = "${FormatUtils.formatBytes(received)}" +
                                            (if (totalBytes > 0) " / ${FormatUtils.formatBytes(totalBytes)}" else "") +
                                            " · ${FormatUtils.formatBytes(speedBps.toLong())}/s"
                                    }
                                    lastReport = now
                                    lastBytes = received
                                }
                            }
                        }
                    }
                    if (!isActive) throw CancellationException("Cancelled")
                    if (!part.renameTo(target)) throw IllegalStateException("Could not finalize downloaded file")
                    target
                }

                isDownloading = false
                downloadProgress = 1f
                downloadStatus = "Downloaded ${downloaded.name}"
                refreshDownloads()
                if (downloaded.extension.equals("apk", true)) {
                    activeApkFile = downloaded
                }
                Toast.makeText(context, "Saved to Downloads/${downloaded.name}", Toast.LENGTH_LONG).show()
            } catch (_: CancellationException) {
                tempPart?.delete()
                isDownloading = false
                downloadProgress = 0f
                downloadStatus = "Download cancelled"
            } catch (e: Exception) {
                tempPart?.delete()
                isDownloading = false
                downloadProgress = 0f
                downloadStatus = "Failed: ${e.localizedMessage}"
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("App & File Downloader", fontWeight = FontWeight.Bold)
                        Text(
                            "In-app direct downloads & APK installer",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onOpenScanner) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Scan APK QR")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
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
            // ── Direct URL Downloader Card ──
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Download APK or File in Filate", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            label = { Text("Direct URL (https://.../app.apk)") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val clipText = cm.primaryClip?.getItemAt(0)?.text?.toString()?.trim()
                                        if (!clipText.isNullOrBlank()) urlInput = clipText
                                    }
                                ) {
                                    Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste URL")
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (isDownloading) {
                            if (downloadProgress >= 0f) {
                                LinearProgressIndicator(progress = { downloadProgress }, modifier = Modifier.fillMaxWidth())
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(downloadStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                OutlinedButton(onClick = { activeJob?.cancel() }) {
                                    Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Cancel")
                                }
                            }
                        } else {
                            if (downloadStatus.isNotBlank()) {
                                Text(downloadStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Button(
                                onClick = { startInAppDownload(urlInput) },
                                enabled = urlInput.isNotBlank(),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Download Now", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // ── Selected / Downloaded APK In-App Installer Card ──
            activeApkFile?.let { apk ->
                item {
                    val meta = remember(apk.absolutePath) { InAppApkInstaller.inspectApk(context, apk) }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (meta?.icon != null) {
                                    Image(
                                        bitmap = meta.icon.toBitmap(96, 96).asImageBitmap(),
                                        contentDescription = meta.appName,
                                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFF3DDC84).copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Android, null, tint = Color(0xFF3DDC84), modifier = Modifier.size(28.dp))
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(meta?.appName ?: apk.nameWithoutExtension, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${meta?.packageName ?: apk.name} · v${meta?.versionName ?: "?"} · ${FormatUtils.formatBytes(apk.length())}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (isInstalling) {
                                LinearProgressIndicator(progress = { installProgress }, modifier = Modifier.fillMaxWidth())
                            }
                            if (installStatus.isNotBlank()) {
                                Text(installStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        isInstalling = true
                                        installProgress = 0f
                                        installStatus = "Preparing app package..."
                                        val res = InAppApkInstaller.installApkViaSession(
                                            context = context,
                                            apkFile = apk,
                                            onProgress = { installProgress = it },
                                            onStatus = { installStatus = it }
                                        )
                                        isInstalling = false
                                        res.onFailure { err ->
                                            installStatus = err.localizedMessage ?: "Failed"
                                        }
                                    }
                                },
                                enabled = !isInstalling,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (isInstalling) "Installing..." else "Install with Filate", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Recent Downloads (${downloadsList.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            items(downloadsList, key = { it.file.absolutePath }) { item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (item.isApk) Icons.Rounded.Android else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (item.isApk) Color(0xFF3DDC84) else MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(FormatUtils.formatBytes(item.sizeBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (item.isApk) {
                            OutlinedButton(onClick = { activeApkFile = item.file }) {
                                Text("Install")
                            }
                        } else {
                            OutlinedButton(onClick = { FileUtils.openFile(context, item.file) }) {
                                Text("Open")
                            }
                        }
                    }
                }
            }
        }
    }
}
