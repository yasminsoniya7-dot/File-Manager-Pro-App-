package com.example.data.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Environment
import com.example.core.FileUtils
import com.example.data.local.TransferHistoryDao
import com.example.data.local.TransferHistoryEntity
import com.example.domain.model.FileItem
import com.example.domain.model.TransferPeer
import com.example.domain.model.TransferSessionInfo
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Offline Wi-Fi / LAN & Browser-based local file transfer engine.
 * Requires no internet; protects transfers with a per-session random pairing token and user approval.
 */
class LanTransferService(
    private val context: Context,
    private val historyDao: TransferHistoryDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var serverJob: Job? = null
    private val isRunningFlag = AtomicBoolean(false)

    private var nsdManager: NsdManager? = null
    private var regListener: NsdManager.RegistrationListener? = null
    private var discListener: NsdManager.DiscoveryListener? = null

    private var approvedFiles: List<FileItem> = emptyList()
    private var sessionToken: String = ""

    private val _session = MutableStateFlow(TransferSessionInfo())
    val session: StateFlow<TransferSessionInfo> = _session.asStateFlow()

    private val _peers = MutableStateFlow<List<TransferPeer>>(emptyList())
    val peers: StateFlow<List<TransferPeer>> = _peers.asStateFlow()

    fun startServer(port: Int, requirePin: Boolean, filesToShare: List<FileItem>): Result<TransferSessionInfo> {
        stopServer()
        return runCatching {
            val validFiles = filesToShare.filter { !it.isDirectory && File(it.path).exists() }
            approvedFiles = validFiles
            sessionToken = if (requirePin) generatePairingPin() else "OPEN"
            val socket = ServerSocket(port)
            serverSocket = socket
            val actualPort = socket.localPort
            val ip = findLocalIpv4Address() ?: "127.0.0.1"
            val baseUrl = "http://$ip:$actualPort/?token=$sessionToken"

            val info = TransferSessionInfo(
                isRunning = true,
                serverUrl = baseUrl,
                pairingToken = sessionToken,
                qrPayload = baseUrl,
                sharedFileNames = validFiles.map { it.name },
                totalBytesToSend = validFiles.sumOf { it.sizeBytes },
                lastStatus = "Listening on $ip:$actualPort"
            )
            _session.value = info
            isRunningFlag.set(true)
            registerNsdService(actualPort)

            serverJob = scope.launch {
                while (isActive && isRunningFlag.get()) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    launch { handleClient(client) }
                }
            }
            info
        }
    }

    fun stopServer() {
        isRunningFlag.set(false)
        serverJob?.cancel()
        serverJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        unregisterNsdService()
        approvedFiles = emptyList()
        _session.value = TransferSessionInfo()
    }

    fun startDiscovery() {
        stopDiscovery()
        val mgr = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
        nsdManager = mgr
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (!serviceInfo.serviceType.contains("_filemaster._tcp")) return
                @Suppress("DEPRECATION")
                mgr.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(si: NsdServiceInfo, err: Int) = Unit
                    override fun onServiceResolved(si: NsdServiceInfo) {
                        @Suppress("DEPRECATION")
                        val host = si.host?.hostAddress ?: return
                        val peer = TransferPeer(
                            serviceName = si.serviceName,
                            host = host,
                            port = si.port,
                            deviceLabel = si.serviceName
                        )
                        _peers.update { list ->
                            (list.filterNot { it.host == peer.host && it.port == peer.port } + peer)
                        }
                    }
                })
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                _peers.update { list -> list.filterNot { it.serviceName == serviceInfo.serviceName } }
            }

            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) { stopDiscovery() }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
        }
        discListener = listener
        runCatching { mgr.discoverServices("_filemaster._tcp.", NsdManager.PROTOCOL_DNS_SD, listener) }
    }

    fun stopDiscovery() {
        val mgr = nsdManager ?: return
        val listener = discListener ?: return
        runCatching { mgr.stopServiceDiscovery(listener) }
        discListener = null
    }

    suspend fun downloadFromPeerUrl(rawUrl: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val parsed = URL(rawUrl.trim())
            require(parsed.protocol == "http") { "Use http:// local LAN URL" }
            val host = parsed.host
            require(isLocalLanHost(host)) { "Only local Wi-Fi / LAN addresses are permitted" }

            val conn = (parsed.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 20000
                requestMethod = "GET"
            }
            val code = conn.responseCode
            require(code in 200..299) { "Peer rejected request (HTTP $code)" }

            val disp = conn.getHeaderField("Content-Disposition").orEmpty()
            val guessed = Regex("filename=\"?([^\";]+)\"?").find(disp)?.groupValues?.getOrNull(1)
                ?: parsed.path.substringAfterLast('/').ifEmpty { "received_file_${System.currentTimeMillis()}" }
            val safeName = sanitizeFilename(URLDecoder.decode(guessed, "UTF-8"))

            val dlDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "FileMaster_Received"
            ).apply { mkdirs() }
            val dest = FileUtils.uniqueTargetFile(dlDir, safeName)

            val digest = MessageDigest.getInstance("SHA-256")
            var copied = 0L
            conn.inputStream.use { input ->
                FileOutputStream(dest).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var r = input.read(buf)
                    while (r > 0) {
                        output.write(buf, 0, r)
                        digest.update(buf, 0, r)
                        copied += r
                        r = input.read(buf)
                    }
                }
            }
            val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
            historyDao.insert(
                TransferHistoryEntity(
                    fileName = dest.name,
                    fileSizeBytes = copied,
                    direction = "RECEIVED",
                    peerLabel = host,
                    sha256 = sha256
                )
            )
            dest.absolutePath
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 520): Bitmap? = runCatching {
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bmp.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
            }
        }
        bmp
    }.getOrNull()

    private suspend fun handleClient(socket: Socket) {
        socket.use { client ->
            _session.update { it.copy(activeConnections = it.activeConnections + 1) }
            try {
                val input = BufferedInputStream(client.getInputStream())
                val out = BufferedOutputStream(client.getOutputStream())
                val requestLine = readLineAscii(input) ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) return
                val method = parts[0]
                val rawTarget = parts[1]
                val path = rawTarget.substringBefore("?")
                val query = rawTarget.substringAfter("?", "")
                val headers = mutableMapOf<String, String>()
                while (true) {
                    val line = readLineAscii(input) ?: break
                    if (line.isEmpty()) break
                    val idx = line.indexOf(':')
                    if (idx > 0) {
                        headers[line.substring(0, idx).trim().lowercase()] = line.substring(idx + 1).trim()
                    }
                }

                val queryToken = query.split("&").firstOrNull { it.startsWith("token=") }
                    ?.substringAfter("token=")?.let { URLDecoder.decode(it, "UTF-8") }.orEmpty()
                val headerToken = headers["x-pairing-token"].orEmpty()
                val suppliedToken = queryToken.ifEmpty { headerToken }

                if (sessionToken != "OPEN" && suppliedToken != sessionToken) {
                    writeHttpText(out, 403, "text/plain", "403 Forbidden: Invalid pairing token")
                    return
                }

                when {
                    method == "GET" && path == "/" -> {
                        writeHttpText(out, 200, "text/html; charset=utf-8", buildBrowserPortalHtml(sessionToken))
                    }
                    method == "GET" && path.startsWith("/download/") -> {
                        val idx = path.removePrefix("/download/").toIntOrNull()
                        val item = idx?.let { approvedFiles.getOrNull(it) }
                        if (item == null) {
                            writeHttpText(out, 404, "text/plain", "File not found")
                            return
                        }
                        streamFileWithRange(File(item.path), item.mimeType, headers["range"], out, client.inetAddress.hostAddress ?: "LAN")
                    }
                    method == "POST" && path == "/upload" -> {
                        val length = headers["content-length"]?.toLongOrNull() ?: 0L
                        val rawName = headers["x-filename"] ?: "upload_${System.currentTimeMillis()}.bin"
                        val safeName = sanitizeFilename(URLDecoder.decode(rawName, "UTF-8"))
                        if (length <= 0L || length > 1024L * 1024L * 1024L) {
                            writeHttpText(out, 400, "text/plain", "Invalid upload size")
                            return
                        }
                        val dlDir = File(
                            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                            "FileMaster_Received"
                        ).apply { mkdirs() }
                        val dest = FileUtils.uniqueTargetFile(dlDir, safeName)
                        val digest = MessageDigest.getInstance("SHA-256")
                        var remaining = length
                        val buf = ByteArray(16 * 1024)
                        FileOutputStream(dest).use { fos ->
                            while (remaining > 0L) {
                                val toRead = minOf(buf.size.toLong(), remaining).toInt()
                                val read = input.read(buf, 0, toRead)
                                if (read <= 0) break
                                fos.write(buf, 0, read)
                                digest.update(buf, 0, read)
                                remaining -= read
                            }
                        }
                        val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
                        historyDao.insert(
                            TransferHistoryEntity(
                                fileName = dest.name,
                                fileSizeBytes = dest.length(),
                                direction = "RECEIVED",
                                peerLabel = client.inetAddress.hostAddress ?: "Browser",
                                sha256 = sha256
                            )
                        )
                        _session.update { it.copy(lastStatus = "Received ${dest.name}") }
                        writeHttpText(out, 200, "application/json", "{\"ok\":true,\"name\":\"${dest.name}\"}")
                    }
                    else -> writeHttpText(out, 404, "text/plain", "Not Found")
                }
            } finally {
                _session.update { it.copy(activeConnections = (it.activeConnections - 1).coerceAtLeast(0)) }
            }
        }
    }

    private suspend fun streamFileWithRange(
        file: File,
        mimeType: String,
        rangeHeader: String?,
        out: BufferedOutputStream,
        peerIp: String
    ) {
        if (!file.exists() || !file.canRead()) {
            writeHttpText(out, 404, "text/plain", "Unavailable")
            return
        }
        val total = file.length()
        var start = 0L
        var end = (total - 1).coerceAtLeast(0L)
        var partial = false

        if (rangeHeader != null && rangeHeader.startsWith("bytes=")) {
            val spec = rangeHeader.removePrefix("bytes=").split("-")
            start = spec.getOrNull(0)?.toLongOrNull()?.coerceIn(0L, end) ?: 0L
            end = spec.getOrNull(1)?.takeIf { it.isNotEmpty() }?.toLongOrNull()?.coerceIn(start, end) ?: end
            partial = true
        }
        val contentLen = if (total == 0L) 0L else (end - start + 1).coerceAtLeast(0L)
        val encodedName = URLEncoder.encode(file.name, "UTF-8").replace("+", "%20")

        val headerStr = buildString {
            append(if (partial) "HTTP/1.1 206 Partial Content\r\n" else "HTTP/1.1 200 OK\r\n")
            append("Content-Type: $mimeType\r\n")
            append("Content-Length: $contentLen\r\n")
            append("Accept-Ranges: bytes\r\n")
            if (partial) append("Content-Range: bytes $start-$end/$total\r\n")
            append("Content-Disposition: attachment; filename=\"$encodedName\"\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(headerStr.toByteArray(Charsets.UTF_8))

        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            if (start > 0) fis.skip(start)
            val buf = ByteArray(16 * 1024)
            var left = contentLen
            while (left > 0) {
                val read = fis.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                if (read <= 0) break
                out.write(buf, 0, read)
                digest.update(buf, 0, read)
                left -= read
                _session.update { it.copy(bytesTransferred = it.bytesTransferred + read) }
            }
        }
        out.flush()
        historyDao.insert(
            TransferHistoryEntity(
                fileName = file.name,
                fileSizeBytes = contentLen,
                direction = "SENT",
                peerLabel = peerIp,
                sha256 = digest.digest().joinToString("") { "%02x".format(it) }
            )
        )
    }

    private fun buildBrowserPortalHtml(token: String): String {
        val rows = approvedFiles.mapIndexed { i, item ->
            "<li><a href=\"/download/$i?token=$token\">${escapeHtml(item.name)}</a> " +
                "<small>(${FileUtils.formatSize(item.sizeBytes)})</small></li>"
        }.joinToString("")
        return """
            <!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
            <title>File Manager Pro LAN Transfer</title>
            <style>body{font-family:sans-serif;background:#101827;color:#f4f7fb;padding:20px;max-width:640px;margin:auto}
            .card{background:#1e293b;padding:16px;border-radius:14px;margin-bottom:16px}
            a{color:#18C8D8;font-weight:bold;text-decoration:none}li{margin:10px 0}</style></head>
            <body><h2>FILE MANAGER PRO — Local LAN Transfer</h2>
            <div class="card"><h3>Approved Shared Files (${approvedFiles.size})</h3><ul>$rows</ul></div>
            <div class="card"><h3>Send File to Device</h3>
            <input type="file" id="f"><button onclick="up()">Upload</button><p id="st"></p></div>
            <script>
            async function up(){
              const el=document.getElementById('f'); if(!el.files.length) return;
              const file=el.files[0]; document.getElementById('st').innerText='Uploading...';
              const res=await fetch('/upload?token=$token',{method:'POST',headers:{'X-Filename':encodeURIComponent(file.name)},body:file});
              document.getElementById('st').innerText=res.ok?'Uploaded!':'Failed';
            }
            </script></body></html>
        """.trimIndent()
    }

    private fun registerNsdService(port: Int) {
        val mgr = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
        nsdManager = mgr
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = "FileMaster-${Build.MODEL.take(10)}"
            serviceType = "_filemaster._tcp."
            setPort(port)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(nsdServiceInfo: NsdServiceInfo) = Unit
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
            override fun onServiceUnregistered(arg0: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
        }
        regListener = listener
        runCatching { mgr.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener) }
    }

    private fun unregisterNsdService() {
        val mgr = nsdManager ?: return
        val listener = regListener ?: return
        runCatching { mgr.unregisterService(listener) }
        regListener = null
    }

    private fun findLocalIpv4Address(): String? = runCatching {
        NetworkInterface.getNetworkInterfaces()?.toList()?.flatMap { it.inetAddresses.toList() }
            ?.firstOrNull { addr -> addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress }
            ?.hostAddress
    }.getOrNull()

    private fun isLocalLanHost(host: String): Boolean {
        return host == "127.0.0.1" || host.startsWith("192.168.") || host.startsWith("10.") ||
            Regex("^172\\.(1[6-9]|2[0-9]|3[0-1])\\.").containsMatchIn(host)
    }

    private fun generatePairingPin(): String {
        val rnd = SecureRandom()
        return (100000 + rnd.nextInt(900000)).toString()
    }

    private fun sanitizeFilename(raw: String): String =
        raw.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^a-zA-Z0-9._ -]"), "_")
            .trim()
            .ifEmpty { "file_${System.currentTimeMillis()}" }

    private fun escapeHtml(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun readLineAscii(input: InputStream): String? {
        val baos = ByteArrayOutputStream()
        var b = input.read()
        if (b == -1) return null
        while (b != -1 && b != '\n'.code) {
            if (b != '\r'.code) baos.write(b)
            b = input.read()
        }
        return baos.toString(Charsets.UTF_8.name())
    }

    private fun writeHttpText(out: BufferedOutputStream, status: Int, mime: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val headers = "HTTP/1.1 $status OK\r\nContent-Type: $mime\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        out.write(headers.toByteArray(Charsets.UTF_8))
        out.write(bytes)
        out.flush()
    }
}
