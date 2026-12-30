package com.sharepro.app

import android.content.Context
import android.net.Uri
import android.net.wifi.WifiManager
import android.provider.OpenableColumns
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

data class ShareFile(val uri: Uri, val name: String, val fallbackName: String)

class ShareServer(private val context: Context) {
    @Volatile var status: String = "stopped"
        private set

    private var serverSocket: ServerSocket? = null
    private val running = AtomicBoolean(false)
    private val executor = Executors.newCachedThreadPool()
    private var files: List<ShareFile> = emptyList()
    private val port = 8765

    @Synchronized
    fun start(selected: List<ShareFile>) {
        if (running.get()) return
        files = selected.toList()
        try {
            serverSocket = ServerSocket(port)
            running.set(true)
            status = "running"
            executor.execute {
                while (running.get()) {
                    try {
                        val client = serverSocket?.accept() ?: break
                        executor.execute { handle(client) }
                    } catch (_: Exception) {
                        if (running.get()) status = "error"
                    }
                }
            }
        } catch (e: Exception) {
            status = "error: ${e.message ?: "Unable to start local server"}"
            running.set(false)
        }
    }

    fun localAddress(): String {
        val address = try {
            NetworkInterface.getNetworkInterfaces().toList()
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { it is Inet4Address && !it.isLoopbackAddress && it.isSiteLocalAddress }
                ?.hostAddress
        } catch (_: Exception) { null }
        return if (address == null) "Connect both devices to the same Wi-Fi or hotspot, then retry." else "http://$address:$port"
    }

    private fun handle(socket: Socket) {
        socket.use { s ->
            s.soTimeout = 30_000
            val input = BufferedInputStream(s.getInputStream())
            val output = BufferedOutputStream(s.getOutputStream())
            val requestLine = readLine(input) ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0]
            val path = parts[1].substringBefore('?')
            while (true) {
                val line = readLine(input) ?: break
                if (line.isEmpty()) break
            }
            when {
                method == "GET" && path == "/" -> respond(output, 200, "text/html; charset=utf-8", browserPage())
                method == "GET" && path == "/api/files" -> {
                    val body = files.mapIndexed { i, f ->
                        """{"id":$i,"name":"${jsonEscape(f.name)}"}"""
                    }.joinToString(",", "[", "]")
                    respond(output, 200, "application/json; charset=utf-8", body)
                }
                method == "GET" && path.startsWith("/api/file/") -> {
                    val index = path.removePrefix("/api/file/").toIntOrNull()
                    val file = index?.let { files.getOrNull(it) }
                    if (file == null) respond(output, 404, "text/plain", "File not found")
                    else streamFile(output, file)
                }
                else -> respond(output, 404, "text/plain", "Not found")
            }
        }
    }

    private fun streamFile(output: BufferedOutputStream, file: ShareFile) {
        val resolver = context.contentResolver
        val size = resolver.openAssetFileDescriptor(file.uri, "r")?.use { it.length } ?: -1L
        val safeName = URLEncoder.encode(file.name, StandardCharsets.UTF_8.name()).replace("+", "%20")
        val input = resolver.openInputStream(file.uri)
        if (input == null) {
            respond(output, 404, "text/plain", "Unable to read selected file")
            return
        }
        output.write(("HTTP/1.1 200 OK\r\nContent-Type: application/octet-stream\r\n" +
            "Content-Disposition: attachment; filename*=UTF-8''$safeName\r\n" +
            (if (size >= 0) "Content-Length: $size\r\n" else "") +
            "Connection: close\r\n\r\n").toByteArray())
        input.use { source -> source.copyTo(output, 64 * 1024) }
        output.flush()
    }

    private fun respond(out: BufferedOutputStream, code: Int, type: String, body: String) {
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        val phrase = if (code == 200) "OK" else "Not Found"
        out.write("HTTP/1.1 $code $phrase\r\nContent-Type: $type\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\nAccess-Control-Allow-Origin: *\r\n\r\n".toByteArray())
        out.write(bytes)
        out.flush()
    }

    private fun browserPage() = """
        <!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
        <title>SHAREPRO</title><style>
        body{margin:0;background:#0b1224;color:#fff;font:16px system-ui;padding:24px}
        h1{color:#65a8ff}p{color:#aab8d0}.file{display:block;background:#182541;color:white;padding:16px;margin:10px 0;border-radius:14px;text-decoration:none}
        small{color:#9eabc4}
        </style></head><body><h1>SHAREPRO</h1><p>Files shared by a nearby device</p><div id="files">Loading files…</div>
        <script>fetch('/api/files').then(r=>r.json()).then(fs=>{const box=document.getElementById('files');box.innerHTML='';
        if(!fs.length)box.textContent='No files are currently shared.';
        fs.forEach(f=>{const a=document.createElement('a');a.className='file';a.href='/api/file/'+f.id;a.textContent='⬇ '+f.name;a.download=f.name;box.appendChild(a);});})
        .catch(()=>document.getElementById('files').textContent='Could not load shared files.');</script></body></html>
    """.trimIndent()

    private fun readLine(input: BufferedInputStream): String? {
        val bytes = ArrayList<Byte>()
        while (true) {
            val b = input.read()
            if (b == -1) return if (bytes.isEmpty()) null else String(bytes.toByteArray(), StandardCharsets.ISO_8859_1)
            if (b == 10) break
            if (b != 13 && bytes.size < 8192) bytes.add(b.toByte())
        }
        return String(bytes.toByteArray(), StandardCharsets.ISO_8859_1)
    }

    private fun jsonEscape(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r")

    @Synchronized
    fun stop() {
        running.set(false)
        try { serverSocket?.close() } catch (_: Exception) {}
        serverSocket = null
        status = "stopped"
    }
}
