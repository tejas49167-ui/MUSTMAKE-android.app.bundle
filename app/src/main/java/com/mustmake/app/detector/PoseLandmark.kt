package com.mustmake.app.detector

/**
 * Normalized MediaPipe pose landmark matching the structure consumed by MUSTMAKE JS detectors.
 */
data class PoseLandmark(
    val x: Double,
    val y: Double,
    val z: Double = Double.NaN,
    val visibility: Double = 0.0,
    val presence: Double = 0.0
)
