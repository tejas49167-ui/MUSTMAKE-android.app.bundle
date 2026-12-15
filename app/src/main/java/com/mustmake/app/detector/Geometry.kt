package com.mustmake.app.detector

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Geometry, smoothing, and landmark index helpers ported directly from detectors/geometry.mjs.
 */
object Geometry {
    private const val SMOOTHING_ALPHA = 0.55
    private const val FAST_MOVEMENT_DELTA = 22.0
    private const val FAST_MOVEMENT_ALPHA = 0.85
    const val MIN_SEGMENT_LENGTH = 0.015

    data class SideLandmarks(
        val shoulder: Int,
        val elbow: Int,
        val wrist: Int,
        val hip: Int,
        val knee: Int,
        val ankle: Int
    )

    val LEFT = SideLandmarks(shoulder = 11, elbow = 13, wrist = 15, hip = 23, knee = 25, ankle = 27)
    val RIGHT = SideLandmarks(shoulder = 12, elbow = 14, wrist = 16, hip = 24, knee = 26, ankle = 28)
    val SIDES: Map<String, SideLandmarks> = linkedMapOf(
        "left" to LEFT,
        "right" to RIGHT
    )

    data class ArmLengths(val upperArm: Double, val total: Double)

    fun visible(landmark: PoseLandmark?, threshold: Double): Boolean {
        return landmark != null &&
            landmark.x.isFinite() &&
            landmark.y.isFinite() &&
            landmark.visibility.isFinite() &&
            landmark.visibility >= threshold
    }

    fun distance2d(first: PoseLandmark, second: PoseLandmark): Double {
        return hypot(first.x - second.x, first.y - second.y)
    }

    fun armLengths(shoulder: PoseLandmark, elbow: PoseLandmark, wrist: PoseLandmark): ArmLengths {
        val upperArm = distance2d(shoulder, elbow)
        return ArmLengths(
            upperArm = upperArm,
            total = upperArm + distance2d(elbow, wrist)
        )
    }

    fun angleAt(a: PoseLandmark, vertex: PoseLandmark, c: PoseLandmark): Double? {
        val firstX = a.x - vertex.x
        val firstY = a.y - vertex.y
        val secondX = c.x - vertex.x
        val secondY = c.y - vertex.y
        val firstLength = hypot(firstX, firstY)
        val secondLength = hypot(secondX, secondY)
        if (firstLength < MIN_SEGMENT_LENGTH || secondLength < MIN_SEGMENT_LENGTH) return null
        val cosine = max(
            -1.0,
            min(1.0, (firstX * secondX + firstY * secondY) / (firstLength * secondLength))
        )
        return acos(cosine) * 180.0 / PI
    }

    fun angleAt3d(a: PoseLandmark, vertex: PoseLandmark, c: PoseLandmark): Double? {
        if (!a.z.isFinite() || !vertex.z.isFinite() || !c.z.isFinite()) {
            return angleAt(a, vertex, c)
        }
        val fx = a.x - vertex.x
        val fy = a.y - vertex.y
        val fz = a.z - vertex.z
        val sx = c.x - vertex.x
        val sy = c.y - vertex.y
        val sz = c.z - vertex.z
        val firstLength = sqrt(fx * fx + fy * fy + fz * fz)
        val secondLength = sqrt(sx * sx + sy * sy + sz * sz)
        if (firstLength < MIN_SEGMENT_LENGTH || secondLength < MIN_SEGMENT_LENGTH) return null
        val dot = fx * sx + fy * sy + fz * sz
        val cosine = max(-1.0, min(1.0, dot / (firstLength * secondLength)))
        return acos(cosine) * 180.0 / PI
    }

    fun average(values: List<Double>): Double? {
        return if (values.isEmpty()) null else values.sum() / values.size
    }

    fun smoothedAngle(previous: Double?, current: Double): Double {
        if (previous == null) return current
        val alpha = if (abs(current - previous) >= FAST_MOVEMENT_DELTA) {
            FAST_MOVEMENT_ALPHA
        } else {
            SMOOTHING_ALPHA
        }
        return previous * (1.0 - alpha) + current * alpha
    }
}
