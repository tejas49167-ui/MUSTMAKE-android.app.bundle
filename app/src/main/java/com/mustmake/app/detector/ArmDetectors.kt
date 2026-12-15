package com.mustmake.app.detector

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Angle-cycle, bilateral arm, and front pull-up detectors ported from detectors/arms.mjs.
 */
open class AngleCycleDetector(
    thresholds: DetectorThresholds,
    lostTrackingLabel: String
) : RepDetector(thresholds, "Get set.", lostTrackingLabel) {

    override fun update(landmarks: List<PoseLandmark>?, nowMs: Long): DetectorResult {
        return result(filteredAngle)
    }

    fun updateAngle(angle: Double?, nowMs: Long): DetectorResult {
        if (angle == null || !angle.isFinite()) {
            loseTracking(nowMs)
            return result(filteredAngle)
        }

        resumeTracking(nowMs)
        val t = thresholds
        val filtered = Geometry.smoothedAngle(filteredAngle, angle).also { filteredAngle = it }
        val descending = t.start > t.bottom

        val atStart = if (descending) filtered >= t.start else filtered <= t.start
        val atActive = if (descending) filtered <= t.active else filtered >= t.active
        val atBottom = if (descending) filtered <= t.bottom else filtered >= t.bottom
        val atReturn = if (descending) filtered >= t.returnAngle else filtered <= t.returnAngle

        when (state) {
            "unknown" -> {
                feedback = "Get set."
                if (atStart) {
                    holdTransition("start", nowMs, t.establishMs) {
                        state = "start"
                    }
                } else {
                    clearPending()
                }
            }

            "start", "active" -> {
                if (atBottom) {
                    holdTransition("bottom", nowMs, t.bottomHoldMs) {
                        state = "bottom"
                    }
                } else {
                    clearPending()
                    if (atActive) {
                        state = "active"
                    } else if (atStart) {
                        state = "start"
                    }
                }
            }

            "bottom", "returning" -> {
                if (atStart) {
                    holdTransition("start", nowMs, t.returnMs) {
                        state = "start"
                        completeRep(nowMs)
                    }
                } else if (atReturn) {
                    state = "returning"
                } else if (atBottom) {
                    state = "bottom"
                }
            }
        }

        return result(filtered)
    }
}

class ExerciseArmDetector(
    private val slug: String,
    mode: DetectionMode = DetectionMode.FORGIVING
) : AngleCycleDetector(
    thresholds = DetectorConfigs.detectionThresholds(
        DetectorConfigs.EXERCISE_THRESHOLDS[slug]
            ?: throw IllegalArgumentException("No arm detector configuration exists for $slug."),
        mode,
        "start"
    ),
    lostTrackingLabel = when (slug) {
        "pull-ups" -> "Can't see hands/hips."
        "lateral-raises" -> "Can't see arms."
        else -> "Can't see hands."
    }
) {
    private val sideDetectors: Map<String, AngleCycleDetector> =
        Geometry.SIDES.keys.associateWith {
            AngleCycleDetector(thresholds, lostTrackingLabel)
        }

    override fun reset(initialValue: Number) {
        super.reset(initialValue)
        sideDetectors.values.forEach { it.reset(0) }
    }

    override fun loseTracking(nowMs: Long?): Boolean {
        val lost = super.loseTracking(nowMs)
        sideDetectors.values.forEach { it.loseTracking(nowMs) }
        return lost
    }

    private fun armCycleAngles(landmarks: List<PoseLandmark>?): Map<String, Double> {
        val values = linkedMapOf<String, Double>()
        val requiredGroups = DetectorConfigs.EXERCISE_LANDMARK_REQUIREMENTS.getValue(slug).side
        Geometry.SIDES.entries.forEachIndexed { sideIndex, (name, side) ->
            val required = listOf(requiredGroups[sideIndex])
            if (!DetectorConfigs.visibleRequirement(landmarks, required, thresholds.visibility)) {
                return@forEachIndexed
            }
            val shoulder = landmarks!![side.shoulder]
            val elbow = landmarks[side.elbow]
            val wrist = landmarks[side.wrist]
            val angle = Geometry.angleAt(shoulder, elbow, wrist) ?: return@forEachIndexed
            if (Geometry.distance2d(shoulder, elbow) < 0.02) return@forEachIndexed
            values[name] = angle
        }
        return values
    }

    private fun shoulderRaiseAngles(landmarks: List<PoseLandmark>?): Map<String, Double> {
        val values = linkedMapOf<String, Double>()
        val requiredGroups = DetectorConfigs.EXERCISE_LANDMARK_REQUIREMENTS.getValue(slug).side
        Geometry.SIDES.entries.forEachIndexed { sideIndex, (name, side) ->
            val required = listOf(requiredGroups[sideIndex])
            if (!DetectorConfigs.visibleRequirement(landmarks, required, thresholds.visibility)) {
                return@forEachIndexed
            }
            val shoulder = landmarks!![side.shoulder]
            val elbow = landmarks[side.elbow]
            val hip = landmarks[side.hip]
            val angle = Geometry.angleAt(hip, shoulder, elbow) ?: return@forEachIndexed
            values[name] = angle
        }
        return values
    }

    override fun update(landmarks: List<PoseLandmark>?, nowMs: Long): DetectorResult {
        val bySide = if (thresholds.name == "lateral raise") {
            shoulderRaiseAngles(landmarks)
        } else {
            armCycleAngles(landmarks)
        }

        if (bySide.isEmpty()) {
            loseTracking(nowMs)
            return result(filteredAngle)
        }

        resumeTracking(nowMs)
        var repCompletedThisFrame = false

        for ((side, detector) in sideDetectors) {
            val angle = bySide[side]
            if (angle == null) {
                detector.loseTracking(nowMs)
                continue
            }
            val previousCount = detector.count
            detector.updateAngle(angle, nowMs)
            if (detector.count > previousCount) {
                repCompletedThisFrame = true
            }
        }

        if (repCompletedThisFrame) {
            completeRep(nowMs)
        } else if (feedback != "Nice rep.") {
            feedback = "Get set."
        }

        val stateOrder = listOf("start", "active", "bottom", "returning")
        val current = sideDetectors.values
            .filter { it.state != "unknown" }
            .maxByOrNull { stateOrder.indexOf(it.state) }

        val averageAngle = Geometry.average(bySide.values.toList())
        state = current?.state ?: "unknown"
        filteredAngle = averageAngle
        return result(averageAngle)
    }
}

