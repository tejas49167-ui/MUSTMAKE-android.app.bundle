package com.mustmake.app.detector

/**
 * Angle-cycle and bilateral arm detectors ported from detectors/arms.mjs.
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

    private fun collectSideAngles(
        landmarks: List<PoseLandmark>?,
        computeAngle: (List<PoseLandmark>, Geometry.SideLandmarks) -> Double?
    ): Map<String, Double> {
        val values = linkedMapOf<String, Double>()
        val requiredGroups = DetectorConfigs.EXERCISE_LANDMARK_REQUIREMENTS.getValue(slug).side
        Geometry.SIDES.entries.forEachIndexed { sideIndex, (name, side) ->
            val required = listOf(requiredGroups[sideIndex])
            if (!DetectorConfigs.visibleRequirement(landmarks, required, thresholds.visibility)) {
                return@forEachIndexed
            }
            val angle = computeAngle(landmarks!!, side) ?: return@forEachIndexed
            values[name] = angle
        }
        return values
    }

    override fun update(landmarks: List<PoseLandmark>?, nowMs: Long): DetectorResult {
        val bySide = if (thresholds.name == "lateral raise") {
            collectSideAngles(landmarks) { lm, side ->
                Geometry.angleAt(lm[side.hip], lm[side.shoulder], lm[side.elbow])
            }
        } else {
            collectSideAngles(landmarks) { lm, side ->
                val shoulder = lm[side.shoulder]
                val elbow = lm[side.elbow]
                if (Geometry.distance2d(shoulder, elbow) < 0.02) {
                    null
                } else {
                    Geometry.angleAt(shoulder, elbow, lm[side.wrist])
                }
            }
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
