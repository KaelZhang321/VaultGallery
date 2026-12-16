package com.vaultgallery.app.cloud

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URLDecoder
import java.util.concurrent.TimeUnit

data class WebDavConfig(
    val serverUrl: String,
    val username: String,
    val password: String,
    val remoteFolder: String = "VaultGallery",
) {
    val isConfigured: Boolean
        get() = serverUrl.trim().startsWith("http://", ignoreCase = true) ||
            serverUrl.trim().startsWith("https://", ignoreCase = true)

    fun normalizedBaseUrl(): String {
        val base = serverUrl.trim().trimEnd('/')
        val folder = remoteFolder.trim().trim('/')
        return if (folder.isEmpty()) base else "$base/$folder"
    }
}

data class WebDavRemoteEntry(
    val name: String,
    val sizeBytes: Long,
    val isDirectory: Boolean,
)

/**
 * Lightweight, zero-extra-dependency WebDAV client over OkHttp compatible with
 * Synology DSM, fnOS (飞牛), Alist, Jianguoyun (坚果云), Nextcloud, and Apache/Nginx DAV.
 */
class WebDavClient {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private fun Request.Builder.withAuth(config: WebDavConfig): Request.Builder {
        if (config.username.isNotBlank() || config.password.isNotBlank()) {
            header("Authorization", Credentials.basic(config.username, config.password, Charsets.UTF_8))
        }
        return header("User-Agent", "VaultGallery-WebDAV/3.1")
    }

