package com.vaultgallery.app.transfer

import android.content.Context
import android.util.Log
import com.vaultgallery.app.crypto.ChunkedAesGcmCrypto
import com.vaultgallery.app.crypto.VaultMode
import com.vaultgallery.app.crypto.VaultSession
import com.vaultgallery.app.data.VaultMediaRepository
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
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

data class LanTransferState(
    val isRunning: Boolean = false,
    val url: String = "",
    val oneTimePin: String = "",
    val allowBrowseDownload: Boolean = false,
    val uploadedCount: Int = 0,
    val pinLockedOut: Boolean = false,
    val recentLogs: List<String> = emptyList(),
    val errorMessage: String? = null,
)

/**
 * Pure-Kotlin lightweight LAN Wi-Fi HTTP/1.1 transfer server (zero third-party dependencies).
 *
 * Security design:
 * - Binds strictly to the active private LAN Wi-Fi IPv4 interface.
 * - Requires a fresh cryptographically random 6-digit one-time PIN per session (locks out after 5 bad tries).
 * - Upload-only by default (`allowBrowseDownload = false`); uploaded media streams straight into a
 *   private temp staging file, encrypts into Vault via AES-256-GCM, and deletes the temp file in `finally`.
 * - Strictly disabled in Decoy mode; automatically stopped when locking the vault or leaving the screen.
 */
