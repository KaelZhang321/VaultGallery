package com.vaultgallery.app.ai

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.FloatBuffer
import java.nio.LongBuffer
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.math.sqrt

data class ModelArtifactSpec(
    val remotePath: String,
    val localFileName: String,
    val expectedSizeBytes: Long,
    val expectedSha256: String,
    val displayLabel: String,
)

/**
 * Real on-device ONNX Runtime neural inference backend for Google SigLIP 2 Multilingual
 * (`onnx-community/siglip2-base-patch16-224-ONNX`, Apache-2.0, 100+ languages including Chinese & English).
 *
 * - Never bundled in the APK (on-demand download with resumable HTTP Range + SHA-256 verification).
 * - Strictly offline once downloaded: zero bytes ever leave the device during inference.
 */
class Siglip2NeuralBackend(
    context: Context,
) {
    private val modelDir = File(context.filesDir, "ai_models/siglip2_v1")
    private val sessionMutex = Mutex()

    private var ortEnv: OrtEnvironment? = null
    private var visionSession: OrtSession? = null
    private var textSession: OrtSession? = null
    private var tokenizer: SentencePieceTokenizer? = null

    private val textEmbeddingCache = LinkedHashMap<String, FloatArray>(128, 0.75f, true)

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    @Volatile
    private var cancelRequested = false

    private val _packState = MutableStateFlow(inspectLocalState())
    val packState: StateFlow<AiModelPackState> = _packState.asStateFlow()

    val isReady: Boolean
        get() = _packState.value.status == AiModelPackStatus.READY

    fun inspectLocalState(): AiModelPackState {
        val readyMarker = File(modelDir, READY_MARKER)
        val allExist = ARTIFACTS.all { File(modelDir, it.localFileName).let { f -> f.isFile && f.length() > 1_000_000L } }
        return if (readyMarker.exists() && allExist) {
            val bytes = ARTIFACTS.sumOf { File(modelDir, it.localFileName).length() }
            AiModelPackState(
                status = AiModelPackStatus.READY,
                progress = 1f,
                downloadedBytes = bytes,
                totalBytes = TOTAL_PACK_BYTES,
                versionLabel = "SigLIP 2 多语言深度视觉模型已就绪（768维 · 中英离线）",
            )
        } else {
            val partial = ARTIFACTS.sumOf { spec ->
                val f = File(modelDir, spec.localFileName)
                val p = File(modelDir, "${spec.localFileName}.part")
                when {
                    f.isFile -> f.length()
                    p.isFile -> p.length()
                    else -> 0L
                }
            }
            AiModelPackState(
                status = AiModelPackStatus.NOT_INSTALLED,
                progress = (partial.toFloat() / TOTAL_PACK_BYTES.toFloat()).coerceIn(0f, 0.99f),
                downloadedBytes = partial,
                totalBytes = TOTAL_PACK_BYTES,
                versionLabel = "内置离线视觉引擎已就绪（可选下载 SigLIP 2 深度语义包 ~365 MB）",
            )
        }
    }

    fun cancelDownload() {
        cancelRequested = true
    }

    /**
     * Resumable, SHA-256 verified on-demand download of the 3 SigLIP 2 INT8 ONNX model artifacts.
     */
    suspend fun downloadModelPack(mirrorKey: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (_packState.value.status == AiModelPackStatus.DOWNLOADING) {
            return@withContext Result.failure(IllegalStateException("模型正在下载中"))
        }
        cancelRequested = false
        modelDir.mkdirs()

        val baseHost = if (mirrorKey == "HUGGINGFACE") {
            "https://huggingface.co/$REPO_ID/resolve/main"
        } else {
            "https://hf-mirror.com/$REPO_ID/resolve/main"
        }

        try {
            var completedBeforeCurrent = 0L
            for (artifact in ARTIFACTS) {
                if (cancelRequested) throw CancellationException("用户已取消下载")
                val finalFile = File(modelDir, artifact.localFileName)
                if (finalFile.isFile && verifySha256(finalFile, artifact.expectedSha256)) {
                    completedBeforeCurrent += finalFile.length()
                    continue
                }
                finalFile.delete()
                val partFile = File(modelDir, "${artifact.localFileName}.part")
                val existingBytes = if (partFile.isFile) partFile.length() else 0L
                val url = "$baseHost/${artifact.remotePath}?download=true"

                val reqBuilder = Request.Builder()
                    .url(url)
                    .header("User-Agent", "VaultGallery-Android/3.0")
                if (existingBytes > 0L) {
                    reqBuilder.header("Range", "bytes=$existingBytes-")
                }

                httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful && resp.code != 206) {
                        throw IllegalStateException("下载 ${artifact.displayLabel} 失败 (HTTP ${resp.code})")
                    }
                    val contentType = resp.header("Content-Type").orEmpty().lowercase()
                    if (contentType.startsWith("text/html")) {
                        throw IllegalStateException("镜像源返回了网页而非模型文件，请切换镜像源后重试")
                    }
                    val append = resp.code == 206 && existingBytes > 0L
                    var writtenForFile = if (append) existingBytes else 0L
                    val body = resp.body ?: throw IllegalStateException("服务器返回空响应体")

                    FileOutputStream(partFile, append).use { fos ->
                        body.byteStream().use { input ->
                            val buf = ByteArray(128 * 1024)
                            var lastEmitMs = 0L
                            while (true) {
                                if (cancelRequested) throw CancellationException("用户已取消下载")
                                val read = input.read(buf)
                                if (read == -1) break
                                fos.write(buf, 0, read)
                                writtenForFile += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmitMs >= 180L) {
                                    lastEmitMs = now
                                    val agg = completedBeforeCurrent + writtenForFile
                                    _packState.value = AiModelPackState(
                                        status = AiModelPackStatus.DOWNLOADING,
                                        progress = (agg.toFloat() / TOTAL_PACK_BYTES.toFloat()).coerceIn(0f, 0.99f),
                                        downloadedBytes = agg,
                                        totalBytes = TOTAL_PACK_BYTES,
                                        versionLabel = "正在下载 ${artifact.displayLabel}...",
                                    )
                                }
                            }
                        }
                    }
                }

                _packState.value = _packState.value.copy(
                    versionLabel = "正在校验 ${artifact.displayLabel} SHA-256...",
                )
                val actualSha = computeSha256(partFile)
                if (!actualSha.equals(artifact.expectedSha256, ignoreCase = true)) {
                    Log.w(
                        TAG,
                        "SHA-256 mismatch for ${artifact.localFileName}: size=${partFile.length()}, expected=${artifact.expectedSha256}, actual=$actualSha",
                    )
                    partFile.delete()
                    throw IllegalStateException("${artifact.displayLabel} SHA-256 校验失败，请重试或切换镜像源")
                }
                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }
                completedBeforeCurrent += finalFile.length()
            }

            File(modelDir, READY_MARKER).writeText("siglip2-base-patch16-224-int8-v1")
            _packState.value = inspectLocalState()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            _packState.value = inspectLocalState()
            Result.failure(ce)
        } catch (e: Exception) {
            _packState.value = inspectLocalState().copy(
                status = AiModelPackStatus.ERROR,
                errorMessage = e.localizedMessage ?: "模型下载失败",
            )
            Result.failure(e)
        }
    }

    suspend fun removeModelPack() = withContext(Dispatchers.IO) {
        releaseSessions()
        modelDir.deleteRecursively()
        textEmbeddingCache.clear()
        _packState.value = inspectLocalState()
    }

    suspend fun releaseSessions() = sessionMutex.withLock {
        runCatching { visionSession?.close() }
        runCatching { textSession?.close() }
        visionSession = null
        textSession = null
        tokenizer = null
    }

    /**
     * Encodes an Android Bitmap into a 768-dim L2-normalized SigLIP 2 image embedding strictly offline.
     */
    suspend fun encodeImage(bitmap: Bitmap): FloatArray? = withContext(Dispatchers.IO) {
        if (!isReady) return@withContext null
        sessionMutex.withLock {
            runCatching {
                val env = getOrCreateEnv()
                val session = getOrCreateVisionSession(env) ?: return@runCatching null

                val resized = if (bitmap.width != IMAGE_SIZE || bitmap.height != IMAGE_SIZE) {
                    Bitmap.createScaledBitmap(bitmap, IMAGE_SIZE, IMAGE_SIZE, true)
                } else {
                    bitmap
                }
                val floatData = try {
                    bitmapToSiglipNchw(resized)
                } finally {
                    if (resized !== bitmap) resized.recycle()
                }

                val shape = longArrayOf(1L, 3L, IMAGE_SIZE.toLong(), IMAGE_SIZE.toLong())
                val inputName = session.inputNames.firstOrNull { "pixel" in it.lowercase() }
                    ?: session.inputNames.first()
                OnnxTensor.createTensor(env, FloatBuffer.wrap(floatData), shape).use { tensor ->
                    session.run(mapOf(inputName to tensor)).use { results ->
                        extractEmbeddingFromResult(results)
                    }
                }
            }.getOrNull()
        }
    }

    /**
     * Encodes any multilingual text query (Chinese / English / etc.) into a 768-dim L2-normalized
     * SigLIP 2 text embedding strictly offline. Results are cached in an LRU map for instant search.
     */
    suspend fun encodeText(rawQuery: String): FloatArray? = withContext(Dispatchers.IO) {
        if (!isReady) return@withContext null
        val key = rawQuery.trim().lowercase()
        if (key.isEmpty()) return@withContext null
        synchronized(textEmbeddingCache) {
            textEmbeddingCache[key]?.let { return@withContext it }
        }

        sessionMutex.withLock {
            runCatching {
                val env = getOrCreateEnv()
                val tok = getOrCreateTokenizer() ?: return@runCatching null
                val session = getOrCreateTextSession(env) ?: return@runCatching null

                val ids = tok.encode(key, SentencePieceTokenizer.DEFAULT_MAX_LENGTH)
                val shape = longArrayOf(1L, ids.size.toLong())
                val inputs = HashMap<String, OnnxTensor>()
                try {
                    val idName = session.inputNames.firstOrNull { "input_ids" in it.lowercase() }
                        ?: session.inputNames.first()
                    inputs[idName] = OnnxTensor.createTensor(env, LongBuffer.wrap(ids), shape)

                    // Provide attention_mask only if the exported ONNX graph requires it
                    val maskName = session.inputNames.firstOrNull { "mask" in it.lowercase() }
                    if (maskName != null) {
                        val mask = LongArray(ids.size) { i -> if (ids[i] != 0L) 1L else 0L }
                        inputs[maskName] = OnnxTensor.createTensor(env, LongBuffer.wrap(mask), shape)
                    }

                    session.run(inputs).use { results ->
                        val emb = extractEmbeddingFromResult(results)
                        if (emb != null) {
                            synchronized(textEmbeddingCache) {
                                if (textEmbeddingCache.size > 120) {
                                    textEmbeddingCache.entries.iterator().let { if (it.hasNext()) { it.next(); it.remove() } }
                                }
                                textEmbeddingCache[key] = emb
                            }
                        }
                        emb
                    }
                } finally {
                    inputs.values.forEach { runCatching { it.close() } }
                }
            }.getOrNull()
        }
    }

    private fun getOrCreateEnv(): OrtEnvironment {
        return ortEnv ?: OrtEnvironment.getEnvironment().also { ortEnv = it }
    }

    private fun getOrCreateVisionSession(env: OrtEnvironment): OrtSession? {
        visionSession?.let { return it }
        val file = File(modelDir, ARTIFACT_VISION.localFileName)
        if (!file.isFile) return null
        val opts = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(4)
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        }
        return env.createSession(file.absolutePath, opts).also { visionSession = it }
    }

    private fun getOrCreateTextSession(env: OrtEnvironment): OrtSession? {
        textSession?.let { return it }
        val file = File(modelDir, ARTIFACT_TEXT.localFileName)
        if (!file.isFile) return null
        val opts = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(4)
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        }
        return env.createSession(file.absolutePath, opts).also { textSession = it }
    }

    private fun getOrCreateTokenizer(): SentencePieceTokenizer? {
        tokenizer?.let { return it }
        val file = File(modelDir, ARTIFACT_TOKENIZER.localFileName)
        if (!file.isFile) return null
        return SentencePieceTokenizer.loadFromModelFile(file).also { tokenizer = it }
    }

    private fun extractEmbeddingFromResult(results: OrtSession.Result): FloatArray? {
        // Prefer pooler_output / image_embeds / text_embeds ([1, 768]) over sequence hidden states
        val preferredOrder = listOf("image_embeds", "text_embeds", "pooler_output")
        val targetValue = preferredOrder.firstNotNullOfOrNull { name ->
            results.get(name).orElse(null)
        } ?: results.lastOrNull()?.value ?: return null

        val rawObj = targetValue.value ?: return null
        val vec = when (rawObj) {
            is Array<*> -> {
                val first = rawObj.firstOrNull()
                when (first) {
                    is FloatArray -> first
                    is Array<*> -> (first.firstOrNull() as? FloatArray)
                    else -> null
                }
            }
            is FloatArray -> rawObj
            else -> null
        } ?: return null

        return l2Normalize(vec)
    }

    private fun bitmapToSiglipNchw(bitmap: Bitmap): FloatArray {
        val pixels = IntArray(IMAGE_SIZE * IMAGE_SIZE)
        bitmap.getPixels(pixels, 0, IMAGE_SIZE, 0, 0, IMAGE_SIZE, IMAGE_SIZE)
        val planeSize = IMAGE_SIZE * IMAGE_SIZE
        val out = FloatArray(3 * planeSize)
        val inv1275 = 1f / 127.5f
        for (i in 0 until planeSize) {
            val px = pixels[i]
            val r = (px shr 16) and 0xFF
            val g = (px shr 8) and 0xFF
            val b = px and 0xFF
            // SiglipImageProcessor: mean=0.5, std=0.5 => (c / 255 - 0.5) / 0.5 = c / 127.5 - 1.0
            out[i] = r * inv1275 - 1f
            out[planeSize + i] = g * inv1275 - 1f
            out[2 * planeSize + i] = b * inv1275 - 1f
        }
        return out
    }

    private fun l2Normalize(v: FloatArray): FloatArray {
        var sumSq = 0f
        for (x in v) sumSq += x * x
        val norm = sqrt(sumSq)
        if (norm <= 1e-6f) return v
        val inv = 1f / norm
        return FloatArray(v.size) { v[it] * inv }
    }

    private fun verifySha256(file: File, expectedHex: String): Boolean {
        val actual = computeSha256(file) ?: return false
        return actual.equals(expectedHex, ignoreCase = true)
    }

    private fun computeSha256(file: File): String? {
        if (!file.isFile) return null
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buf = ByteArray(256 * 1024)
            while (true) {
                val n = fis.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val TAG = "Siglip2NeuralBackend"
        const val IMAGE_SIZE = 224
        const val NEURAL_DIM = 768
        private const val READY_MARKER = ".siglip2_verified"
        private const val REPO_ID = "onnx-community/siglip2-base-patch16-224-ONNX"

        val ARTIFACT_VISION = ModelArtifactSpec(
            remotePath = "onnx/vision_model_int8.onnx",
            localFileName = "vision_model_int8.onnx",
            expectedSizeBytes = 94_553_333L,
            expectedSha256 = "0dd31785a2713f1113ef2272472165c69d580473dae38d7b47568ac587795e70",
            displayLabel = "视觉编码器 (90 MB)",
        )
        val ARTIFACT_TEXT = ModelArtifactSpec(
            remotePath = "onnx/text_model_int8.onnx",
            localFileName = "text_model_int8.onnx",
            expectedSizeBytes = 283_438_275L,
            expectedSha256 = "3a0603d3a00c05a80a6ded4743c16aaac7b1e62cdcc7e362e7ce418659b96400",
            displayLabel = "多语言文本编码器 (270 MB)",
        )
        val ARTIFACT_TOKENIZER = ModelArtifactSpec(
            remotePath = "tokenizer.model",
            localFileName = "tokenizer.model",
            expectedSizeBytes = 4_241_003L,
            expectedSha256 = "61a7b147390c64585d6c3543dd6fc636906c9af3865a5548f27f31aee1d4c8e2",
            displayLabel = "多语言词表 (4 MB)",
        )

        val ARTIFACTS = listOf(ARTIFACT_TOKENIZER, ARTIFACT_VISION, ARTIFACT_TEXT)
        val TOTAL_PACK_BYTES = ARTIFACTS.sumOf { it.expectedSizeBytes }
    }
}
