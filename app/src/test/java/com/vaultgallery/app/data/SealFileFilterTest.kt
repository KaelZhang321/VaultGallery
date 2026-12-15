package com.vaultgallery.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SealFileFilterTest {

    @Test
    fun acceptsCompletedMp4InStandardAndTmpFolders() {
        assertTrue(SealHiddenRepository.isValidSealMediaFile("demo_video.mp4", 5_000_000L, inTmpDir = false))
        assertTrue(SealHiddenRepository.isValidSealMediaFile(". - Creator Name [2106114680].mp4", 16_518_495L, inTmpDir = false))
        assertTrue(SealHiddenRepository.isValidSealMediaFile("douyin_clip.mp4", 420_000L, inTmpDir = true))
        assertTrue(SealHiddenRepository.isValidSealMediaFile("cover.jpg", 20_000L, inTmpDir = false))
    }

    @Test
    fun rejectsNomediaFragmentsAudioOnlyAndTinyTmpStubs() {
        assertFalse(SealHiddenRepository.isValidSealMediaFile(".nomedia", 0L, inTmpDir = true))
        assertFalse(SealHiddenRepository.isValidSealMediaFile("._appledouble.mp4", 500_000L, inTmpDir = false))
        assertFalse(SealHiddenRepository.isValidSealMediaFile(".mp4", 500_000L, inTmpDir = false))
        assertFalse(SealHiddenRepository.isValidSealMediaFile("video.mp4.part", 5_000_000L, inTmpDir = true))
        assertFalse(SealHiddenRepository.isValidSealMediaFile("video.mp4.ytdl", 4_000L, inTmpDir = true))
        assertFalse(SealHiddenRepository.isValidSealMediaFile("video.mp4.part-Frag12", 1_200_000L, inTmpDir = true))
        assertFalse(SealHiddenRepository.isValidSealMediaFile("clip-audio-140.mp4", 3_000_000L, inTmpDir = true))
        assertFalse(SealHiddenRepository.isValidSealMediaFile("tiny_stub.mp4", 40_000L, inTmpDir = true))
        assertFalse(SealHiddenRepository.isValidSealMediaFile("empty.mp4", 0L, inTmpDir = false))
    }
}
