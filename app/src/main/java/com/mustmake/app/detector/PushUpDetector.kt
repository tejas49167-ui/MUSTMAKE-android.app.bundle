package com.mustmake.app.detector

import kotlin.math.abs
import kotlin.math.max

/**
 * Push-up rep detector ported from detectors/push-ups.mjs.
 */
class PushUpDetector(
    thresholds: DetectorThresholds = DetectorConfigs.PUSH_UP_THRESHOLDS,
    mode: DetectionMode = DetectionMode.FORGIVING,
    private val frontView: Boolean = false
) : RepDetector(
    thresholds = DetectorConfigs.detectionThresholds(thresholds, mode, "starting"),
    initialLabel = "Get set.",
    lostTrackingLabel = "Can't see arm."
) {
    private var startShoulderWristY: Double? = null
    private var startArmLength: Double? = null
    private var expectedSideCount: Int? = null

    private data class SideSample(
        val angle: Double,
        val shoulderWristY: Double,
        val confidence: Double = 1.0,
        val armLength: Double = 0.0
    )

    override fun resetMovement() {
        super.resetMovement()
        startShoulderWristY = null
        startArmLength = null
        expectedSideCount = null
    }

    override fun update(landmarks: List<PoseLandmark>?, nowMs: Long): DetectorResult {
        if (frontView) return updateFrontView(landmarks, nowMs)

        val t = thresholds
        val requiredGroups = DetectorConfigs.EXERCISE_LANDMARK_REQUIREMENTS.getValue("push-ups").side
        val validSides = mutableListOf<SideSample>()

        Geometry.SIDES.values.forEachIndexed { sideIndex, side ->
            val required = listOf(requiredGroups[sideIndex])
            if (!DetectorConfigs.visibleRequirement(landmarks, required, t.visibility)) {
                return@forEachIndexed
            }
            val shoulder = landmarks!![side.shoulder]
            val elbow = landmarks[side.elbow]
            val wrist = landmarks[side.wrist]

            val armAngle = Geometry.angleAt3d(shoulder, elbow, wrist) ?: return@forEachIndexed
            val lengths = Geometry.armLengths(shoulder, elbow, wrist)
            if (lengths.upperArm < 0.02) return@forEachIndexed

            val shoulderWristY = (wrist.y - shoulder.y) / max(lengths.total, 0.1)
            val confidence = (shoulder.visibility + elbow.visibility + wrist.visibility) / 3.0
            validSides.add(
                SideSample(
                    angle = armAngle,
                    shoulderWristY = shoulderWristY,
                    confidence = confidence
                )
            )
        }

        if (validSides.isEmpty()) {
            if (loseTracking(nowMs)) {
                startShoulderWristY = null
                startArmLength = null
                expectedSideCount = null
            }
            return result(filteredAngle)
        }

        validSides.sortByDescending { it.confidence }
        val bestSide = validSides[0]
        val averageSides = validSides.size == 2 &&
            validSides[1].confidence >= bestSide.confidence - 0.2 &&
            abs(validSides[0].angle - validSides[1].angle) <= t.maxSideAngleDifference
        val totalConfidence = if (averageSides) {
            validSides[0].confidence + validSides[1].confidence
        } else {
            1.0
        }
        val rawAngle = if (averageSides) {
            validSides.sumOf { it.angle * it.confidence } / totalConfidence
        } else {
            bestSide.angle
        }
        val currentShoulderWristY = if (averageSides) {
            validSides.sumOf { it.shoulderWristY * it.confidence } / totalConfidence
        } else {
            bestSide.shoulderWristY
        }

        return updateCycle(rawAngle, currentShoulderWristY, validSides.size, nowMs)
    }

    private fun updateCycle(
        rawAngle: Double,
        currentShoulderWristY: Double,
        sideCount: Int,
        nowMs: Long,
        armLength: Double? = null
    ): DetectorResult {
        val t = thresholds
        resumeTracking(nowMs)
        val angle = Geometry.smoothedAngle(filteredAngle, rawAngle).also { filteredAngle = it }
        val baseline = startShoulderWristY
        val denom = max(startArmLength ?: armLength ?: 1.0, Geometry.MIN_SEGMENT_LENGTH)
        val hasRealChestDrop = baseline == null ||
            (baseline - currentShoulderWristY) / denom >= t.minShoulderDropRatio * t.movementScale

        when (state) {
            "unknown" -> {
                feedback = "Get set."
                if (angle >= t.starting) {
                    holdTransition("starting", nowMs, t.establishMs) {
                        state = "starting"
                        startShoulderWristY = currentShoulderWristY
                        startArmLength = armLength
                        expectedSideCount = sideCount
                    }
                } else {
                    clearPending()
                }
            }

            "starting", "lowering" -> {
                if (angle >= t.starting) {
                    startShoulderWristY = if (baseline == null) {
                        currentShoulderWristY
                    } else {
                        max(baseline * 0.9 + currentShoulderWristY * 0.1, currentShoulderWristY)
                    }
                    startArmLength = armLength
                    state = "starting"
                    clearPending()
                } else if (angle <= t.bottom && hasRealChestDrop) {
                    holdTransition("bottom", nowMs, t.bottomHoldMs) {
                        state = "bottom"
                    }
                } else {
                    clearPending()
                    if (angle <= t.lowering) state = "lowering"
                }
            }

            "bottom", "returning" -> {
                if (angle >= t.starting) {
                    val expected = expectedSideCount
                    if (expected != null && sideCount < expected) {
                        clearPending()
                        state = "returning"
                    } else {
                        holdTransition("starting", nowMs, t.returnMs) {
                            state = "starting"
                            startShoulderWristY = currentShoulderWristY
                            startArmLength = armLength
                            completeRep(nowMs)
                        }
                    }
                } else {
                    clearPending()
                    if (angle >= t.returning) {
                        state = "returning"
                    } else if (angle <= t.bottom) {
                        state = "bottom"
                    }
                }
            }
        }

        return result(angle)
    }

    private fun updateFrontView(landmarks: List<PoseLandmark>?, nowMs: Long): DetectorResult {
        val t = thresholds
        val required = DetectorConfigs.EXERCISE_LANDMARK_REQUIREMENTS.getValue("push-ups").front
        if (!DetectorConfigs.visibleRequirement(landmarks, required, t.visibility)) {
            if (loseTracking(nowMs)) {
                startShoulderWristY = null
                startArmLength = null
                expectedSideCount = null
            }
            return result(filteredAngle)
        }

        val sides = listOf(Geometry.LEFT, Geometry.RIGHT).map { side ->
            val shoulder = landmarks!![side.shoulder]
            val elbow = landmarks[side.elbow]
            val wrist = landmarks[side.wrist]
            val angle = Geometry.angleAt(shoulder, elbow, wrist) ?: return@map null
            val lengths = Geometry.armLengths(shoulder, elbow, wrist)
            if (lengths.upperArm < 0.02) return@map null
            SideSample(
                angle = angle,
                shoulderWristY = wrist.y - shoulder.y,
                armLength = lengths.total
            )
        }

        if (sides.any { it == null } ||
            abs(sides[0]!!.angle - sides[1]!!.angle) > t.maxSideAngleDifference
        ) {
            if (loseTracking(nowMs)) {
                startShoulderWristY = null
                expectedSideCount = null
            }
            return result(filteredAngle)
        }

        val validSides = sides.filterNotNull()
        val rawAngle = validSides.map { it.angle }.average()
        val currentShoulderWristY = validSides.map { it.shoulderWristY }.average()
        val currentArmLength = validSides.map { it.armLength }.average()
        return updateCycle(rawAngle, currentShoulderWristY, 2, nowMs, currentArmLength)
    }
}