    suspend fun testConnection(config: WebDavConfig): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!config.isConfigured) throw IllegalArgumentException("请输入有效的 http(s):// WebDAV 地址")
            val rootUrl = config.serverUrl.trim().trimEnd('/') + "/"
            val body = PROPFIND_BODY.toRequestBody(XML_MEDIA_TYPE)
            val req = Request.Builder()
                .url(rootUrl)
                .method("PROPFIND", body)
                .header("Depth", "0")
                .withAuth(config)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.code == 401 || resp.code == 403) {
                    throw IOException("认证失败 (HTTP ${resp.code})，请检查 WebDAV 账号或应用专用密码")
                }
                if (resp.code !in 200..299 && resp.code != 207) {
                    throw IOException("服务器返回 HTTP ${resp.code}，请确认已开启 WebDAV 服务")
                }
            }
            ensureDirectory(config, "")
            "WebDAV 连接成功，已就绪备份目录 /${config.remoteFolder.trim('/')}"
        }
    }

    suspend fun ensureDirectory(config: WebDavConfig, relativeSubDir: String) = withContext(Dispatchers.IO) {
        val base = config.serverUrl.trim().trimEnd('/')
        val segments = (config.remoteFolder.trim('/').split("/") + relativeSubDir.trim('/').split("/"))
            .filter { it.isNotBlank() }
        var cur = base
        for (seg in segments) {
            cur = "$cur/$seg"
            val req = Request.Builder()
                .url("$cur/")
                .method("MKCOL", EMPTY_BODY)
                .withAuth(config)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                // 201 Created, 405 Method Not Allowed (already exists), 301/200 OK
                if (resp.code == 401 || resp.code == 403) {
                    throw IOException("创建目录权限不足 (HTTP ${resp.code})")
                }
            }
        }
    }

    suspend fun listDirectory(config: WebDavConfig, relativeSubDir: String): Map<String, WebDavRemoteEntry> =
        withContext(Dispatchers.IO) {
            val base = config.normalizedBaseUrl()
            val cleanSub = relativeSubDir.trim('/')
            val targetUrl = if (cleanSub.isEmpty()) "$base/" else "$base/$cleanSub/"
            val req = Request.Builder()
                .url(targetUrl)
                .method("PROPFIND", PROPFIND_BODY.toRequestBody(XML_MEDIA_TYPE))
                .header("Depth", "1")
                .withAuth(config)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.code == 404) return@withContext emptyMap()
                if (resp.code != 207 && resp.code !in 200..299) {
                    throw IOException("PROPFIND 失败 (HTTP ${resp.code})")
                }
                val xml = resp.body?.string().orEmpty()
                parsePropfindResponse(xml, cleanSub.ifEmpty { config.remoteFolder.trim('/') })
            }
        }

    suspend fun uploadFile(
        config: WebDavConfig,
        relativePath: String,
        localFile: File,
    ) = withContext(Dispatchers.IO) {
        val url = "${config.normalizedBaseUrl()}/${relativePath.trimStart('/')}"
        val req = Request.Builder()
            .url(url)
            .put(localFile.asRequestBody(OCTET_MEDIA_TYPE))
            .withAuth(config)
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful && resp.code != 201 && resp.code != 204) {
                throw IOException("上传 $relativePath 失败 (HTTP ${resp.code})")
            }
        }
    }

    suspend fun uploadBytes(
        config: WebDavConfig,
        relativePath: String,
        bytes: ByteArray,
    ) = withContext(Dispatchers.IO) {
        val url = "${config.normalizedBaseUrl()}/${relativePath.trimStart('/')}"
        val req = Request.Builder()
            .url(url)
            .put(bytes.toRequestBody(OCTET_MEDIA_TYPE))
            .withAuth(config)
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful && resp.code != 201 && resp.code != 204) {
                throw IOException("上传 $relativePath 失败 (HTTP ${resp.code})")
            }
        }
    }

    suspend fun downloadToFile(
        config: WebDavConfig,
        relativePath: String,
        destFile: File,
    ): Boolean = withContext(Dispatchers.IO) {
        val url = "${config.normalizedBaseUrl()}/${relativePath.trimStart('/')}"
        val req = Request.Builder()
            .url(url)
            .get()
            .withAuth(config)
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (resp.code == 404) return@withContext false
            if (!resp.isSuccessful) throw IOException("下载 $relativePath 失败 (HTTP ${resp.code})")
            val body = resp.body ?: return@withContext false
            destFile.parentFile?.mkdirs()
            val tmp = File(destFile.parentFile, "${destFile.name}.tmp")
            FileOutputStream(tmp).use { fos ->
                body.byteStream().use { input -> input.copyTo(fos, 128 * 1024) }
            }
            if (destFile.exists()) destFile.delete()
            if (!tmp.renameTo(destFile)) {
                tmp.copyTo(destFile, overwrite = true)
                tmp.delete()
            }
            true
        }
    }

    companion object {
        private val XML_MEDIA_TYPE = "application/xml; charset=utf-8".toMediaType()
        private val OCTET_MEDIA_TYPE = "application/octet-stream".toMediaType()
        private val EMPTY_BODY: RequestBody = ByteArray(0).toRequestBody(null)
        private const val PROPFIND_BODY = """<?xml version="1.0" encoding="utf-8"?>
<D:propfind xmlns:D="DAV:"><D:prop><D:getcontentlength/><D:resourcetype/></D:prop></D:propfind>"""

        private val RESPONSE_BLOCK_REGEX = Regex("""<(?:\w+:)?response\b[^>]*>(.*?)</(?:\w+:)?response>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        private val HREF_REGEX = Regex("""<(?:\w+:)?href[^>]*>(.*?)</(?:\w+:)?href>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        private val SIZE_REGEX = Regex("""<(?:\w+:)?getcontentlength[^>]*>(\d+)</(?:\w+:)?getcontentlength>""", RegexOption.IGNORE_CASE)
        private val COLLECTION_REGEX = Regex("""<(?:\w+:)?collection\s*/?>""", RegexOption.IGNORE_CASE)

        internal fun parsePropfindResponse(xml: String, selfDirName: String): Map<String, WebDavRemoteEntry> {
            val map = LinkedHashMap<String, WebDavRemoteEntry>()
            val cleanSelf = selfDirName.trim('/')
            RESPONSE_BLOCK_REGEX.findAll(xml).forEach { match ->
                val block = match.groupValues[1]
                val rawHref = HREF_REGEX.find(block)?.groupValues?.getOrNull(1)?.trim() ?: return@forEach
                val decoded = runCatching { URLDecoder.decode(rawHref, "UTF-8") }.getOrDefault(rawHref)
                val trimmed = decoded.trimEnd('/')
                val name = trimmed.substringAfterLast('/')
                if (name.isBlank() || name == cleanSelf) return@forEach
                val isDir = COLLECTION_REGEX.containsMatchIn(block) || rawHref.endsWith("/")
                val size = SIZE_REGEX.find(block)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
                map[name] = WebDavRemoteEntry(name = name, sizeBytes = size, isDirectory = isDir)
            }
            return map
        }
    }
}
