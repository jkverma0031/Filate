package com.chiezy.filemanager.ui.transfer

import android.content.ContentUris
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.media.ThumbnailUtils
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Size as AndroidSize
import android.widget.Toast
import androidx.core.graphics.drawable.toBitmap
import coil3.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chiezy.filemanager.util.FormatUtils
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.UUID

private const val DISCOVERY_PORT = 45455
private const val FILATE_APP_HEADER_NAME = "X-Filate-App"
private const val FILATE_APP_MAGIC = "FILATE_SHARE_V2"

private enum class ShareCategory(val label: String) {
    PHOTOS("Photos"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    DOCS("Docs"),
    APKS("APKs")
}

private data class SharedLocalFile(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    val categoryLabel: String = "File"
)

private data class DiscoveredFilatePeer(
    val deviceName: String,
    val baseUrl: String,
    val sessionToken: String,
    val fileCount: Int,
    val totalBytes: Long,
    val lastSeenMs: Long
)

private data class PairRequestState(
    val clientId: String,
    val deviceName: String,
    val approved: Boolean?,
    val requestedAtMs: Long
)

private data class RemoteFileMeta(
    val index: Int,
    val name: String,
    val sizeBytes: Long
)

private data class DeviceMediaCandidate(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    val pathHint: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalTransferScreen(
    initialReceiveUrl: String = "",
    onNavigateBack: () -> Unit,
    onOpenScanner: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(if (initialReceiveUrl.isNotBlank()) 1 else 0) }
    val sessionToken = remember { UUID.randomUUID().toString().take(8).uppercase() }

    // ── Host / Send state ──
    val sharedFiles = remember { mutableStateListOf<SharedLocalFile>() }
    var serverBaseUrl by remember { mutableStateOf<String?>(null) }
    var autoAcceptQrPeers by remember { mutableStateOf(true) }
    var peerRequests = remember { mutableStateListOf<PairRequestState>() }
    var connectedReceiverName by remember { mutableStateOf<String?>(null) }
    var downloadsServed by remember { mutableIntStateOf(0) }
    var bytesServedTotal by remember { mutableLongStateOf(0L) }

    // Categorized in-app file browser for Send
    var activeCategory by remember { mutableStateOf(ShareCategory.PHOTOS) }
    var categoryCandidates by remember { mutableStateOf<List<DeviceMediaCandidate>>(emptyList()) }
    var isLoadingCategory by remember { mutableStateOf(false) }

    // ── Client / Receive state ──
    var manualEndpoint by remember { mutableStateOf(initialReceiveUrl) }
    val discoveredPeers = remember { mutableStateListOf<DiscoveredFilatePeer>() }
    var pairingPeerName by remember { mutableStateOf<String?>(null) }
    var connectedSenderName by remember { mutableStateOf<String?>(null) }
    var connectedBaseUrl by remember { mutableStateOf("") }
    var connectedClientToken by remember { mutableStateOf("") }
    var remoteFiles by remember { mutableStateOf<List<RemoteFileMeta>>(emptyList()) }
    val selectedRemoteIndices = remember { mutableStateListOf<Int>() }
    var isConnecting by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var activeDownloadName by remember { mutableStateOf<String?>(null) }
    var speedMbps by remember { mutableFloatStateOf(0f) }
    var completedReceivedCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(activeCategory) {
        isLoadingCategory = true
        categoryCandidates = queryDeviceMediaByCategory(context, activeCategory)
        isLoadingCategory = false
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                val added = uris.mapNotNull { uri ->
                    var name = "file_${System.currentTimeMillis()}"
                    var size = 0L
                    context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                            if (nameIdx >= 0) name = c.getString(nameIdx) ?: name
                            if (sizeIdx >= 0) size = c.getLong(sizeIdx)
                        }
                    }
                    if (sharedFiles.any { it.uri == uri }) null
                    else SharedLocalFile(uri, name, size, "Custom")
                }
                withContext(Dispatchers.Main) {
                    sharedFiles.addAll(added)
                }
            }
        }
    }

    // ── Filate Host Server + UDP Beacon (active whenever on Share Files screen in Send tab or connected) ──
    DisposableEffect(selectedTab) {
        if (selectedTab != 0) {
            return@DisposableEffect onDispose {}
        }

        val ip = getLocalWifiIpAddress() ?: "127.0.0.1"
        val serverSocket = runCatching { ServerSocket(0) }.getOrNull()
        if (serverSocket == null) {
            return@DisposableEffect onDispose {}
        }
        val port = serverSocket.localPort
        val baseUrl = "http://$ip:$port"
        serverBaseUrl = baseUrl

        val acceptJob = scope.launch(Dispatchers.IO) {
            while (isActive && !serverSocket.isClosed) {
                val client = runCatching { serverSocket.accept() }.getOrNull() ?: break
                launch(Dispatchers.IO) {
                    runCatching {
                        val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                        val reqLine = reader.readLine() ?: ""
                        var magicHeader: String? = null
                        while (true) {
                            val h = reader.readLine() ?: break
                            if (h.isBlank()) break
                            if (h.startsWith("$FILATE_APP_HEADER_NAME:", ignoreCase = true)) {
                                magicHeader = h.substringAfter(":").trim()
                            }
                        }
                        val out = client.getOutputStream()

                        // Enforce Filate App-Only connection (rejects regular web browsers or non-Filate clients)
                        if (magicHeader != FILATE_APP_MAGIC) {
                            val denyBody = "Filate Share Files requires the Filate app on both devices.".toByteArray()
                            val hdr = "HTTP/1.1 403 Forbidden\r\nContent-Type: text/plain\r\nContent-Length: ${denyBody.size}\r\nConnection: close\r\n\r\n"
                            out.write(hdr.toByteArray())
                            out.write(denyBody)
                            out.flush()
                            runCatching { client.close() }
                            return@launch
                        }

                        val rawTarget = reqLine.split(" ").getOrNull(1) ?: "/"
                        val path = rawTarget.substringBefore("?")
                        val queryMap = parseQueryParams(rawTarget.substringAfter("?", ""))

                        when {
                            path == "/pair" -> {
                                val peerName = queryMap["device"]?.ifBlank { "Filate User" } ?: "Filate User"
                                val clientId = queryMap["cid"]?.ifBlank { peerName } ?: peerName
                                val scannedToken = queryMap["token"] ?: ""

                                val existing = peerRequests.firstOrNull { it.clientId == clientId }
                                val approvedStatus: String = when {
                                    existing?.approved == true -> "APPROVED"
                                    existing?.approved == false -> "DECLINED"
                                    autoAcceptQrPeers && scannedToken == sessionToken -> {
                                        withContext(Dispatchers.Main) {
                                            peerRequests.removeAll { it.clientId == clientId }
                                            peerRequests.add(PairRequestState(clientId, peerName, true, System.currentTimeMillis()))
                                            connectedReceiverName = peerName
                                        }
                                        "APPROVED"
                                    }
                                    else -> {
                                        if (existing == null) {
                                            withContext(Dispatchers.Main) {
                                                peerRequests.add(PairRequestState(clientId, peerName, null, System.currentTimeMillis()))
                                            }
                                        }
                                        "PENDING"
                                    }
                                }

                                val json = JSONObject().apply {
                                    put("app", FILATE_APP_MAGIC)
                                    put("host", Build.MODEL ?: "Filate Device")
                                    put("status", approvedStatus)
                                    put("sessionToken", sessionToken)
                                }.toString().toByteArray(Charsets.UTF_8)
                                val hdr = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${json.size}\r\nConnection: close\r\n\r\n"
                                out.write(hdr.toByteArray())
                                out.write(json)
                                out.flush()
                            }

                            path == "/manifest.json" -> {
                                val cid = queryMap["cid"] ?: ""
                                val allowed = peerRequests.any { (it.clientId == cid || cid.isBlank()) && it.approved == true }
                                if (!allowed && peerRequests.any { it.approved != true }) {
                                    val body = JSONObject().put("error", "PAIR_REQUIRED").toString().toByteArray()
                                    out.write("HTTP/1.1 401 Unauthorized\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray())
                                    out.write(body)
                                    out.flush()
                                } else {
                                    val arr = JSONArray()
                                    sharedFiles.forEachIndexed { idx, f ->
                                        arr.put(
                                            JSONObject().apply {
                                                put("index", idx)
                                                put("name", f.name)
                                                put("size", f.sizeBytes)
                                            }
                                        )
                                    }
                                    val body = JSONObject().apply {
                                        put("app", FILATE_APP_MAGIC)
                                        put("device", Build.MODEL ?: "Filate Device")
                                        put("files", arr)
                                    }.toString().toByteArray(Charsets.UTF_8)
                                    val hdr = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                                    out.write(hdr.toByteArray())
                                    out.write(body)
                                    out.flush()
                                }
                            }

                            path.startsWith("/file/") -> {
                                val idxStr = path.removePrefix("/file/")
                                val idx = idxStr.toIntOrNull()
                                val item = if (idx != null) sharedFiles.getOrNull(idx) else null
                                if (item == null) {
                                    out.write("HTTP/1.1 404 Not Found\r\nConnection: close\r\n\r\n".toByteArray())
                                } else {
                                    val encodedName = URLEncoder.encode(item.name, "UTF-8").replace("+", "%20")
                                    val lenHeader = if (item.sizeBytes > 0) "Content-Length: ${item.sizeBytes}\r\n" else ""
                                    val headers = "HTTP/1.1 200 OK\r\nContent-Type: application/octet-stream\r\nContent-Disposition: attachment; filename=\"$encodedName\"\r\n${lenHeader}Connection: close\r\n\r\n"
                                    out.write(headers.toByteArray())
                                    var sentNow = 0L
                                    context.contentResolver.openInputStream(item.uri)?.use { input ->
                                        val buf = ByteArray(128 * 1024)
                                        while (true) {
                                            val read = input.read(buf)
                                            if (read <= 0) break
                                            out.write(buf, 0, read)
                                            sentNow += read
                                        }
                                    }
                                    out.flush()
                                    withContext(Dispatchers.Main) {
                                        downloadsServed++
                                        bytesServedTotal += sentNow
                                    }
                                }
                            }

                            else -> {
                                out.write("HTTP/1.1 404 Not Found\r\nConnection: close\r\n\r\n".toByteArray())
                            }
                        }
                    }
                    runCatching { client.close() }
                }
            }
        }

        val beaconJob = scope.launch(Dispatchers.IO) {
            val socket = runCatching { DatagramSocket().apply { broadcast = true } }.getOrNull() ?: return@launch
            try {
                val broadcastAddr = InetAddress.getByName("255.255.255.255")
                while (isActive) {
                    val totalSize = sharedFiles.sumOf { it.sizeBytes }
                    val deviceName = (Build.MODEL ?: "Filate").replace("|", " ")
                    val msg = "$FILATE_APP_MAGIC|$deviceName|$baseUrl|$sessionToken|${sharedFiles.size}|$totalSize"
                    val data = msg.toByteArray(Charsets.UTF_8)
                    val packet = DatagramPacket(data, data.size, broadcastAddr, DISCOVERY_PORT)
                    runCatching { socket.send(packet) }
                    delay(1200L)
                }
            } finally {
                runCatching { socket.close() }
            }
        }

        onDispose {
            acceptJob.cancel()
            beaconJob.cancel()
            runCatching { serverSocket.close() }
        }
    }

    // ── UDP Radar Listener on Receive Tab ──
    DisposableEffect(selectedTab) {
        if (selectedTab != 1) return@DisposableEffect onDispose {}
        val recvSocket = runCatching {
            DatagramSocket(null).apply {
                reuseAddress = true
                bind(InetSocketAddress(DISCOVERY_PORT))
                soTimeout = 1200
            }
        }.getOrNull()
        val listenJob = scope.launch(Dispatchers.IO) {
            if (recvSocket == null) return@launch
            val buf = ByteArray(1024)
            while (isActive && !recvSocket.isClosed) {
                val packet = DatagramPacket(buf, buf.size)
                val ok = runCatching { recvSocket.receive(packet) }.isSuccess
                if (ok) {
                    val msg = String(packet.data, 0, packet.length, Charsets.UTF_8)
                    val parts = msg.split("|")
                    if (parts.size >= 6 && parts[0] == FILATE_APP_MAGIC) {
                        val peer = DiscoveredFilatePeer(
                            deviceName = parts[1],
                            baseUrl = parts[2],
                            sessionToken = parts[3],
                            fileCount = parts[4].toIntOrNull() ?: 0,
                            totalBytes = parts[5].toLongOrNull() ?: 0L,
                            lastSeenMs = System.currentTimeMillis()
                        )
                        withContext(Dispatchers.Main) {
                            val idx = discoveredPeers.indexOfFirst { it.baseUrl == peer.baseUrl }
                            if (idx >= 0) discoveredPeers[idx] = peer else discoveredPeers.add(peer)
                            discoveredPeers.removeAll { System.currentTimeMillis() - it.lastSeenMs > 8000L }
                        }
                    }
                }
            }
        }
        onDispose {
            listenJob.cancel()
            runCatching { recvSocket?.close() }
        }
    }

    val localClientId = remember { "${Build.MODEL ?: "Phone"}-${UUID.randomUUID().toString().take(4)}" }

    fun connectFilatePeer(rawUrlOrDeepLink: String, peerToken: String = "") {
        var targetUrl = rawUrlOrDeepLink.trim()
        var extractedToken = peerToken
        if (targetUrl.contains("?")) {
            val query = parseQueryParams(targetUrl.substringAfter("?"))
            if (extractedToken.isBlank()) extractedToken = query["token"] ?: ""
            targetUrl = targetUrl.substringBefore("?")
        }
        targetUrl = targetUrl.removeSuffix("/").let {
            if (it.startsWith("http://") || it.startsWith("https://")) it else "http://$it"
        }

        scope.launch {
            isConnecting = true
            pairingPeerName = targetUrl
            val encodedCid = withContext(Dispatchers.IO) { URLEncoder.encode(localClientId, "UTF-8") }
            val encodedDev = withContext(Dispatchers.IO) { URLEncoder.encode(Build.MODEL ?: "Filate Phone", "UTF-8") }

            var approved = false
            var hostName = "Filate Device"
            var declined = false

            // Poll handshake for up to ~20s while Host clicks Accept
            for (attempt in 0 until 20) {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val pairUrl = "$targetUrl/pair?cid=$encodedCid&device=$encodedDev&token=$extractedToken"
                        val conn = URL(pairUrl).openConnection() as HttpURLConnection
                        conn.setRequestProperty(FILATE_APP_HEADER_NAME, FILATE_APP_MAGIC)
                        conn.connectTimeout = 3000
                        conn.readTimeout = 3000
                        if (conn.responseCode != 200) throw IllegalStateException("Not a Filate Share host")
                        val txt = conn.inputStream.bufferedReader().readText()
                        val obj = JSONObject(txt)
                        Triple(
                            obj.optString("status", "PENDING"),
                            obj.optString("host", "Filate Device"),
                            obj.optString("app", "")
                        )
                    }
                }
                if (res.isFailure) {
                    withContext(Dispatchers.Main) {
                        isConnecting = false
                        pairingPeerName = null
                        Toast.makeText(context, "Unable to pair with Filate device", Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }
                val (status, hName, appTag) = res.getOrThrow()
                if (appTag != FILATE_APP_MAGIC) {
                    withContext(Dispatchers.Main) {
                        isConnecting = false
                        pairingPeerName = null
                        Toast.makeText(context, "Target is not running Filate", Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }
                hostName = hName
                pairingPeerName = hName
                if (status == "APPROVED") {
                    approved = true
                    break
                } else if (status == "DECLINED") {
                    declined = true
                    break
                }
                delay(1000L)
            }

            if (declined || !approved) {
                isConnecting = false
                pairingPeerName = null
                Toast.makeText(context, if (declined) "$hostName declined connection" else "Connection timed out", Toast.LENGTH_SHORT).show()
                return@launch
            }

            // Connected! Fetch manifest
            val manifestRes = withContext(Dispatchers.IO) {
                runCatching {
                    val conn = URL("$targetUrl/manifest.json?cid=$encodedCid").openConnection() as HttpURLConnection
                    conn.setRequestProperty(FILATE_APP_HEADER_NAME, FILATE_APP_MAGIC)
                    conn.connectTimeout = 4000
                    conn.readTimeout = 5000
                    val json = JSONObject(conn.inputStream.bufferedReader().readText())
                    val arr = json.getJSONArray("files")
                    buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            add(RemoteFileMeta(obj.getInt("index"), obj.getString("name"), obj.optLong("size", 0L)))
                        }
                    }
                }
            }
            isConnecting = false
            pairingPeerName = null
            manifestRes.onSuccess { list ->
                connectedBaseUrl = targetUrl
                connectedClientToken = encodedCid
                connectedSenderName = hostName
                remoteFiles = list
                selectedRemoteIndices.clear()
                selectedRemoteIndices.addAll(list.map { it.index })
            }.onFailure { err ->
                Toast.makeText(context, "Manifest error: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun refreshRemoteList() {
        if (connectedBaseUrl.isBlank()) return
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val conn = URL("$connectedBaseUrl/manifest.json?cid=$connectedClientToken").openConnection() as HttpURLConnection
                    conn.setRequestProperty(FILATE_APP_HEADER_NAME, FILATE_APP_MAGIC)
                    val json = JSONObject(conn.inputStream.bufferedReader().readText())
                    val arr = json.getJSONArray("files")
                    buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            add(RemoteFileMeta(obj.getInt("index"), obj.getString("name"), obj.optLong("size", 0L)))
                        }
                    }
                }
            }
            res.onSuccess { list ->
                remoteFiles = list
                selectedRemoteIndices.clear()
                selectedRemoteIndices.addAll(list.map { it.index })
            }
        }
    }

    LaunchedEffect(initialReceiveUrl) {
        if (initialReceiveUrl.isNotBlank()) {
            connectFilatePeer(initialReceiveUrl)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Share Files", fontWeight = FontWeight.Bold)
                            Text(
                                "Filate P2P • ${Build.MODEL ?: "This Device"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (connectedSenderName != null || connectedReceiverName != null) {
                        TextButton(onClick = {
                            connectedSenderName = null
                            connectedBaseUrl = ""
                            remoteFiles = emptyList()
                            connectedReceiverName = null
                            peerRequests.clear()
                        }) {
                            Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Disconnect")
                        }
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
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Send") },
                    icon = { Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Receive") },
                    icon = { Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }

            if (selectedTab == 0) {
                // ── SEND TAB: Connect-First Filate Peer Pairing + Categorized Multi-Picker ──
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Pending connection requests from nearby Filate users
                    val pendingRequests = peerRequests.filter { it.approved == null }
                    items(pendingRequests, key = { it.clientId }) { req ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Devices, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${req.deviceName} wants to connect", fontWeight = FontWeight.Bold)
                                    Text("Filate app connection request", style = MaterialTheme.typography.labelSmall)
                                }
                                IconButton(onClick = {
                                    val idx = peerRequests.indexOfFirst { it.clientId == req.clientId }
                                    if (idx >= 0) peerRequests[idx] = req.copy(approved = false)
                                }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Decline", tint = MaterialTheme.colorScheme.error)
                                }
                                Button(
                                    onClick = {
                                        val idx = peerRequests.indexOfFirst { it.clientId == req.clientId }
                                        if (idx >= 0) peerRequests[idx] = req.copy(approved = true)
                                        connectedReceiverName = req.deviceName
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("Accept")
                                }
                            }
                        }
                    }

                    // Host Connection & QR Card
                    val activeUrl = serverBaseUrl
                    if (activeUrl != null) {
                        item {
                            val deepLink = "filate-share://$activeUrl?token=$sessionToken"
                            val qrBmp = remember(deepLink) { generateQrBitmap(deepLink, 420) }
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    if (qrBmp != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(116.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(Color.White)
                                                .padding(6.dp)
                                        ) {
                                            Image(
                                                bitmap = qrBmp.asImageBitmap(),
                                                contentDescription = "Filate Pair QR",
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (connectedReceiverName != null) Color(0xFF10B981).copy(alpha = 0.16f)
                                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = if (connectedReceiverName != null) "Connected: $connectedReceiverName"
                                                else "Waiting for Filate Peer",
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (connectedReceiverName != null) Color(0xFF10B981) else MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Text(
                                            text = "Filate-Only Direct Share",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = activeUrl.removePrefix("http://"),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${sharedFiles.size} queued • ${downloadsServed} sent (${FormatUtils.formatBytes(bytesServedTotal)})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Selected Queue Summary Bar
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { filePicker.launch(arrayOf("*/*")) },
                                modifier = Modifier.weight(1f).height(60.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Browse Files", fontWeight = FontWeight.SemiBold)
                            }
                            if (sharedFiles.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { sharedFiles.clear() },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Text("Clear (${sharedFiles.size})")
                                }
                            }
                        }
                    }

                    // Category Selector (SHAREit style tabs)
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ShareCategory.entries) { cat ->
                                FilterChip(
                                    selected = activeCategory == cat,
                                    onClick = { activeCategory = cat },
                                    label = { Text(cat.label, fontWeight = FontWeight.SemiBold) }
                                )
                            }
                        }
                    }

                    if (isLoadingCategory) {
                        item {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    } else if (categoryCandidates.isEmpty()) {
                        item {
                            Text(
                                text = "No ${activeCategory.label.lowercase()} found on device. Use Browse Files above.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                    } else {
                        items(categoryCandidates, key = { it.uri.toString() }) { candidate ->
                            val isQueued = sharedFiles.any { it.uri == candidate.uri }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isQueued) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.surfaceContainer,
                                border = if (isQueued) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (isQueued) {
                                            sharedFiles.removeAll { it.uri == candidate.uri }
                                        } else {
                                            sharedFiles.add(
                                                SharedLocalFile(
                                                    uri = candidate.uri,
                                                    name = candidate.name,
                                                    sizeBytes = candidate.sizeBytes,
                                                    categoryLabel = activeCategory.label
                                                )
                                            )
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ShareCandidatePreview(
                                        candidate = candidate,
                                        category = activeCategory
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(candidate.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(FormatUtils.formatBytes(candidate.sizeBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Checkbox(
                                        checked = isQueued,
                                        onCheckedChange = { checked ->
                                            if (checked && !isQueued) {
                                                sharedFiles.add(SharedLocalFile(candidate.uri, candidate.name, candidate.sizeBytes, activeCategory.label))
                                            } else if (!checked) {
                                                sharedFiles.removeAll { it.uri == candidate.uri }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // ── RECEIVE TAB: Filate Radar Discovery + Connected Peer Workspace ──
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (connectedSenderName == null) {
                        // Radar Card
                        item {
                            val radarColor = MaterialTheme.colorScheme.primary
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, radarColor.copy(alpha = 0.28f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(modifier = Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val r = size.minDimension / 2f
                                            drawCircle(radarColor.copy(alpha = 0.12f), radius = r, style = Stroke(2.dp.toPx()))
                                            drawCircle(radarColor.copy(alpha = 0.22f), radius = r * 0.68f, style = Stroke(2.dp.toPx()))
                                            drawCircle(radarColor.copy(alpha = 0.35f), radius = r * 0.38f, style = Stroke(2.dp.toPx()))
                                        }
                                        Surface(shape = CircleShape, color = radarColor.copy(alpha = 0.16f), modifier = Modifier.size(44.dp)) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = radarColor)
                                            }
                                        }
                                    }
                                    Text(
                                        text = when {
                                            pairingPeerName != null -> "Pairing with $pairingPeerName..."
                                            discoveredPeers.isEmpty() -> "Scanning for nearby Filate devices..."
                                            else -> "${discoveredPeers.size} Filate device(s) nearby"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Only devices running Filate on the same Wi-Fi or Hotspot appear here.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (isConnecting) {
                                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    }
                                }
                            }
                        }

                        // Nearby Filate Peers
                        items(discoveredPeers, key = { it.baseUrl }) { peer ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isConnecting) {
                                        connectFilatePeer(peer.baseUrl, peer.sessionToken)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                        modifier = Modifier.size(42.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Devices, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(peer.deviceName, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${peer.fileCount} files queued • ${FormatUtils.formatBytes(peer.totalBytes)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = { connectFilatePeer(peer.baseUrl, peer.sessionToken) },
                                        enabled = !isConnecting,
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Connect")
                                    }
                                }
                            }
                        }

                        item {
                            OutlinedButton(
                                onClick = onOpenScanner,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Scan Sender's Filate QR Code")
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = manualEndpoint,
                                    onValueChange = { manualEndpoint = it },
                                    label = { Text("Direct Filate IP:Port") },
                                    placeholder = { Text("192.168.43.1:45678") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = { connectFilatePeer(manualEndpoint) },
                                    enabled = manualEndpoint.isNotBlank() && !isConnecting,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Pair")
                                }
                            }
                        }
                    } else {
                        // ── CONNECTED WORKSPACE ──
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFF10B981).copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF10B981))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Connected to $connectedSenderName", fontWeight = FontWeight.Bold)
                                        Text("${remoteFiles.size} file(s) ready to receive", style = MaterialTheme.typography.labelSmall)
                                    }
                                    TextButton(onClick = { refreshRemoteList() }) {
                                        Text("Refresh")
                                    }
                                }
                            }
                        }

                        if (activeDownloadName != null) {
                            item {
                                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Receiving ${activeDownloadName}...", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${"%.1f".format(speedMbps)} MB/s", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                        }
                                        LinearProgressIndicator(progress = { downloadProgress }, modifier = Modifier.fillMaxWidth())
                                    }
                                }
                            }
                        }

                        if (remoteFiles.isNotEmpty()) {
                            item {
                                val toDownload = remoteFiles.filter { it.index in selectedRemoteIndices }
                                Button(
                                    onClick = {
                                        scope.launch {
                                            val destDir = File(
                                                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                                                "Filate Share"
                                            ).apply { if (!exists()) mkdirs() }
                                            var saved = 0
                                            for (fileMeta in toDownload) {
                                                activeDownloadName = fileMeta.name
                                                downloadProgress = 0f
                                                val outFile = File(destDir, fileMeta.name)
                                                val ok = withContext(Dispatchers.IO) {
                                                    runCatching {
                                                        val conn = URL("$connectedBaseUrl/file/${fileMeta.index}").openConnection() as HttpURLConnection
                                                        conn.setRequestProperty(FILATE_APP_HEADER_NAME, FILATE_APP_MAGIC)
                                                        val total = conn.contentLengthLong.coerceAtLeast(fileMeta.sizeBytes).coerceAtLeast(1L)
                                                        var readTotal = 0L
                                                        val tStart = System.currentTimeMillis()
                                                        BufferedInputStream(conn.inputStream).use { input ->
                                                            FileOutputStream(outFile).use { fos ->
                                                                val buf = ByteArray(128 * 1024)
                                                                while (true) {
                                                                    val r = input.read(buf)
                                                                    if (r <= 0) break
                                                                    fos.write(buf, 0, r)
                                                                    readTotal += r
                                                                    val elapsedSec = ((System.currentTimeMillis() - tStart).coerceAtLeast(50L)) / 1000f
                                                                    val mbps = (readTotal / (1024f * 1024f)) / elapsedSec
                                                                    val p = (readTotal.toFloat() / total).coerceIn(0f, 1f)
                                                                    withContext(Dispatchers.Main) {
                                                                        downloadProgress = p
                                                                        speedMbps = mbps
                                                                    }
                                                                }
                                                            }
                                                        }
                                                        MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), null, null)
                                                        true
                                                    }.getOrDefault(false)
                                                }
                                                if (ok) saved++
                                            }
                                            activeDownloadName = null
                                            completedReceivedCount += saved
                                            Toast.makeText(context, "Saved $saved file(s) to Downloads/Filate Share", Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    enabled = toDownload.isNotEmpty() && activeDownloadName == null,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Receive ${toDownload.size} Selected Files", fontWeight = FontWeight.Bold)
                                }
                            }

                            items(remoteFiles, key = { it.index }) { f ->
                                val isChecked = f.index in selectedRemoteIndices
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (isChecked) selectedRemoteIndices.remove(f.index)
                                            else selectedRemoteIndices.add(f.index)
                                        }
                                ) {
                                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.AutoMirrored.Rounded.InsertDriveFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                                            Text(FormatUtils.formatBytes(f.sizeBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = { checked ->
                                                if (checked && !isChecked) selectedRemoteIndices.add(f.index)
                                                else if (!checked) selectedRemoteIndices.remove(f.index)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (completedReceivedCount > 0) {
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(18.dp))
                                    Text("$completedReceivedCount file(s) saved in Downloads/Filate Share", color = Color(0xFF10B981), fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareCandidatePreview(
    candidate: DeviceMediaCandidate,
    category: ShareCategory
) {
    val context = LocalContext.current
    val thumbBmp by produceState<Bitmap?>(initialValue = null, candidate.uri, candidate.pathHint, category) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                when (category) {
                    ShareCategory.PHOTOS, ShareCategory.VIDEOS -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            context.contentResolver.loadThumbnail(candidate.uri, AndroidSize(144, 144), null)
                        } else if (category == ShareCategory.VIDEOS && candidate.pathHint.isNotBlank()) {
                            @Suppress("DEPRECATION")
                            ThumbnailUtils.createVideoThumbnail(candidate.pathHint, MediaStore.Images.Thumbnails.MINI_KIND)
                        } else null
                    }
                    ShareCategory.APKS -> {
                        val pm = context.packageManager
                        var apkPath = candidate.pathHint
                        var tempFile: File? = null
                        if (apkPath.isBlank() || !File(apkPath).canRead()) {
                            tempFile = File(context.cacheDir, "apk_icon_${candidate.name.hashCode()}.apk")
                            if (!tempFile.exists() || tempFile.length() == 0L) {
                                context.contentResolver.openInputStream(candidate.uri)?.use { inp ->
                                    FileOutputStream(tempFile).use { fos ->
                                        inp.copyTo(fos)
                                    }
                                }
                            }
                            apkPath = tempFile.absolutePath
                        }
                        val pkgInfo = pm.getPackageArchiveInfo(apkPath, PackageManager.GET_META_DATA)
                        val appInfo = pkgInfo?.applicationInfo
                        if (appInfo != null) {
                            appInfo.sourceDir = apkPath
                            appInfo.publicSourceDir = apkPath
                            appInfo.loadIcon(pm).toBitmap(96, 96)
                        } else null
                    }
                    else -> null
                }
            }.getOrNull()
        }
    }

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        when (category) {
            ShareCategory.PHOTOS -> {
                if (thumbBmp != null) {
                    Image(bitmap = thumbBmp!!.asImageBitmap(), contentDescription = candidate.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    AsyncImage(model = candidate.uri, contentDescription = candidate.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
            }
            ShareCategory.VIDEOS -> {
                if (thumbBmp != null) {
                    Image(bitmap = thumbBmp!!.asImageBitmap(), contentDescription = candidate.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(Icons.Rounded.VideoFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                }
            }
            ShareCategory.APKS -> {
                if (thumbBmp != null) {
                    Image(bitmap = thumbBmp!!.asImageBitmap(), contentDescription = candidate.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(4.dp))
                } else {
                    Icon(Icons.Rounded.Android, contentDescription = null, tint = Color(0xFF3DDC84))
                }
            }
            ShareCategory.AUDIO -> {
                Icon(Icons.Rounded.AudioFile, contentDescription = null, tint = Color(0xFFEC4899))
            }
            ShareCategory.DOCS -> {
                val ext = candidate.name.substringAfterLast('.', "DOC").uppercase().take(4)
                val badgeColor = when (ext) {
                    "PDF" -> Color(0xFFE53935)
                    "XLS", "XLSX", "CSV" -> Color(0xFF16A34A)
                    "DOC", "DOCX" -> Color(0xFF2563EB)
                    "PPT", "PPTX" -> Color(0xFFEA580C)
                    else -> MaterialTheme.colorScheme.primary
                }
                Surface(shape = RoundedCornerShape(8.dp), color = badgeColor.copy(alpha = 0.16f)) {
                    Text(ext, color = badgeColor, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp))
                }
            }
        }
    }
}

private suspend fun queryDeviceMediaByCategory(
    context: android.content.Context,
    category: ShareCategory
): List<DeviceMediaCandidate> = withContext(Dispatchers.IO) {
    val results = mutableListOf<DeviceMediaCandidate>()
    runCatching {
        val uri: Uri = when (category) {
            ShareCategory.PHOTOS -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            ShareCategory.VIDEOS -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            ShareCategory.AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            ShareCategory.DOCS, ShareCategory.APKS -> MediaStore.Files.getContentUri("external")
        }
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATA
        )
        val selection = when (category) {
            ShareCategory.DOCS -> "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE '%.pdf' OR ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE '%.doc%' OR ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE '%.xls%' OR ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE '%.ppt%' OR ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE '%.txt'"
            ShareCategory.APKS -> "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE '%.apk'"
            else -> null
        }
        val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        context.contentResolver.query(uri, projection, selection, null, sortOrder)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
            val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
            val dataCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
            while (cursor.moveToNext() && results.size < 60) {
                val id = cursor.getLong(idCol)
                val name = if (nameCol >= 0) cursor.getString(nameCol) ?: "item_$id" else "item_$id"
                val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                val path = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                val itemUri = ContentUris.withAppendedId(uri, id)
                if (size > 0L) {
                    results.add(DeviceMediaCandidate(itemUri, name, size, path))
                }
            }
        }
    }
    results
}

private fun parseQueryParams(rawQuery: String): Map<String, String> {
    if (rawQuery.isBlank()) return emptyMap()
    return rawQuery.split("&").mapNotNull { part ->
        val idx = part.indexOf('=')
        if (idx <= 0) null
        else {
            val k = runCatching { URLDecoder.decode(part.substring(0, idx), "UTF-8") }.getOrDefault(part.substring(0, idx))
            val v = runCatching { URLDecoder.decode(part.substring(idx + 1), "UTF-8") }.getOrDefault(part.substring(idx + 1))
            k to v
        }
    }.toMap()
}

private fun getLocalWifiIpAddress(): String? {
    return runCatching {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
        for (intf in interfaces) {
            if (!intf.isUp || intf.isLoopback) continue
            for (addr in intf.inetAddresses) {
                if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                    return addr.hostAddress
                }
            }
        }
        null
    }.getOrNull()
}

private fun generateQrBitmap(content: String, sizePx: Int): Bitmap? {
    return runCatching {
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bmp.setPixel(x, y, if (bitMatrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }
        bmp
    }.getOrNull()
}
