package com.vaultgallery.app.media

import java.io.File
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Disk-backed LRU cache that stores ONLY raw encrypted VLT1 headers and encrypted chunks
 * fetched from Google Drive `appDataFolder` via HTTP Range requests.
 * Plaintext media bytes are NEVER written to this cache.
 */
class EncryptedChunkCache(
    private val cacheRootDir: File,
    @Volatile var maxCacheBytes: Long = DEFAULT_MAX_CACHE_BYTES,
) {
    private val lock = ReentrantLock()

    init {
        cacheRootDir.mkdirs()
        val noMedia = File(cacheRootDir, ".nomedia")
        if (!noMedia.exists()) {
            runCatching { noMedia.createNewFile() }
        }
    }

    private fun mediaDir(mediaId: String): File = File(cacheRootDir, mediaId).apply { mkdirs() }
    private fun headerFile(mediaId: String): File = File(mediaDir(mediaId), "header.bin")
    private fun chunkFile(mediaId: String, chunkIndex: Long): File = File(mediaDir(mediaId), "c_$chunkIndex.enc")

    fun getHeader(mediaId: String): ByteArray? = lock.withLock {
        val file = headerFile(mediaId)
        if (!file.exists()) return null
        file.setLastModified(System.currentTimeMillis())
        runCatching { file.readBytes() }.getOrNull()
    }

    fun putHeader(mediaId: String, headerBytes: ByteArray) = lock.withLock {
        val dest = headerFile(mediaId)
        writeAtomically(dest, headerBytes)
    }

    fun getChunk(mediaId: String, chunkIndex: Long): ByteArray? = lock.withLock {
        val file = chunkFile(mediaId, chunkIndex)
        if (!file.exists()) return null
        file.setLastModified(System.currentTimeMillis())
        runCatching { file.readBytes() }.getOrNull()
    }

    fun putChunk(mediaId: String, chunkIndex: Long, encryptedChunkBytes: ByteArray) = lock.withLock {
        val dest = chunkFile(mediaId, chunkIndex)
        writeAtomically(dest, encryptedChunkBytes)
        evictIfNeededLocked()
    }

    fun removeMedia(mediaId: String) = lock.withLock {
        File(cacheRootDir, mediaId).deleteRecursively()
    }

    fun getTotalSizeBytes(): Long = lock.withLock {
        listAllCachedFilesLocked().sumOf { it.length() }
    }

    fun clearAll() = lock.withLock {
        cacheRootDir.listFiles()?.forEach { child ->
            if (child.name != ".nomedia") {
                child.deleteRecursively()
            }
        }
    }

    private fun writeAtomically(dest: File, bytes: ByteArray) {
        dest.parentFile?.mkdirs()
        val tmp = File(dest.parentFile, "${dest.name}.tmp")
        tmp.writeBytes(bytes)
        if (dest.exists()) dest.delete()
        tmp.renameTo(dest)
    }

    private fun listAllCachedFilesLocked(): List<File> {
        if (!cacheRootDir.exists()) return emptyList()
        return cacheRootDir.walkTopDown()
            .filter { it.isFile && it.name != ".nomedia" && !it.name.endsWith(".tmp") }
            .toList()
    }

    private fun evictIfNeededLocked() {
        val budget = maxCacheBytes
        if (budget <= 0L) return
        val files = listAllCachedFilesLocked()
        var total = files.sumOf { it.length() }
        if (total <= budget) return

        // Evict least recently used chunk files first (preserve headers when possible)
        val sorted = files.sortedWith(
            compareBy<File> { it.name == "header.bin" }.thenBy { it.lastModified() }
        )
        for (file in sorted) {
            if (total <= budget) break
            val len = file.length()
            if (file.delete()) {
                total -= len
            }
        }
        // Clean up empty media folders
        cacheRootDir.listFiles()?.forEach { dir ->
            if (dir.isDirectory && dir.listFiles().isNullOrEmpty()) {
                dir.delete()
            }
        }
    }

    companion object {
        const val DEFAULT_MAX_CACHE_BYTES = 1024L * 1024L * 1024L // 1 GiB
    }
}
