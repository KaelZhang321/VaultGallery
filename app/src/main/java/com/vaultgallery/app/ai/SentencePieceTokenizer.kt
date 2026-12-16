package com.vaultgallery.app.ai

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min

/**
 * Pure-Kotlin zero-dependency SentencePiece `.model` (Protobuf) loader and Viterbi Unigram tokenizer.
 * Designed specifically for Google's multilingual Gemma / SigLIP 2 tokenizer (`vocab_size = 256,000`,
 * `pad = 0`, `eos = 1`, `bos = 2`, `unk = 3`, `add_bos = false`, `add_eos = true`, `max_length = 64`).
 */
class SentencePieceTokenizer private constructor(
    private val pieceToId: HashMap<String, Int>,
    private val scores: FloatArray,
    private val maxPieceLen: Int,
) {
    val vocabSize: Int get() = scores.size

    /**
     * Tokenizes arbitrary multilingual (Chinese / English / etc.) text into fixed-length
     * SigLIP 2 `input_ids` (`LongArray(maxLength)`), padded with PAD (0) and terminated with EOS (1).
     */
    fun encode(text: String, maxLength: Int = DEFAULT_MAX_LENGTH): LongArray {
        val normalized = normalizeForSiglip2(text)
        val ids = ArrayList<Int>(maxLength)

        if (normalized.isNotEmpty()) {
            val segmented = viterbiSegment(normalized)
            for (id in segmented) {
                if (ids.size >= maxLength - 1) break
                ids.add(id)
            }
        }
        // SigLIP 2 tokenizer_config: add_bos_token=false, add_eos_token=true
        if (ids.size < maxLength) {
            ids.add(EOS_ID)
        }
        return LongArray(maxLength) { idx ->
            if (idx < ids.size) ids[idx].toLong() else PAD_ID.toLong()
        }
    }

    private fun normalizeForSiglip2(raw: String): String {
        val collapsed = raw.trim().lowercase().replace(WHITESPACE_REGEX, " ")
        if (collapsed.isEmpty()) return ""
        return SPIECE_UNDERLINE + collapsed.replace(' ', SPIECE_UNDERLINE)
    }

    /**
     * Optimal Viterbi dynamic programming segmentation over SentencePiece log-probabilities,
     * with UTF-8 byte-token (`<0xXX>`) fallback for unseen characters.
     */
    private fun viterbiSegment(input: String): List<Int> {
        val n = input.length
        val bestScore = FloatArray(n + 1) { Float.NEGATIVE_INFINITY }
        val bestPrev = IntArray(n + 1) { -1 }
        val bestToken = IntArray(n + 1) { UNK_ID }
        bestScore[0] = 0f

        for (i in 0 until n) {
            val base = bestScore[i]
            if (base == Float.NEGATIVE_INFINITY) continue

            val limit = min(n, i + maxPieceLen)
            var matchedAny = false
            for (end in (i + 1)..limit) {
                val sub = input.substring(i, end)
                val id = pieceToId[sub]
                if (id != null) {
                    matchedAny = true
                    val candidate = base + scores[id]
                    if (candidate > bestScore[end]) {
                        bestScore[end] = candidate
                        bestPrev[end] = i
                        bestToken[end] = id
                    }
                }
            }
            if (!matchedAny) {
                val candidate = base - 25f
                if (candidate > bestScore[i + 1]) {
                    bestScore[i + 1] = candidate
                    bestPrev[i + 1] = i
                    bestToken[i + 1] = UNK_ID
                }
            }
        }

        // Backtrack tokens
        val reversed = ArrayList<Int>()
        var cursor = n
        while (cursor > 0) {
            val prev = bestPrev[cursor]
            if (prev < 0) break
            val tok = bestToken[cursor]
            if (tok == UNK_ID) {
                // Attempt Gemma/SentencePiece UTF-8 byte fallback (<0xE6><0xB5>...)
                val unknownSlice = input.substring(prev, cursor).toByteArray(Charsets.UTF_8)
                var allBytesMapped = true
                val byteIds = ArrayList<Int>(unknownSlice.size)
                for (b in unknownSlice) {
                    val hex = String.format("<0x%02X>", b.toInt() and 0xFF)
                    val bid = pieceToId[hex]
                    if (bid != null) {
                        byteIds.add(bid)
                    } else {
                        allBytesMapped = false
                        break
                    }
                }
                if (allBytesMapped && byteIds.isNotEmpty()) {
                    for (k in byteIds.lastIndex downTo 0) reversed.add(byteIds[k])
                } else {
                    reversed.add(UNK_ID)
                }
            } else {
                reversed.add(tok)
            }
            cursor = prev
        }
        reversed.reverse()
        return reversed
    }

    companion object {
        const val PAD_ID = 0
        const val EOS_ID = 1
        const val BOS_ID = 2
        const val UNK_ID = 3
        const val DEFAULT_MAX_LENGTH = 64
        private const val SPIECE_UNDERLINE = '\u2581'
        private val WHITESPACE_REGEX = Regex("\\s+")

        /**
         * Builds a tokenizer directly from an in-memory piece list (used for unit testing).
         */
        fun fromPieces(pieces: List<Pair<String, Float>>): SentencePieceTokenizer {
            val map = HashMap<String, Int>(pieces.size * 2)
            val scores = FloatArray(pieces.size)
            var maxLen = 1
            pieces.forEachIndexed { idx, (piece, score) ->
                map[piece] = idx
                scores[idx] = score
                if (piece.length > maxLen) maxLen = piece.length
            }
            return SentencePieceTokenizer(map, scores, maxLen.coerceAtMost(32))
        }

        /**
         * Loads a standard SentencePiece `.model` binary protobuf file (field 1 = repeated SentencePiece).
         */
        fun loadFromModelFile(file: File): SentencePieceTokenizer {
            val bytes = file.readBytes()
            val map = HashMap<String, Int>(300_000)
            val scoreList = ArrayList<Float>(260_000)
            var maxLen = 1
            var pos = 0
            val len = bytes.size

            while (pos < len) {
                val (tag, nextPos) = readVarint(bytes, pos)
                pos = nextPos
                val fieldNumber = (tag ushr 3).toInt()
                val wireType = (tag and 0x7L).toInt()

                when (wireType) {
                    2 -> { // Length-delimited
                        val (sizeLong, afterLen) = readVarint(bytes, pos)
                        val size = sizeLong.toInt()
                        pos = afterLen
                        if (fieldNumber == 1 && pos + size <= len) {
                            val (piece, score) = parseSentencePieceEntry(bytes, pos, pos + size)
                            val id = scoreList.size
                            map[piece] = id
                            scoreList.add(score)
                            if (piece.length in 1..32 && piece.length > maxLen) {
                                maxLen = piece.length
                            }
                        }
                        pos += size
                    }
                    0 -> { // Varint
                        pos = readVarint(bytes, pos).second
                    }
                    1 -> pos += 8 // 64-bit
                    5 -> pos += 4 // 32-bit
                    else -> break
                }
            }

            val scores = FloatArray(scoreList.size) { scoreList[it] }
            return SentencePieceTokenizer(map, scores, maxLen)
        }

        private fun parseSentencePieceEntry(bytes: ByteArray, start: Int, end: Int): Pair<String, Float> {
            var pos = start
            var piece = ""
            var score = 0f
            while (pos < end) {
                val (tag, nextPos) = readVarint(bytes, pos)
                pos = nextPos
                val fieldNum = (tag ushr 3).toInt()
                val wireType = (tag and 0x7L).toInt()
                when (wireType) {
                    2 -> {
                        val (sizeLong, afterLen) = readVarint(bytes, pos)
                        val size = sizeLong.toInt()
                        pos = afterLen
                        if (fieldNum == 1 && pos + size <= end) {
                            piece = String(bytes, pos, size, Charsets.UTF_8)
                        }
                        pos += size
                    }
                    5 -> {
                        if (fieldNum == 2 && pos + 4 <= end) {
                            score = ByteBuffer.wrap(bytes, pos, 4).order(ByteOrder.LITTLE_ENDIAN).float
                        }
                        pos += 4
                    }
                    0 -> pos = readVarint(bytes, pos).second
                    1 -> pos += 8
                    else -> break
                }
            }
            return piece to score
        }

        private fun readVarint(bytes: ByteArray, start: Int): Pair<Long, Int> {
            var result = 0L
            var shift = 0
            var pos = start
            while (pos < bytes.size && shift < 64) {
                val b = bytes[pos++].toLong() and 0xFFL
                result = result or ((b and 0x7FL) shl shift)
                if ((b and 0x80L) == 0L) break
                shift += 7
            }
            return result to pos
        }
    }
}
