package com.vaultgallery.app.crypto

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class VaultMode {
    LOCKED,
    REAL,
    DECOY,
}

/**
 * Holds the decrypted Vault Master Key (VMK) exclusively in volatile RAM,
 * tracking whether the active session is the real vault or the isolated decoy vault.
 * Calling [lock] zeroes the underlying key bytes immediately.
 */
class VaultSession {
    private val lockObj = Any()
    private var vmk: ByteArray? = null

    private val _vaultMode = MutableStateFlow(VaultMode.LOCKED)
    val vaultMode: StateFlow<VaultMode> = _vaultMode.asStateFlow()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    val isDecoyMode: Boolean
        get() = _vaultMode.value == VaultMode.DECOY

    fun unlock(masterKey: ByteArray, mode: VaultMode = VaultMode.REAL) {
        require(masterKey.size == 32) { "VMK must be 32 bytes" }
        require(mode != VaultMode.LOCKED) { "Unlock mode cannot be LOCKED" }
        synchronized(lockObj) {
            vmk?.fill(0)
            vmk = masterKey.copyOf()
            _vaultMode.value = mode
            _isUnlocked.value = true
        }
    }

    fun lock() {
        synchronized(lockObj) {
            vmk?.fill(0)
            vmk = null
            _vaultMode.value = VaultMode.LOCKED
            _isUnlocked.value = false
        }
    }

    fun copyVmkOrNull(): ByteArray? {
        return synchronized(lockObj) {
            vmk?.copyOf()
        }
    }

    fun <T> withVmk(block: (ByteArray) -> T): T {
        val keyCopy = copyVmkOrNull() ?: throw IllegalStateException("Vault is locked")
        return try {
            block(keyCopy)
        } finally {
            keyCopy.fill(0)
        }
    }
}
