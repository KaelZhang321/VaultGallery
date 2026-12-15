package com.vaultgallery.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundGracePolicyTest {

    @Test
    fun locksImmediatelyWhenGraceMinutesIsZero() {
        assertTrue(VaultGalleryApp.shouldLockAfterBackground(elapsedMs = 0L, graceMinutes = 0))
        assertTrue(VaultGalleryApp.shouldLockAfterBackground(elapsedMs = 500L, graceMinutes = 0))
    }

    @Test
    fun staysUnlockedWithinGraceWindowAndLocksAfterExpiry() {
        // 5 minute grace window = 300,000 ms
        assertFalse(VaultGalleryApp.shouldLockAfterBackground(elapsedMs = 60_000L, graceMinutes = 5))
        assertFalse(VaultGalleryApp.shouldLockAfterBackground(elapsedMs = 299_999L, graceMinutes = 5))
        assertTrue(VaultGalleryApp.shouldLockAfterBackground(elapsedMs = 300_000L, graceMinutes = 5))
        assertTrue(VaultGalleryApp.shouldLockAfterBackground(elapsedMs = 600_000L, graceMinutes = 5))
    }
}
