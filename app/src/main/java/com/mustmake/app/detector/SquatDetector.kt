package com.mustmake.app.detector

/**
 * Squat rep detector ported from detectors/squat.mjs.
 */
class SquatDetector(
    thresholds: DetectorThresholds = DetectorConfigs.SQUAT_THRESHOLDS,
    mode: DetectionMode = DetectionMode.FORGIVING
) : RepDetector(
    thresholds = DetectorConfigs.detectionThresholds(thresholds, mode, "standing"),
    initialLabel = "Get set.",
    lostTrackingLabel = "Can't see legs."
) {
    override fun update(landmarks: List<PoseLandmark>?, nowMs: Long): DetectorResult {
        val requiredGroups = DetectorConfigs.EXERCISE_LANDMARK_REQUIREMENTS.getValue("squats").side
        val angles = mutableListOf<Double>()

        Geometry.SIDES.values.forEachIndexed { sideIndex, side ->
            val required = listOf(requiredGroups[sideIndex])
            if (!DetectorConfigs.visibleRequirement(landmarks, required, thresholds.visibility)) {
                return@forEachIndexed
            }
            val hip = landmarks!![side.hip]
            val knee = landmarks[side.knee]
            val ankle = landmarks[side.ankle]
            val angle = Geometry.angleAt(hip, knee, ankle)
            if (angle != null) angles.add(angle)
        }

        val averageAngle = Geometry.average(angles)
        if (averageAngle == null) {
            loseTracking(nowMs)
            return result(filteredAngle)
        }

        resumeTracking(nowMs)
        val angle = Geometry.smoothedAngle(filteredAngle, averageAngle).also { filteredAngle = it }
        val t = thresholds

        when (state) {
            "unknown" -> {
                feedback = "Get set."
                if (angle >= t.standing) {
                    holdTransition("standing", nowMs, t.establishMs) {
                        state = "standing"
                    }
                } else {
                    clearPending()
                }
            }

            "standing", "descending" -> {
                if (angle <= t.bottom) {
                    holdTransition("bottom", nowMs, t.bottomHoldMs) {
                        state = "bottom"
                    }
                } else {
                    clearPending()
                    if (angle <= t.descending) {
                        state = "descending"
                    } else if (angle >= t.standing) {
                        state = "standing"
                    }
                }
            }

            "bottom" -> {
                if (angle >= t.ascending && angle < t.standing) {
                    state = "ascending"
                }
            }

            "ascending" -> {
                if (angle >= t.standing) {
                    holdTransition("standing", nowMs, t.returnMs) {
                        state = "standing"
                        completeRep(nowMs)
                    }
                } else if (angle >= t.ascending) {
                    state = "ascending"
                } else if (angle <= t.bottom) {
                    state = "bottom"
                }
            }
        }

        return result(angle)
    }
}
