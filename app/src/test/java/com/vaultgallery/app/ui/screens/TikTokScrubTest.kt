package com.vaultgallery.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class TikTokScrubTest {

    @Test
    fun computeSeekTargetMsClampsFractionAndHandlesZeroDuration() {
        assertEquals(0L, computeSeekTargetMs(0.5f, 0L))
        assertEquals(0L, computeSeekTargetMs(-0.2f, 60_000L))
        assertEquals(30_000L, computeSeekTargetMs(0.5f, 60_000L))
        assertEquals(60_000L, computeSeekTargetMs(1.25f, 60_000L))
    }
}
