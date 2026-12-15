package com.vaultgallery.app.cloud

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

@Serializable
data class DriveFileItem(
    val id: String,
    val name: String = "",
    val size: String? = null,
    val modifiedTime: String? = null,
)

@Serializable
private data class DriveFileListResponse(
    val files: List<DriveFileItem> = emptyList(),
    val nextPageToken: String? = null,
)

@Serializable
private data class DriveCreateMetadata(
    val name: String,
    val parents: List<String> = listOf("appDataFolder"),
)

class DriveHttpException(val code: Int, message: String) : IOException(message)

/**
 * Lightweight Google Drive v3 REST API client restricted strictly to `appDataFolder`.
 * Uses OkHttp directly to avoid heavy legacy Google Java API client dependency conflicts
 * and supports chunked resumable uploads and HTTP Range partial downloads for encrypted videos.
 */
class GoogleDriveClient {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    suspend fun listFiles(
        accessToken: String,
        nameEquals: String? = null,
    ): List<DriveFileItem> = withContext(Dispatchers.IO) {
        val result = mutableListOf<DriveFileItem>()
        var pageToken: String? = null

        do {
            val urlBuilder = FILES_BASE_URL.toHttpUrl().newBuilder()
                .addQueryParameter("spaces", "appDataFolder")
                .addQueryParameter("fields", "nextPageToken,files(id,name,size,modifiedTime)")
                .addQueryParameter("pageSize", "100")

            if (!nameEquals.isNullOrBlank()) {
                val escaped = nameEquals.replace("'", "\\'")
                urlBuilder.addQueryParameter("q", "name = '$escaped' and trashed = false")
            } else {
                urlBuilder.addQueryParameter("q", "trashed = false")
            }
            if (!pageToken.isNullOrBlank()) {
                urlBuilder.addQueryParameter("pageToken", pageToken)
            }

            val request = Request.Builder()
                .url(urlBuilder.build())
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("Drive listFiles failed (${response.code}): $body")
                }
                val parsed = json.decodeFromString<DriveFileListResponse>(body)
                result.addAll(parsed.files)
                pageToken = parsed.nextPageToken
            }
        } while (!pageToken.isNullOrBlank())

        result
    }

    suspend fun findFileByName(accessToken: String, name: String): DriveFileItem? {
        return listFiles(accessToken, nameEquals = name).firstOrNull()
    }

    suspend fun uploadSimpleFile(
        accessToken: String,
        name: String,
        content: ByteArray,
        mimeType: String = "application/octet-stream",
        existingFileId: String? = null,
    ): DriveFileItem = withContext(Dispatchers.IO) {
        val request = if (existingFileId != null) {
            val url = "$UPLOAD_BASE_URL/$existingFileId".toHttpUrl().newBuilder()
                .addQueryParameter("uploadType", "media")
                .addQueryParameter("fields", "id,name,size,modifiedTime")
                .build()
            Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .patch(content.toRequestBody(mimeType.toMediaType()))
                .build()
        } else {
            val url = UPLOAD_BASE_URL.toHttpUrl().newBuilder()
                .addQueryParameter("uploadType", "multipart")
                .addQueryParameter("fields", "id,name,size,modifiedTime")
                .build()
            val metadataJson = json.encodeToString(DriveCreateMetadata(name = name))
            val multipart = MultipartBody.Builder()
                .setType("multipart/related".toMediaType())
                .addPart(metadataJson.toRequestBody(JSON_MEDIA_TYPE))
                .addPart(content.toRequestBody(mimeType.toMediaType()))
                .build()
            Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .post(multipart)
                .build()
        }

        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("Drive uploadSimpleFile failed (${response.code}): $body")
            }
            json.decodeFromString<DriveFileItem>(body)
        }
    }

    /**
     * Uploads a potentially large encrypted file using Google Drive v3 Resumable Upload in 2 MiB chunks.
     */
    suspend fun uploadResumableFile(
        accessToken: String,
        name: String,
        file: File,
        mimeType: String = "application/octet-stream",
        existingFileId: String? = null,
        onProgress: (uploadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ): DriveFileItem = withContext(Dispatchers.IO) {
        val totalBytes = file.length()
        if (totalBytes <= SIMPLE_UPLOAD_THRESHOLD) {
            val bytes = file.readBytes()
            val uploaded = uploadSimpleFile(accessToken, name, bytes, mimeType, existingFileId)
            onProgress(totalBytes, totalBytes)
            return@withContext uploaded
        }

        // Step 1: Initiate resumable upload session
        val initUrl = if (existingFileId != null) {
            "$UPLOAD_BASE_URL/$existingFileId".toHttpUrl().newBuilder()
                .addQueryParameter("uploadType", "resumable")
                .addQueryParameter("fields", "id,name,size,modifiedTime")
                .build()
        } else {
            UPLOAD_BASE_URL.toHttpUrl().newBuilder()
                .addQueryParameter("uploadType", "resumable")
                .addQueryParameter("fields", "id,name,size,modifiedTime")
                .build()
        }

        val metadataJson = json.encodeToString(DriveCreateMetadata(name = name))
        val initRequestBuilder = Request.Builder()
            .url(initUrl)
            .header("Authorization", "Bearer $accessToken")
            .header("X-Upload-Content-Type", mimeType)
            .header("X-Upload-Content-Length", totalBytes.toString())

        val initRequest = if (existingFileId != null) {
            initRequestBuilder.patch("{}".toRequestBody(JSON_MEDIA_TYPE)).build()
        } else {
            initRequestBuilder.post(metadataJson.toRequestBody(JSON_MEDIA_TYPE)).build()
        }

        val sessionUri = httpClient.newCall(initRequest).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("Drive resumable init failed (${response.code}): $body")
            }
            response.header("Location")
                ?: throw IOException("Drive resumable init did not return Location header")
        }

        // Step 2: Upload 2 MiB chunks
        val chunkBuffer = ByteArray(RESUMABLE_CHUNK_SIZE)
        var offset = 0L

        FileInputStream(file).use { fis ->
            while (offset < totalBytes) {
                val read = readFullChunk(fis, chunkBuffer)
                if (read <= 0) break

                val end = offset + read - 1
                val chunkRequest = Request.Builder()
                    .url(sessionUri)
                    .header("Content-Range", "bytes $offset-$end/$totalBytes")
                    .put(chunkBuffer.toRequestBody(mimeType.toMediaType(), 0, read))
                    .build()

                httpClient.newCall(chunkRequest).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    when (response.code) {
                        308 -> {
                            offset += read
                            onProgress(offset, totalBytes)
                        }
                        in 200..299 -> {
                            offset += read
                            onProgress(totalBytes, totalBytes)
                            return@withContext json.decodeFromString<DriveFileItem>(body)
                        }
                        else -> {
                            throw IOException("Drive resumable chunk failed (${response.code}): $body")
                        }
                    }
                }
            }
        }

        throw IOException("Resumable upload ended unexpectedly before completion")
    }

    suspend fun downloadToBytes(accessToken: String, fileId: String): ByteArray =
        withContext(Dispatchers.IO) {
            val url = "$FILES_BASE_URL/$fileId".toHttpUrl().newBuilder()
                .addQueryParameter("alt", "media")
                .build()
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val err = response.body?.string().orEmpty()
                    throw DriveHttpException(response.code, "Drive download failed (${response.code}): $err")
                }
                response.body?.bytes() ?: throw IOException("Empty Drive response body")
            }
        }

    /**
     * Synchronous HTTP Range download used by [com.vaultgallery.app.media.VaultRemoteRangeDataSource]
     * on ExoPlayer's background loader thread to stream encrypted VLT1 chunks on demand.
     */
    fun downloadRangeBlocking(
        accessToken: String,
        fileId: String,
        startByte: Long,
        endByteInclusive: Long,
    ): ByteArray {
        require(startByte >= 0 && endByteInclusive >= startByte) {
            "Invalid range: $startByte..$endByteInclusive"
        }
        val url = "$FILES_BASE_URL/$fileId".toHttpUrl().newBuilder()
            .addQueryParameter("alt", "media")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .header("Range", "bytes=$startByte-$endByteInclusive")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (response.code != 206 && response.code != 200) {
                val err = response.body?.string().orEmpty()
                throw DriveHttpException(response.code, "Drive range download failed (${response.code}): $err")
            }
            return response.body?.bytes() ?: throw IOException("Empty Drive range response")
        }
    }

    suspend fun downloadToFile(
        accessToken: String,
        fileId: String,
        destFile: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ) = withContext(Dispatchers.IO) {
        val url = "$FILES_BASE_URL/$fileId".toHttpUrl().newBuilder()
            .addQueryParameter("alt", "media")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        val tmpFile = File(destFile.parentFile, "${destFile.name}.dl")
        tmpFile.parentFile?.mkdirs()

        try {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val err = response.body?.string().orEmpty()
                    throw IOException("Drive file download failed (${response.code}): $err")
                }
                val body = response.body ?: throw IOException("Empty Drive response body")
                val totalBytes = body.contentLength()
                var downloaded = 0L

                body.byteStream().use { input ->
                    FileOutputStream(tmpFile).use { fos ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            fos.write(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, totalBytes)
                        }
                        fos.fd.sync()
                    }
                }
            }

            if (destFile.exists() && !destFile.delete()) {
                throw IOException("Failed to overwrite ${destFile.absolutePath}")
            }
            if (!tmpFile.renameTo(destFile)) {
                throw IOException("Failed to finalize download to ${destFile.absolutePath}")
            }
        } catch (t: Throwable) {
            tmpFile.delete()
            throw t
        }
    }

    suspend fun deleteFile(accessToken: String, fileId: String) = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$FILES_BASE_URL/$fileId")
            .header("Authorization", "Bearer $accessToken")
            .delete()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful && response.code != 404) {
                val err = response.body?.string().orEmpty()
                throw IOException("Drive deleteFile failed (${response.code}): $err")
            }
        }
    }

    private fun readFullChunk(input: FileInputStream, buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val read = input.read(buffer, total, buffer.size - total)
            if (read == -1) break
            total += read
        }
        return total
    }

    companion object {
        private const val FILES_BASE_URL = "https://www.googleapis.com/drive/v3/files"
        private const val UPLOAD_BASE_URL = "https://www.googleapis.com/upload/drive/v3/files"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private const val SIMPLE_UPLOAD_THRESHOLD = 1024 * 1024L // 1 MiB
        private const val RESUMABLE_CHUNK_SIZE = 2 * 1024 * 1024 // 2 MiB (multiple of 256 KiB)
    }
}
