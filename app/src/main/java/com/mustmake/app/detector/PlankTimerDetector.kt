package com.mustmake.app.detector

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Plank posture timer ported from detectors/plank.mjs.
 */
class PlankTimerDetector(
    thresholds: DetectorThresholds = DetectorConfigs.PLANK_THRESHOLDS,
    mode: DetectionMode = DetectionMode.FORGIVING
) : ExerciseDetector {

    private val thresholds: DetectorThresholds = DetectorConfigs.detectionThresholds(thresholds, mode)
    private val lostTrackingLabel = "Can't see legs."

    override var elapsedMs: Long = 0L
        private set
    override val count: Int
        get() = (elapsedMs / 1000L).toInt()
    override var feedback: String = "Get set."
        private set

    var isCorrect: Boolean = false
        private set

    private var lastValidAt: Long? = null

    override fun reset(initialValue: Number) {
        elapsedMs = max(0L, initialValue.toLong())
        lastValidAt = null
        isCorrect = false
        feedback = "Get set."
    }

    override fun pause() {
        lastValidAt = null
        isCorrect = false
    }

    override fun loseTracking(nowMs: Long?): Boolean {
        pause()
        feedback = lostTrackingLabel
        return true
    }

    override fun update(landmarks: List<PoseLandmark>?, nowMs: Long): DetectorResult {
        val t = thresholds
        val sideCandidates = listOf(Geometry.LEFT, Geometry.RIGHT)
        val requiredGroups = DetectorConfigs.EXERCISE_LANDMARK_REQUIREMENTS.getValue("plank").side
        var hasVisibleBody = false
        var hasVisibleSupport = false

        sideCandidates.forEachIndexed { sideIndex, side ->
            val shoulder = landmarks?.getOrNull(side.shoulder)
            val elbow = landmarks?.getOrNull(side.elbow)
            val wrist = landmarks?.getOrNull(side.wrist)
            val hip = landmarks?.getOrNull(side.hip)
            val ankle = landmarks?.getOrNull(side.ankle)

            if (listOf(shoulder, hip, ankle).all { Geometry.visible(it, t.visibility) }) {
                hasVisibleBody = true
            }
            if (listOf(elbow, wrist).all { Geometry.visible(it, t.visibility) }) {
                hasVisibleSupport = true
            }

            val required = listOf(requiredGroups[sideIndex])
            if (!DetectorConfigs.visibleRequirement(landmarks, required, t.visibility)) {
                return@forEachIndexed
            }

            val s = shoulder!!
            val e = elbow!!
            val w = wrist!!
            val h = hip!!
            val a = ankle!!

            val deltaX = a.x - s.x
            val deltaY = a.y - s.y
            val armAngle = Geometry.angleAt(s, e, w)
            val bodyLength = hypot(deltaX, deltaY)
            if (armAngle == null || armAngle < t.minSupportArmAngle) return@forEachIndexed
            if (bodyLength < t.minBodyLength) return@forEachIndexed

            val bodyLineAngle = atan2(abs(deltaY), abs(deltaX)) * 180.0 / PI
            val hipDeviation = abs(deltaX * (s.y - h.y) - (s.x - h.x) * deltaY) / bodyLength
            val bodyIsAligned =
                bodyLineAngle <= t.maxBodyLineAngle || bodyLineAngle >= t.minFrontalBodyLineAngle
            if (!bodyIsAligned || hipDeviation > bodyLength * t.maxHipDeviation) {
                return@forEachIndexed
            }

            val previousValid = lastValidAt
            if (previousValid != null) {
                val delta = nowMs - previousValid
                if (delta > 0L) {
                    val maxTotalMs = DetectorConfigs.MAX_PLANK_DURATION_SECONDS * 1000L
                    elapsedMs = min(maxTotalMs, elapsedMs + min(delta, t.maxFrameGapMs))
                }
            }
            lastValidAt = nowMs
            isCorrect = true
            feedback = "Nice rep."
            return result(true)
        }

        pause()
        feedback = when {
            !hasVisibleBody -> lostTrackingLabel
            !hasVisibleSupport -> "Can't see hands."
            else -> "Get set."
        }
        return result(false)
    }

    private fun result(correct: Boolean): DetectorResult {
        return DetectorResult(
            count = count,
            state = if (correct) "holding" else "paused",
            feedback = feedback,
            elapsedMs = elapsedMs,
            isCorrect = correct
        )
    }
}
