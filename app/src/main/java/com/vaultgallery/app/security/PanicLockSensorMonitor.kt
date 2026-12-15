package com.vaultgallery.app.security

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pure algorithm core for panic-lock gesture detection (shake & flip face-down),
 * separated from Android's [SensorManager] for deterministic unit testing.
 */
class PanicGestureDetector(
    private val shakeThresholdG: Float = 2.45f,
    private val shakeWindowMs: Long = 650L,
    private val flipHoldMs: Long = 350L,
) {
    private var lastShakePeakMs: Long = 0L
    private var shakeCount: Int = 0

    private var hasSeenFaceUp: Boolean = false
    private var faceDownStartMs: Long = 0L

    fun reset() {
        lastShakePeakMs = 0L
        shakeCount = 0
        hasSeenFaceUp = false
        faceDownStartMs = 0L
    }

    fun onSample(
        ax: Float,
        ay: Float,
        az: Float,
        nowMs: Long,
        shakeEnabled: Boolean,
        flipEnabled: Boolean,
    ): Boolean {
        if (shakeEnabled) {
            val gForce = sqrt(ax * ax + ay * ay + az * az) / SensorManager.GRAVITY_EARTH
            if (gForce >= shakeThresholdG) {
                if (nowMs - lastShakePeakMs > 160L) {
                    if (nowMs - lastShakePeakMs <= shakeWindowMs) {
                        shakeCount++
                    } else {
                        shakeCount = 1
                    }
                    lastShakePeakMs = nowMs
                    if (shakeCount >= 2) {
                        reset()
                        return true
                    }
                }
            }
        }

        if (flipEnabled) {
            if (az > 3.0f) {
                hasSeenFaceUp = true
                faceDownStartMs = 0L
            } else if (hasSeenFaceUp && az < -8.2f && abs(ax) < 3.8f && abs(ay) < 3.8f) {
                if (faceDownStartMs == 0L) {
                    faceDownStartMs = nowMs
                } else if (nowMs - faceDownStartMs >= flipHoldMs) {
                    reset()
                    return true
                }
            } else {
                faceDownStartMs = 0L
            }
        }

        return false
    }
}

class PanicLockSensorMonitor(
    context: Context,
    private val onPanicLock: () -> Unit,
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val detector = PanicGestureDetector()

    private var isRegistered = false
    private var shakeEnabled = false
    private var flipEnabled = false

    fun update(active: Boolean, shake: Boolean, flipFaceDown: Boolean) {
        shakeEnabled = shake
        flipEnabled = flipFaceDown
        val shouldListen = active && (shake || flipFaceDown) && accelerometer != null

        if (shouldListen && !isRegistered) {
            detector.reset()
            sensorManager?.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
            isRegistered = true
        } else if (!shouldListen && isRegistered) {
            sensorManager?.unregisterListener(this)
            isRegistered = false
            detector.reset()
        }
    }

    fun stop() {
        if (isRegistered) {
            sensorManager?.unregisterListener(this)
            isRegistered = false
            detector.reset()
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_ACCELEROMETER) return
        val triggered = detector.onSample(
            ax = event.values[0],
            ay = event.values[1],
            az = event.values[2],
            nowMs = System.currentTimeMillis(),
            shakeEnabled = shakeEnabled,
            flipEnabled = flipEnabled,
        )
        if (triggered) {
            onPanicLock()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
