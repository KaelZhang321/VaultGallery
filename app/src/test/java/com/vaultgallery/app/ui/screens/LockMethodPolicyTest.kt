package com.vaultgallery.app.ui.screens

import com.vaultgallery.app.data.UnlockMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LockMethodPolicyTest {

    @Test
    fun defaultsToBiometricWhenEnabledAndNeverRecorded() {
        assertEquals(
            UnlockMethod.BIOMETRIC,
            resolveInitialUnlockMethod(biometricEnabled = true, lastUnlockMethod = null),
        )
    }

    @Test
    fun remembersLastUsedUnlockMethodWhenBiometricEnabled() {
        assertEquals(
            UnlockMethod.PASSWORD,
            resolveInitialUnlockMethod(biometricEnabled = true, lastUnlockMethod = UnlockMethod.PASSWORD),
        )
        assertEquals(
            UnlockMethod.BIOMETRIC,
            resolveInitialUnlockMethod(biometricEnabled = true, lastUnlockMethod = UnlockMethod.BIOMETRIC),
        )
    }

    @Test
    fun alwaysFallsBackToPasswordWhenBiometricDisabled() {
        assertEquals(
            UnlockMethod.PASSWORD,
            resolveInitialUnlockMethod(biometricEnabled = false, lastUnlockMethod = UnlockMethod.BIOMETRIC),
        )
        assertEquals(
            UnlockMethod.PASSWORD,
            resolveInitialUnlockMethod(biometricEnabled = false, lastUnlockMethod = null),
        )
    }

    @Test
    fun parsesUnlockMethodKeysCleanly() {
        assertEquals(UnlockMethod.BIOMETRIC, UnlockMethod.fromKey("BIOMETRIC"))
        assertEquals(UnlockMethod.PASSWORD, UnlockMethod.fromKey("PASSWORD"))
        assertNull(UnlockMethod.fromKey(null))
        assertNull(UnlockMethod.fromKey("UNKNOWN"))
    }
}
