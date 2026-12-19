package com.example.privacy

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.acos
import kotlin.math.sqrt

enum class TiltSensitivity(
    val key: String,
    val label: String,
    val thresholdDegrees: Float
) {
    LOW("low", "Low", 40f),
    MEDIUM("medium", "Medium", 30f),
    HIGH("high", "High", 20f);

    companion object {
        fun fromKey(key: String?): TiltSensitivity =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: MEDIUM
    }
}

enum class TiltApplyTo(
    val key: String,
    val label: String
) {
    ALL_CHATS("all_chats", "All chats"),
    HIDDEN_CHATS("hidden_chats", "Hidden chats only"),
    WHOLE_APP("whole_app", "Whole app");

    companion object {
        fun fromKey(key: String?): TiltApplyTo =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: ALL_CHATS
    }
}

enum class TiltSensorSource {
    GRAVITY,
    ACCELEROMETER_FALLBACK,
    NONE
}

data class GravityVector(
    val x: Float,
    val y: Float,
    val z: Float
) {
    fun magnitude(): Float = sqrt((x * x + y * y + z * z).toDouble()).toFloat()

    fun normalized(): GravityVector? {
        val mag = magnitude()
        if (!mag.isFinite() || mag < MIN_MAGNITUDE) return null
        return GravityVector(x / mag, y / mag, z / mag)
    }

    /**
     * Returns the angular distance in degrees between this gravity vector and [baseline]
     * using acos(dot(now, baseline) / (|now| * |baseline|)).
     */
    fun tiltAngleDegrees(baseline: GravityVector): Float {
        val magNow = magnitude().toDouble()
        val magBase = baseline.magnitude().toDouble()
        if (magNow < MIN_MAGNITUDE || magBase < MIN_MAGNITUDE) return 0f
        val dot = x.toDouble() * baseline.x.toDouble() +
            y.toDouble() * baseline.y.toDouble() +
            z.toDouble() * baseline.z.toDouble()
        val cosTheta = (dot / (magNow * magBase)).coerceIn(-1.0, 1.0)
        return Math.toDegrees(acos(cosTheta)).toFloat()
    }

    companion object {
        private const val MIN_MAGNITUDE = 1e-4f
    }
}

/**
 * Low-pass filter extracting gravity from raw TYPE_ACCELEROMETER readings
 * with alpha = 0.8 (Android developer recommended value).
 */
class AccelerometerGravityFilter(
    private val alpha: Float = DEFAULT_ALPHA
) {
    private var initialized = false
    private var gx = 0f
    private var gy = 0f
    private var gz = 0f

    fun filter(ax: Float, ay: Float, az: Float): GravityVector {
        if (!initialized) {
            gx = ax
            gy = ay
            gz = az
            initialized = true
        } else {
            val oneMinusAlpha = 1f - alpha
            gx = alpha * gx + oneMinusAlpha * ax
            gy = alpha * gy + oneMinusAlpha * ay
            gz = alpha * gz + oneMinusAlpha * az
        }
        return GravityVector(gx, gy, gz)
    }

    fun reset() {
        initialized = false
        gx = 0f
        gy = 0f
        gz = 0f
    }

    companion object {
        const val DEFAULT_ALPHA = 0.8f
    }
}

/**
 * Low-pass smoothing filter applied to the computed tilt angle to prevent jitter.
 */
class AngleLowPassFilter(
    private val alpha: Float = DEFAULT_ALPHA
) {
    private var initialized = false
    private var smoothed = 0f

    fun filter(rawAngleDegrees: Float): Float {
        if (!rawAngleDegrees.isFinite()) return smoothed
        smoothed = if (!initialized) {
            initialized = true
            rawAngleDegrees
        } else {
            alpha * smoothed + (1f - alpha) * rawAngleDegrees
        }
        return smoothed
    }

    fun reset() {
        initialized = false
        smoothed = 0f
    }

    companion object {
        const val DEFAULT_ALPHA = 0.65f
    }
}

/**
 * Hysteresis and duration debounce state machine for tilt hiding.
 * - Hides when angle stays strictly above [thresholdDegrees] for [hideDelayMs] (default 150ms).
 * - Shows again when angle stays strictly below ([thresholdDegrees] - [hysteresisDegrees])
 *   for [showDelayMs] (default 200ms).
 */