class FrontPullUpDetector(
    mode: DetectionMode = DetectionMode.FORGIVING
) : RepDetector(
    thresholds = DetectorConfigs.detectionThresholds(
        DetectorConfigs.EXERCISE_THRESHOLDS.getValue("pull-ups"),
        mode,
        "start"
    ),
    initialLabel = "Get set.",
    lostTrackingLabel = "Can't see hands/hips."
) {
    private var baselineShoulderWristY: Double? = null
    private var baselineArmLength: Double? = null

    private data class PullUpSide(
        val angle: Double,
        val shoulderWristY: Double,
        val armLength: Double
    )

    override fun resetMovement() {
        super.resetMovement()
        baselineShoulderWristY = null
        baselineArmLength = null
    }

    override fun update(landmarks: List<PoseLandmark>?, nowMs: Long): DetectorResult {
        val t = thresholds
        val required = DetectorConfigs.EXERCISE_LANDMARK_REQUIREMENTS.getValue("pull-ups").front
        if (!DetectorConfigs.visibleRequirement(landmarks, required, t.visibility)) {
            loseTracking(nowMs)
            return result(filteredAngle)
        }

        val sides = listOf(Geometry.LEFT, Geometry.RIGHT).map { side ->
            val shoulder = landmarks!![side.shoulder]
            val elbow = landmarks[side.elbow]
            val wrist = landmarks[side.wrist]
            val angle = Geometry.angleAt(shoulder, elbow, wrist) ?: return@map null
            val lengths = Geometry.armLengths(shoulder, elbow, wrist)
            if (lengths.upperArm < 0.02) return@map null
            PullUpSide(
                angle = angle,
                shoulderWristY = wrist.y - shoulder.y,
                armLength = lengths.total
            )
        }

        if (sides.any { it == null } ||
            abs(sides[0]!!.angle - sides[1]!!.angle) > t.maxSideAngleDifference
        ) {
            loseTracking(nowMs)
            return result(filteredAngle)
        }

        val validSides = sides.filterNotNull()
        resumeTracking(nowMs)
        val angle = Geometry.smoothedAngle(
            filteredAngle,
            validSides.map { it.angle }.average()
        ).also { filteredAngle = it }

        val currentShoulderWristY = validSides.map { it.shoulderWristY }.average()
        val currentArmLength = validSides.map { it.armLength }.average()
        val baseline = baselineShoulderWristY
        val denom = max(baselineArmLength ?: currentArmLength, Geometry.MIN_SEGMENT_LENGTH)

        val hasShoulderRise = baseline != null &&
            (currentShoulderWristY - baseline) / denom >= t.minShoulderRiseRatio * t.movementScale
        val returnedToHang = baseline == null ||
            (currentShoulderWristY - baseline) / denom <= t.minShoulderRiseRatio * t.movementScale

        when (state) {
            "unknown" -> {
                feedback = "Get set."
                if (angle >= t.start) {
                    holdTransition("start", nowMs, t.establishMs) {
                        state = "start"
                        baselineShoulderWristY = currentShoulderWristY
                        baselineArmLength = currentArmLength
                    }
                } else {
                    clearPending()
                }
            }

            "start", "active" -> {
                if (angle >= t.start) {
                    baselineShoulderWristY = if (baseline == null) {
                        currentShoulderWristY
                    } else {
                        min(baseline, currentShoulderWristY)
                    }
                    baselineArmLength = currentArmLength
                    state = "start"
                    clearPending()
                } else if (angle <= t.bottom && hasShoulderRise) {
                    holdTransition("bottom", nowMs, t.bottomHoldMs) {
                        state = "bottom"
                    }
                } else {
                    clearPending()
                    if (angle <= t.active) state = "active"
                }
            }

            "bottom", "returning" -> {
                if (angle >= t.start && returnedToHang) {
                    holdTransition("start", nowMs, t.returnMs) {
                        state = "start"
                        baselineShoulderWristY = currentShoulderWristY
                        baselineArmLength = currentArmLength
                        completeRep(nowMs)
                    }
                } else {
                    clearPending()
                    if (angle >= t.returnAngle) {
                        state = "returning"
                    } else if (angle <= t.bottom) {
                        state = "bottom"
                    }
                }
            }
        }

        return result(angle)
    }
}
