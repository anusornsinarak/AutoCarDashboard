package com.maru.autocardashboard.data

/**
 * In-memory shared trip state so phone dashboard rotation and Android Auto
 * screens stay synchronized with the latest GPS readings.
 */
object TripTelemetryStore {

    @Volatile
    var currentSpeedKmh: Float = 0f

    @Volatile
    var maxSpeedKmh: Float = 0f

    @Volatile
    var totalDistanceMeters: Double = 0.0

    @Volatile
    var speedSamplesSumKmh: Double = 0.0

    @Volatile
    var speedSamplesCount: Long = 0L

    @Volatile
    var gpsReady: Boolean = false

    val avgSpeedKmh: Float
        get() = if (speedSamplesCount > 0L) {
            (speedSamplesSumKmh / speedSamplesCount).toFloat()
        } else {
            0f
        }

    fun recordSpeed(speedKmh: Float) {
        currentSpeedKmh = speedKmh
        if (speedKmh > maxSpeedKmh) {
            maxSpeedKmh = speedKmh
        }
        // Only count moving samples (> 2 km/h) so stopped traffic doesn't distort avg heavily
        if (speedKmh > 2f) {
            speedSamplesSumKmh += speedKmh
            speedSamplesCount++
        }
    }

    fun addDistance(meters: Double) {
        if (meters > 0.0) {
            totalDistanceMeters += meters
        }
    }

    fun reset() {
        currentSpeedKmh = 0f
        maxSpeedKmh = 0f
        totalDistanceMeters = 0.0
        speedSamplesSumKmh = 0.0
        speedSamplesCount = 0L
    }
}
