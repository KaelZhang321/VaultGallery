package com.vaultgallery.app.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class SentencePieceTokenizerTest {

    @Test
    fun `viterbi tokenizer encodes multilingual Chinese and English queries with EOS and PAD`() {
        val tok = SentencePieceTokenizer.fromPieces(
            listOf(
                "<pad>" to 0f,
                "<eos>" to 0f,
                "<bos>" to 0f,
                "<unk>" to 0f,
                "\u2581" to -2.0f,
                "\u2581海边" to -1.2f,
                "日落" to -1.1f,
                "\u2581beach" to -1.0f,
                "\u2581sun" to -1.5f,
                "set" to -1.4f,
            )
        )

        val zhIds = tok.encode("海边日落", maxLength = 8)
        assertEquals(8, zhIds.size)
        assertEquals(5L, zhIds[0]) // ▁海边
        assertEquals(6L, zhIds[1]) // 日落
        assertEquals(SentencePieceTokenizer.EOS_ID.toLong(), zhIds[2])
        assertEquals(SentencePieceTokenizer.PAD_ID.toLong(), zhIds[3])

        val enIds = tok.encode("Beach Sunset", maxLength = 8)
        assertEquals(7L, enIds[0]) // ▁beach
        assertEquals(8L, enIds[1]) // ▁sun
        assertEquals(9L, enIds[2]) // set
        assertEquals(SentencePieceTokenizer.EOS_ID.toLong(), enIds[3])
    }

    @Test
    fun `binary protobuf SentencePiece model file parses accurately`() {
        val out = ByteArrayOutputStream()
        fun writePiece(piece: String, score: Float) {
            val inner = ByteArrayOutputStream()
            val pBytes = piece.toByteArray(Charsets.UTF_8)
            // Field 1 (string piece), wire type 2 => tag 0x0A
            inner.write(0x0A)
            inner.write(pBytes.size)
            inner.write(pBytes)
            // Field 2 (float score), wire type 5 => tag 0x15
            inner.write(0x15)
            inner.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putFloat(score).array())
            val payload = inner.toByteArray()
            // Outer field 1 (repeated SentencePiece), wire type 2 => tag 0x0A
            out.write(0x0A)
            out.write(payload.size)
            out.write(payload)
        }

        writePiece("<pad>", 0f)
        writePiece("<eos>", 0f)
        writePiece("<bos>", 0f)
        writePiece("<unk>", 0f)
        writePiece("\u2581cat", -1.5f)
        writePiece("\u2581猫", -1.3f)

        val tmp = File.createTempFile("sp_test", ".model")
        try {
            tmp.writeBytes(out.toByteArray())
            val tok = SentencePieceTokenizer.loadFromModelFile(tmp)
            assertEquals(6, tok.vocabSize)
            val ids = tok.encode("cat 猫", maxLength = 6)
            assertEquals(4L, ids[0])
            assertEquals(5L, ids[1])
            assertEquals(1L, ids[2])
            assertTrue(ids[3] == 0L)
        } finally {
            tmp.delete()
        }
    }
}
