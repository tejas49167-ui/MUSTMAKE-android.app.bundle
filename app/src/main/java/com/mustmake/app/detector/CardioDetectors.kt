package com.mustmake.app.detector

import kotlin.math.abs

/**
 * Jumping jack and skipping rope detectors ported from detectors/cardio.mjs.
 */
class JumpingJackDetector(
    thresholds: DetectorThresholds = DetectorConfigs.JUMPING_JACK_THRESHOLDS,
    mode: DetectionMode = DetectionMode.FORGIVING
) : RepDetector(
    thresholds = DetectorConfigs.detectionThresholds(thresholds, mode),
    initialLabel = "Get set.",
    lostTrackingLabel = "Can't see hands/legs."
) {
    override fun update(landmarks: List<PoseLandmark>?, nowMs: Long): DetectorResult {
        val t = thresholds
        val required = DetectorConfigs.EXERCISE_LANDMARK_REQUIREMENTS.getValue("jumping-jacks").any
        if (!DetectorConfigs.visibleRequirement(landmarks, required, t.visibility)) {
            loseTracking(nowMs)
            return result(null)
        }

        val lm = landmarks!!
        val shoulderWidth = abs(lm[11].x - lm[12].x)
        val hipWidth = abs(lm[23].x - lm[24].x)
        if (shoulderWidth < 0.02 || hipWidth < 0.015) {
            loseTracking(nowMs)
            return result(null)
        }

        resumeTracking(nowMs)
        val armHeight = ((lm[11].y - lm[15].y) + (lm[12].y - lm[16].y)) / (2.0 * shoulderWidth)
        val legWidth = abs(lm[27].x - lm[28].x) / hipWidth

        val armsOpen = armHeight >= t.armsUpMin
        val legsOpen = legWidth >= t.feetOpenMin
        val jumping = armsOpen || legsOpen
        val closed = armHeight <= t.armsDownMax && legWidth <= t.feetClosedMax

        when (state) {
            "unknown" -> {
                feedback = "Get set."
                if (closed) {
                    holdTransition("closed", nowMs, t.establishMs) {
                        state = "closed"
                    }
                } else {
                    clearPending()
                }
            }

            "closed" -> {
                if (jumping) {
                    holdTransition("open", nowMs, t.settleMs) {
                        state = "open"
                    }
                } else {
                    clearPending()
                }
            }

            "open" -> {
                if (closed) {
                    holdTransition("closed", nowMs, t.returnMs) {
                        state = "closed"
                        completeRep(nowMs)
                    }
                } else {
                    clearPending()
                }
            }
        }

        return result(null)
    }
}

class SkippingRopeDetector(
    thresholds: DetectorThresholds = DetectorConfigs.SKIPPING_ROPE_THRESHOLDS,
    mode: DetectionMode = DetectionMode.FORGIVING
) : RepDetector(
    thresholds = DetectorConfigs.detectionThresholds(thresholds, mode),
    initialLabel = "Get set.",
    lostTrackingLabel = "Can't see legs."
) {
    private var baselineHipY: Double? = null

    override fun resetMovement() {
        super.resetMovement()
        baselineHipY = null
    }

    override fun update(landmarks: List<PoseLandmark>?, nowMs: Long): DetectorResult {
        val t = thresholds
        val required = DetectorConfigs.EXERCISE_LANDMARK_REQUIREMENTS.getValue("skipping-rope").any
        if (!DetectorConfigs.visibleRequirement(landmarks, required, t.visibility)) {
            loseTracking(nowMs)
            return result(null)
        }

        val lm = landmarks!!
        val leftLeg = Geometry.angleAt(lm[23], lm[25], lm[27])
        val rightLeg = Geometry.angleAt(lm[24], lm[26], lm[28])
        val hipY = (lm[23].y + lm[24].y) / 2.0
        val torsoLength = (Geometry.distance2d(lm[11], lm[23]) + Geometry.distance2d(lm[12], lm[24])) / 2.0

        if (leftLeg == null ||
            rightLeg == null ||
            abs(leftLeg - rightLeg) > 90.0 ||
            abs(lm[27].x - lm[28].x) > 0.45 ||
            torsoLength < Geometry.MIN_SEGMENT_LENGTH
        ) {
            loseTracking(nowMs)
            return result(null)
        }

        resumeTracking(nowMs)
        if (state == "unknown") {
            feedback = "Get set."
            baselineHipY = baselineHipY?.let { it * 0.8 + hipY * 0.2 } ?: hipY
            if (leftLeg > 140.0 && rightLeg > 140.0) {
                holdTransition("grounded", nowMs, t.establishMs) {
                    state = "grounded"
                    baselineHipY = hipY
                }
            } else {
                clearPending()
            }
        } else {
            val baseHip = baselineHipY ?: hipY
            val rise = (baseHip - hipY) / torsoLength
            if (state == "grounded") {
                if (rise >= t.minFootClearance) {
                    holdTransition("airborne", nowMs, t.settleMs) {
                        state = "airborne"
                    }
                } else {
                    clearPending()
                    baselineHipY = baseHip * 0.96 + hipY * 0.04
                }
            } else if (state == "airborne") {
                if (rise <= t.landingTolerance) {
                    holdTransition("grounded", nowMs, t.returnMs) {
                        state = "grounded"
                        baselineHipY = baseHip * 0.85 + hipY * 0.15
                        completeRep(nowMs)
                    }
                } else {
                    clearPending()
                }
            }
        }

        return result(hipY)
    }
}
