package com.vaultgallery.app

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class VaultGalleryApp : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var backgroundedAtElapsedMs: Long = 0L
    private var lastAppliedGraceMinutes: Int = 5
    private var pendingLockJob: Job? = null

    /**
     * Temporarily suppresses background auto-lock while an expected system picker
     * (Photo Picker, Google OAuth consent, MediaStore delete dialog, SAF subtitle picker) is active.
     */
    val suppressAutoLock = AtomicBoolean(false)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Defer yt-dlp/FFmpeg/aria2c warm-up off the cold-start critical path so first frame renders instantly;
        // QuickDownload or explicit downloads trigger ensureInitialized() immediately if called earlier.
        appScope.launch(Dispatchers.IO) {
            delay(1_500L)
            container.downloadManager.warmUpAsync()
        }

        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                if (suppressAutoLock.get()) return
                appScope.launch {
                    val settings = container.preferences.snapshot()
                    if (!settings.autoLockOnBackground || !container.session.isUnlocked.value) {
                        return@launch
                    }
                    val graceMinutes = settings.backgroundLockGraceMinutes.coerceAtLeast(0)
                    lastAppliedGraceMinutes = graceMinutes
                    if (graceMinutes == 0) {
                        backgroundedAtElapsedMs = 0L
                        container.lockVaultAndClearMemory()
                    } else {
                        val graceMs = graceMinutes.toLong() * 60_000L
                        backgroundedAtElapsedMs = SystemClock.elapsedRealtime()
                        pendingLockJob?.cancel()
                        pendingLockJob = appScope.launch {
                            delay(graceMs)
                            if (container.session.isUnlocked.value) {
                                backgroundedAtElapsedMs = 0L
                                container.lockVaultAndClearMemory()
                            }
                        }
                    }
                }
            }

            override fun onStart(owner: LifecycleOwner) {
                suppressAutoLock.set(false)
                pendingLockJob?.cancel()
                pendingLockJob = null

                val bgStart = backgroundedAtElapsedMs
                backgroundedAtElapsedMs = 0L
                if (bgStart > 0L && container.session.isUnlocked.value) {
                    val elapsedMs = SystemClock.elapsedRealtime() - bgStart
                    if (shouldLockAfterBackground(elapsedMs, lastAppliedGraceMinutes)) {
                        container.lockVaultAndClearMemory()
                    }
                }
            }
        })
    }

    companion object {
        fun shouldLockAfterBackground(elapsedMs: Long, graceMinutes: Int): Boolean {
            if (graceMinutes <= 0) return true
            return elapsedMs >= graceMinutes.toLong() * 60_000L
        }
    }
}