class TiltHysteresisStateMachine(
    private val hideDelayMs: Long = DEFAULT_HIDE_DELAY_MS,
    private val showDelayMs: Long = DEFAULT_SHOW_DELAY_MS,
    private val hysteresisDegrees: Float = DEFAULT_HYSTERESIS_DEGREES
) {
    var isHidden: Boolean = false
        private set

    private var aboveSinceMs: Long? = null
    private var belowSinceMs: Long? = null

    fun update(angleDegrees: Float, thresholdDegrees: Float, nowMs: Long): Boolean {
        if (!isHidden) {
            belowSinceMs = null
            if (angleDegrees > thresholdDegrees) {
                val start = aboveSinceMs ?: nowMs.also { aboveSinceMs = it }
                if (nowMs - start >= hideDelayMs) {
                    isHidden = true
                    aboveSinceMs = null
                }
            } else {
                aboveSinceMs = null
            }
        } else {
            aboveSinceMs = null
            val showThreshold = (thresholdDegrees - hysteresisDegrees).coerceAtLeast(0f)
            if (angleDegrees < showThreshold) {
                val start = belowSinceMs ?: nowMs.also { belowSinceMs = it }
                if (nowMs - start >= showDelayMs) {
                    isHidden = false
                    belowSinceMs = null
                }
            } else {
                belowSinceMs = null
            }
        }
        return isHidden
    }

    fun reset() {
        isHidden = false
        aboveSinceMs = null
        belowSinceMs = null
    }

    companion object {
        const val DEFAULT_HIDE_DELAY_MS = 150L
        const val DEFAULT_SHOW_DELAY_MS = 200L
        const val DEFAULT_HYSTERESIS_DEGREES = 8f
    }
}

/**
 * Accumulates gravity samples during the 2-second calibration window and computes
 * a single normalized baseline vector.
 */
class TiltCalibrationAccumulator {
    private var sumX = 0.0
    private var sumY = 0.0
    private var sumZ = 0.0
    private var count = 0

    val sampleCount: Int get() = count

    fun add(sample: GravityVector) {
        if (!sample.x.isFinite() || !sample.y.isFinite() || !sample.z.isFinite()) return
        sumX += sample.x.toDouble()
        sumY += sample.y.toDouble()
        sumZ += sample.z.toDouble()
        count += 1
    }

    fun computeBaseline(): GravityVector? {
        if (count == 0) return null
        val avg = GravityVector(
            x = (sumX / count).toFloat(),
            y = (sumY / count).toFloat(),
            z = (sumZ / count).toFloat()
        )
        return avg.normalized()
    }

    fun reset() {
        sumX = 0.0
        sumY = 0.0
        sumZ = 0.0
        count = 0
    }

    companion object {
        const val CALIBRATION_DURATION_MS = 2_000L
    }
}

/**
 * Manages live gravity sensor registration using TYPE_GRAVITY with TYPE_ACCELEROMETER
 * low-pass fallback (alpha = 0.8) at SENSOR_DELAY_UI.
 *
 * Does not persist or transmit any sensor readings.
 */
class TiltSensorMonitor(context: Context) {
    private val sensorManager = context.applicationContext
        .getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val gravitySensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)

    private val accelerometerSensor: Sensor? =
        if (gravitySensor == null) sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) else null

    private val activeSensor: Sensor? = gravitySensor ?: accelerometerSensor

    val source: TiltSensorSource = when {
        gravitySensor != null -> TiltSensorSource.GRAVITY
        accelerometerSensor != null -> TiltSensorSource.ACCELEROMETER_FALLBACK
        else -> TiltSensorSource.NONE
    }

    val isAvailable: Boolean
        get() = activeSensor != null

    private val fallbackFilter = AccelerometerGravityFilter(alpha = AccelerometerGravityFilter.DEFAULT_ALPHA)
    private var listener: SensorEventListener? = null
    private var isRegistered = false

    fun start(onSample: (GravityVector) -> Unit): Boolean {
        val manager = sensorManager ?: return false
        val sensor = activeSensor ?: return false
        if (isRegistered) return true

        fallbackFilter.reset()
        val eventListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.values.size < 3) return
                val vector = if (source == TiltSensorSource.GRAVITY) {
                    GravityVector(event.values[0], event.values[1], event.values[2])
                } else {
                    fallbackFilter.filter(event.values[0], event.values[1], event.values[2])
                }
                onSample(vector)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val ok = runCatching {
            manager.registerListener(eventListener, sensor, SensorManager.SENSOR_DELAY_UI)
        }.getOrDefault(false)

        if (ok) {
            listener = eventListener
            isRegistered = true
        }
        return ok
    }

    fun stop() {
        val manager = sensorManager ?: return
        val activeListener = listener ?: return
        if (isRegistered) {
            runCatching { manager.unregisterListener(activeListener) }
            isRegistered = false
        }
        listener = null
        fallbackFilter.reset()
    }
}
