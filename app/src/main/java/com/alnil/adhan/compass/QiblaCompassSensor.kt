package com.alnil.adhan.compass

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

data class CompassReading(
    val azimuthTrueNorth: Float = 0f,
    val accuracy: Int = SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM,
    val sensorAvailable: Boolean = true
)

/**
 * Streams smoothed true-North compass azimuth using TYPE_ROTATION_VECTOR (with automatic
 * fallback to TYPE_ACCELEROMETER + TYPE_MAGNETIC_FIELD) and applies GeomagneticField
 * magnetic declination correction using the user's cached coordinates.
 */
object QiblaCompassSensor {

    fun observeHeading(
        context: Context,
        latitude: Double,
        longitude: Double
    ): Flow<CompassReading> = callbackFlow {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        if (sensorManager == null) {
            trySend(CompassReading(sensorAvailable = false))
            close()
            return@callbackFlow
        }

        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magnetSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        if (rotationSensor == null && (accelSensor == null || magnetSensor == null)) {
            trySend(CompassReading(sensorAvailable = false))
            close()
            return@callbackFlow
        }

        val declination = runCatching {
            GeomagneticField(
                latitude.toFloat(),
                longitude.toFloat(),
                0f,
                System.currentTimeMillis()
            ).declination
        }.getOrDefault(0f)

        val rotationMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        var hasGravity = false
        var hasGeomagnetic = false

        // Circular exponential moving average to prevent 0/360 wrap jitter
        var smoothSin = 0.0
        var smoothCos = 1.0
        var initialized = false
        var currentAccuracy = SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM

        fun emitAzimuth(rawMagneticDegrees: Float) {
            val trueNorth = ((rawMagneticDegrees + declination) % 360f + 360f) % 360f
            val rad = Math.toRadians(trueNorth.toDouble())
            if (!initialized) {
                smoothSin = sin(rad)
                smoothCos = cos(rad)
                initialized = true
            } else {
                val alpha = 0.16
                smoothSin = smoothSin + alpha * (sin(rad) - smoothSin)
                smoothCos = smoothCos + alpha * (cos(rad) - smoothCos)
            }
            val smoothedDeg = ((Math.toDegrees(atan2(smoothSin, smoothCos)) % 360.0) + 360.0) % 360.0
            trySend(
                CompassReading(
                    azimuthTrueNorth = smoothedDeg.toFloat(),
                    accuracy = currentAccuracy,
                    sensorAvailable = true
                )
            )
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        SensorManager.getOrientation(rotationMatrix, orientation)
                        val azimuth = Math.toDegrees(orientation[0].toDouble()).toFloat()
                        emitAzimuth(azimuth)
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, gravity, 0, 3)
                        hasGravity = true
                        if (hasGeomagnetic && SensorManager.getRotationMatrix(
                                rotationMatrix,
                                null,
                                gravity,
                                geomagnetic
                            )
                        ) {
                            SensorManager.getOrientation(rotationMatrix, orientation)
                            emitAzimuth(Math.toDegrees(orientation[0].toDouble()).toFloat())
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                        hasGeomagnetic = true
                        if (hasGravity && SensorManager.getRotationMatrix(
                                rotationMatrix,
                                null,
                                gravity,
                                geomagnetic
                            )
                        ) {
                            SensorManager.getOrientation(rotationMatrix, orientation)
                            emitAzimuth(Math.toDegrees(orientation[0].toDouble()).toFloat())
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                currentAccuracy = accuracy
            }
        }

        if (rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
            sensorManager.registerListener(listener, magnetSensor, SensorManager.SENSOR_DELAY_UI)
        }

        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }
}