class LanTransferServer(
    private val context: Context,
    private val session: VaultSession,
    private val repository: VaultMediaRepository,
    private val onEncryptedImportComplete: suspend () -> Unit = {},
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val random = SecureRandom()
    private val validTokens = ConcurrentHashMap.newKeySet<String>()
    private val failedPinAttempts = AtomicInteger(0)

    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    private val _state = MutableStateFlow(LanTransferState())
    val state: StateFlow<LanTransferState> = _state.asStateFlow()

    @Volatile
    private var currentPin: String = ""

    @Volatile
    private var allowBrowse: Boolean = false

    fun setAllowBrowseDownload(allow: Boolean) {
        allowBrowse = allow
        _state.update { it.copy(allowBrowseDownload = allow) }
    }

    fun start(preferredPort: Int = 8787): Result<String> {
        if (!session.isUnlocked.value || session.vaultMode.value != VaultMode.REAL) {
            return Result.failure(IllegalStateException("仅在真库解锁状态下可开启局域网互传"))
        }
        if (_state.value.isRunning) return Result.success(_state.value.url)

        val lanIp = findLanIpv4Address()
            ?: return Result.failure(IllegalStateException("未检测到局域网 Wi-Fi IP，请确认手机已连接 Wi-Fi"))

        return runCatching {
            val bindAddr = InetAddress.getByName(lanIp)
            val ss = runCatching { ServerSocket(preferredPort, 16, bindAddr) }
                .getOrElse { ServerSocket(0, 16, bindAddr) }
            serverSocket = ss

            val pin = generateSixDigitPin(random)
            currentPin = pin
            validTokens.clear()
            failedPinAttempts.set(0)

            val url = "http://$lanIp:${ss.localPort}"
            _state.value = LanTransferState(
                isRunning = true,
                url = url,
                oneTimePin = pin,
                allowBrowseDownload = allowBrowse,
                uploadedCount = 0,
                pinLockedOut = false,
                recentLogs = listOf("已开启局域网服务：$url"),
            )

            acceptJob = scope.launch {
                while (isActive && !ss.isClosed) {
                    val client = try {
                        ss.accept()
                    } catch (_: Throwable) {
                        break
                    }
                    launch { handleClient(client) }
                }
            }
            url
        }.onFailure { err ->
            stop()
            _state.update { it.copy(errorMessage = err.localizedMessage ?: "启动局域网服务失败") }
        }
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        validTokens.clear()
        currentPin = ""
        failedPinAttempts.set(0)
        _state.update {
            it.copy(
                isRunning = false,
                url = "",
                oneTimePin = "",
                pinLockedOut = false,
            )
        }
    }

    private suspend fun handleClient(socket: Socket) {
        socket.use { s ->
            runCatching {
                s.soTimeout = 60_000
                val input = BufferedInputStream(s.getInputStream(), 64 * 1024)
                val output = BufferedOutputStream(s.getOutputStream(), 64 * 1024)

                val requestLine = readLineCrlf(input) ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) return
                val method = parts[0].uppercase()
                val rawTarget = parts[1]

                val headers = LinkedHashMap<String, String>()
                while (true) {
                    val line = readLineCrlf(input) ?: break
                    if (line.isEmpty()) break
                    val colon = line.indexOf(':')
                    if (colon > 0) {
                        headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
                    }
                }

                val path = rawTarget.substringBefore('?')
                val query = parseQueryParams(rawTarget.substringAfter('?', ""))
                val contentLength = headers["content-length"]?.toLongOrNull() ?: 0L
                val token = headers["x-vault-token"] ?: query["token"].orEmpty()

                when {
                    method == "GET" && (path == "/" || path == "/index.html") -> {
                        writeResponse(output, 200, "text/html; charset=utf-8", PORTAL_HTML.toByteArray(Charsets.UTF_8))
                    }

                    method == "POST" && path == "/api/auth" -> {
                        if (failedPinAttempts.get() >= MAX_PIN_ATTEMPTS) {
                            writeJson(output, 429, """{"ok":false,"error":"尝试次数过多，请在手机端重新开启服务"}""")
                            return
                        }
                        val bodyBytes = readFixedBytes(input, contentLength.coerceAtMost(1024L).toInt())
                        val bodyStr = String(bodyBytes, Charsets.UTF_8)
                        val pinMatch = Regex(""""pin"\s*:\s*"(\d{6})"""").find(bodyStr)?.groupValues?.getOrNull(1)
                            ?: query["pin"]
                        if (pinMatch != null && pinMatch == currentPin && currentPin.isNotEmpty()) {
                            failedPinAttempts.set(0)
                            val newTok = UUID.randomUUID().toString().replace("-", "")
                            validTokens.add(newTok)
                            appendLog("电脑端 (${s.inetAddress.hostAddress}) PIN 鉴权通过")
                            writeJson(output, 200, """{"ok":true,"token":"$newTok","allowBrowse":$allowBrowse}""")
                        } else {
                            val tries = failedPinAttempts.incrementAndGet()
                            if (tries >= MAX_PIN_ATTEMPTS) {
                                _state.update { it.copy(pinLockedOut = true) }
                                appendLog("⚠ PIN 连续输错 $tries 次，已自动锁定鉴权")
                            }
                            writeJson(output, 403, """{"ok":false,"error":"PIN 码错误（剩余 ${ (MAX_PIN_ATTEMPTS - tries).coerceAtLeast(0) } 次）"}""")
                        }
                    }

                    !isAuthorized(token) -> {
                        writeJson(output, 401, """{"ok":false,"error":"未鉴权或会话已过期，请重新输入 6 位 PIN"}""")
                    }

                    method == "POST" && path == "/api/upload" -> {
                        handleUpload(input, output, contentLength, query["filename"].orEmpty())
                    }

                    method == "GET" && path == "/api/list" -> {
                        if (!allowBrowse) {
                            writeJson(output, 403, """{"ok":false,"error":"当前为「仅上传模式」，请在手机端开启允许浏览开关"}""")
                            return
                        }
                        val items = repository.getAllActiveForLan()
                        val jsonList = items.joinToString(",") { ent ->
                            val safeName = ent.originalName.replace("\\", "\\\\").replace("\"", "\\\"")
                            """{"id":"${ent.id}","name":"$safeName","size":${ent.sizeBytes},"type":"${ent.mediaType.name}"}"""
                        }
                        writeJson(output, 200, """{"ok":true,"items":[$jsonList]}""")
                    }

                    method == "GET" && path == "/api/download" -> {
                        if (!allowBrowse) {
                            writeJson(output, 403, """{"ok":false,"error":"未开启浏览下载权限"}""")
                            return
                        }
                        val id = query["id"].orEmpty()
                        val entity = if (id.isNotBlank()) repository.getById(id) else null
                        val encFile = entity?.let { repository.getEncryptedMediaFile(it.id) }
                        if (entity == null || encFile == null || !encFile.isFile) {
                            writeJson(output, 404, """{"ok":false,"error":"文件不存在"}""")
                            return
                        }
                        val header = ChunkedAesGcmCrypto.readHeader(encFile)
                        val safeName = entity.originalName.replace("\"", "_")
                        val respHead = buildString {
                            append("HTTP/1.1 200 OK\r\n")
                            append("Content-Type: ${entity.mimeType.ifBlank { "application/octet-stream" }}\r\n")
                            append("Content-Length: ${header.plaintextLength}\r\n")
                            append("Content-Disposition: attachment; filename=\"$safeName\"\r\n")
                            append("Connection: close\r\n\r\n")
                        }
                        output.write(respHead.toByteArray(Charsets.UTF_8))
                        session.withVmk { vmk ->
                            ChunkedAesGcmCrypto.decryptToStream(encFile, output, vmk)
                        }
                        output.flush()
                        appendLog("已安全流式传出：${entity.originalName.take(22)}")
                    }

                    else -> {
                        writeJson(output, 404, """{"ok":false,"error":"Not found"}""")
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "LAN client error: ${err.message}")
            }
        }
    }

    private suspend fun handleUpload(
        input: InputStream,
        output: OutputStream,
        contentLength: Long,
        rawName: String,
    ) {
        if (contentLength <= 0L) {
            writeJson(output, 400, """{"ok":false,"error":"空文件无法上传"}""")
            return
        }
        val safeName = sanitizeFilename(rawName)
        val stageDir = File(context.cacheDir, "lan_upload/${UUID.randomUUID()}").apply { mkdirs() }
        val tempFile = File(stageDir, safeName)
        try {
            FileOutputStream(tempFile).use { fos ->
                val buf = ByteArray(128 * 1024)
                var remaining = contentLength
                while (remaining > 0L) {
                    val toRead = minOf(buf.size.toLong(), remaining).toInt()
                    val n = input.read(buf, 0, toRead)
                    if (n == -1) break
                    fos.write(buf, 0, n)
                    remaining -= n
                }
            }
            val summary = repository.importLocalFiles(
                files = listOf(tempFile),
                deleteOriginals = true,
                targetFolderId = null,
            )
            if (summary.importedCount > 0 || summary.duplicateCount > 0) {
                _state.update { it.copy(uploadedCount = it.uploadedCount + 1) }
                val note = if (summary.duplicateCount > 0) "已存在跳过" else "已加密入库"
                appendLog("✓ $safeName（$note）")
                onEncryptedImportComplete()
                writeJson(output, 200, """{"ok":true,"status":"$note"}""")
            } else {
                writeJson(output, 500, """{"ok":false,"error":"加密入库失败（仅支持视频与图片格式）"}""")
            }
        } finally {
            runCatching { stageDir.deleteRecursively() }
        }
    }

    private fun isAuthorized(token: String): Boolean {
        return token.isNotEmpty() && token in validTokens && session.isUnlocked.value && session.vaultMode.value == VaultMode.REAL
    }

    private fun appendLog(msg: String) {
        _state.update { st ->
            st.copy(recentLogs = (listOf(msg) + st.recentLogs).take(25))
        }
    }

    private fun writeJson(output: OutputStream, statusCode: Int, json: String) {
        writeResponse(output, statusCode, "application/json; charset=utf-8", json.toByteArray(Charsets.UTF_8))
    }

    private fun writeResponse(output: OutputStream, statusCode: Int, contentType: String, body: ByteArray) {
        val reason = when (statusCode) {
            200 -> "OK"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            403 -> "Forbidden"
            404 -> "Not Found"
            429 -> "Too Many Requests"
            else -> "Internal Server Error"
        }
        val header = "HTTP/1.1 $statusCode $reason\r\n" +
            "Content-Type: $contentType\r\n" +
            "Content-Length: ${body.size}\r\n" +
            "Cache-Control: no-store\r\n" +
            "Connection: close\r\n\r\n"
        output.write(header.toByteArray(Charsets.UTF_8))
        output.write(body)
        output.flush()
    }

    private fun readLineCrlf(input: InputStream): String? {
        val baos = ByteArrayOutputStream(128)
        var prev = -1
        while (true) {
            val b = input.read()
            if (b == -1) {
                return if (baos.size() == 0) null else String(baos.toByteArray(), Charsets.UTF_8)
            }
            if (b == '\n'.code) {
                val arr = baos.toByteArray()
                val len = if (prev == '\r'.code && arr.isNotEmpty()) arr.size - 1 else arr.size
                return String(arr, 0, len, Charsets.UTF_8)
            }
            baos.write(b)
            prev = b
        }
    }

    private fun readFixedBytes(input: InputStream, count: Int): ByteArray {
        if (count <= 0) return ByteArray(0)
        val out = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val n = input.read(out, offset, count - offset)
            if (n == -1) break
            offset += n
        }
        return if (offset == count) out else out.copyOf(offset)
    }

    companion object {
        private const val TAG = "LanTransferServer"
        private const val MAX_PIN_ATTEMPTS = 5

        internal fun generateSixDigitPin(rng: SecureRandom = SecureRandom()): String {
            return String.format("%06d", rng.nextInt(1_000_000))
        }

        internal fun sanitizeFilename(raw: String): String {
            val decoded = runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
            val leaf = decoded.substringAfterLast('/').substringAfterLast('\\')
            val clean = leaf.replace(Regex("""[<>:"|?*\x00-\x1F]"""), "_").trim()
            return clean.ifBlank { "lan_upload_${System.currentTimeMillis()}.mp4" }
        }

        internal fun parseQueryParams(rawQuery: String): Map<String, String> {
            if (rawQuery.isBlank()) return emptyMap()
            val map = LinkedHashMap<String, String>()
            rawQuery.split("&").forEach { pair ->
                val idx = pair.indexOf('=')
                if (idx > 0) {
                    val k = runCatching { URLDecoder.decode(pair.substring(0, idx), "UTF-8") }.getOrDefault(pair.substring(0, idx))
                    val v = runCatching { URLDecoder.decode(pair.substring(idx + 1), "UTF-8") }.getOrDefault(pair.substring(idx + 1))
                    map[k] = v
                }
            }
            return map
        }

        fun findLanIpv4Address(): String? {
            return runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                // Prefer wlan* interfaces first, then any private IPv4 interface
                val ordered = interfaces.sortedByDescending { iface ->
                    when {
                        iface.name.startsWith("wlan", true) -> 3
                        iface.name.startsWith("eth", true) -> 2
                        else -> 1
                    }
                }
                for (iface in ordered) {
                    if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                    for (addr in iface.inetAddresses.toList()) {
                        if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                            return@runCatching addr.hostAddress
                        }
                    }
                }
                null
            }.getOrNull()
        }

        private val PORTAL_HTML = """
<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1" />
<title>VaultGallery 局域网安全互传</title>
<style>
  body { background:#0B0E14; color:#E8EDF5; font-family:-apple-system,BlinkMacSystemFont,sans-serif; margin:0; padding:24px; }
  .card { max-width:680px; margin:0 auto; background:#141923; border:1px solid #263042; border-radius:16px; padding:24px; }
  h1 { margin:0 0 8px; font-size:20px; }
  .sub { color:#8FA0B8; font-size:13px; margin-bottom:20px; }
  input[type=text] { width:180px; font-size:22px; letter-spacing:6px; text-align:center; padding:10px; border-radius:10px; border:1px solid #35445E; background:#0D1119; color:#fff; }
  button { background:#38BDF8; color:#04101B; border:none; border-radius:10px; padding:10px 18px; font-weight:700; cursor:pointer; }
  button:disabled { opacity:0.5; cursor:default; }
  .drop { border:2px dashed #38BDF8; border-radius:14px; padding:36px 16px; text-align:center; margin-top:16px; cursor:pointer; background:rgba(56,189,248,0.06); }
  .log { margin-top:14px; font-size:13px; color:#9FB2C9; line-height:1.7; max-height:220px; overflow:auto; }
  .item { display:flex; justify-content:space-between; align-items:center; padding:8px 0; border-bottom:1px solid #1E2635; font-size:13px; }
  a { color:#38BDF8; text-decoration:none; }
  .hidden { display:none; }
</style>
</head>
<body>
<div class="card">
  <h1>🔒 VaultGallery 局域网加密互传</h1>
  <div class="sub">文件直接流式上传到手机并即时 AES-256-GCM 加密入库，不经外网中转。</div>
  <div id="authBox">
    <p style="font-size:13px;color:#9FB2C9;">请输入手机端显示的 6 位一次性 PIN 码：</p>
    <input id="pin" type="text" maxlength="6" placeholder="000000" />
    <button onclick="login()">验证进入</button>
    <div id="authErr" style="color:#FB7185;margin-top:8px;font-size:13px;"></div>
  </div>
  <div id="mainBox" class="hidden">
    <div class="drop" id="dropZone" onclick="document.getElementById('fileInput').click()">
      <div style="font-size:15px;font-weight:600;">拖拽视频或图片到此处，或点击选择文件</div>
      <div style="font-size:12px;color:#8FA0B8;margin-top:6px;">支持多文件批量上传，直达手机私密保险箱</div>
      <input id="fileInput" type="file" multiple accept="video/*,image/*" class="hidden" onchange="uploadFiles(this.files)" />
    </div>
    <div id="statusLog" class="log"></div>
    <div id="browseSection" class="hidden" style="margin-top:20px;">
      <div style="display:flex;justify-content:space-between;align-items:center;">
        <strong style="font-size:14px;">私密库文件列表</strong>
        <button onclick="loadList()" style="padding:6px 12px;font-size:12px;">刷新</button>
      </div>
      <div id="fileList" style="margin-top:8px;"></div>
    </div>
  </div>
</div>
<script>
let TOKEN = '';
async function login() {
  const pin = document.getElementById('pin').value.trim();
  const r = await fetch('/api/auth', { method:'POST', headers:{'Content-Type':'application/json'}, body: JSON.stringify({pin}) });
  const j = await r.json();
  if (!j.ok) { document.getElementById('authErr').textContent = j.error || '验证失败'; return; }
  TOKEN = j.token;
  document.getElementById('authBox').classList.add('hidden');
  document.getElementById('mainBox').classList.remove('hidden');
  if (j.allowBrowse) { document.getElementById('browseSection').classList.remove('hidden'); loadList(); }
}
const dz = document.getElementById('dropZone');
dz.addEventListener('dragover', e => { e.preventDefault(); dz.style.background='rgba(56,189,248,0.16)'; });
dz.addEventListener('dragleave', () => { dz.style.background='rgba(56,189,248,0.06)'; });
dz.addEventListener('drop', e => { e.preventDefault(); dz.style.background='rgba(56,189,248,0.06)'; uploadFiles(e.dataTransfer.files); });
async function uploadFiles(files) {
  const log = document.getElementById('statusLog');
  for (const f of files) {
    const row = document.createElement('div');
    row.textContent = '⏳ 正在上传并加密：' + f.name + '...';
    log.prepend(row);
    try {
      const r = await fetch('/api/upload?filename=' + encodeURIComponent(f.name), {
        method: 'POST',
        headers: { 'X-Vault-Token': TOKEN },
        body: f
      });
      const j = await r.json();
      row.textContent = j.ok ? ('✅ ' + f.name + ' (' + j.status + ')') : ('❌ ' + f.name + '：' + (j.error || '失败'));
    } catch (e) { row.textContent = '❌ ' + f.name + ' 网络错误'; }
  }
}
async function loadList() {
  const r = await fetch('/api/list', { headers: { 'X-Vault-Token': TOKEN } });
  const j = await r.json();
  const box = document.getElementById('fileList');
  if (!j.ok) { box.textContent = j.error || ''; return; }
  box.innerHTML = j.items.map(it =>
    '<div class="item"><span>' + it.name + ' (' + (it.size/1048576).toFixed(1) + ' MB)</span>' +
    '<a href="/api/download?id=' + encodeURIComponent(it.id) + '&token=' + encodeURIComponent(TOKEN) + '">下载</a></div>'
  ).join('');
}
</script>
</body>
</html>
        """.trimIndent()
    }
}
