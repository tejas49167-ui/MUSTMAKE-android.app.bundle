package com.mustmake.app.detector

data class DetectorResult(
    val count: Int,
    val state: String,
    val feedback: String,
    val angle: Double? = null,
    val elapsedMs: Long = 0L,
    val isCorrect: Boolean = false
)

interface ExerciseDetector {
    val count: Int
    val elapsedMs: Long
    val feedback: String

    fun reset(initialValue: Number = 0)
    fun update(landmarks: List<PoseLandmark>?, nowMs: Long): DetectorResult
    fun loseTracking(nowMs: Long? = null): Boolean
    fun pause()
}

/**
 * Base rep-counting hysteresis & grace-window state machine ported from detectors/base.mjs.
 */
abstract class RepDetector(
    protected val thresholds: DetectorThresholds,
    protected val initialLabel: String = "Get set.",
    protected val lostTrackingLabel: String = "Can't see u."
) : ExerciseDetector {

    override var count: Int = 0
        protected set
    override val elapsedMs: Long
        get() = 0L

    var state: String = "unknown"
        protected set
    var filteredAngle: Double? = null
        protected set
    override var feedback: String = initialLabel
        protected set

    private var lastRepAt: Long = Long.MIN_VALUE
    private var pendingState: String? = null
    private var pendingSince: Long = 0L
    private var lastSeenAt: Long? = null

    override fun reset(initialValue: Number) {
        count = initialValue.toInt().coerceAtLeast(0)
        lastRepAt = Long.MIN_VALUE
        resetMovement()
    }

    open fun resetMovement() {
        state = "unknown"
        filteredAngle = null
        pendingState = null
        pendingSince = 0L
        lastSeenAt = null
        feedback = initialLabel
    }

    override fun loseTracking(nowMs: Long?): Boolean {
        val graceMs = thresholds.maxLostFramesGraceMs
        val seenAt = lastSeenAt
        if (nowMs != null && seenAt != null && nowMs - seenAt <= graceMs && state != "unknown") {
            return false
        }
        state = "unknown"
        filteredAngle = null
        pendingState = null
        feedback = lostTrackingLabel
        return true
    }

    override fun pause() {
        // Rep detectors do not track elapsed interval timing.
    }

    protected fun resumeTracking(nowMs: Long) {
        val graceMs = thresholds.maxLostFramesGraceMs
        val seenAt = lastSeenAt
        if (seenAt != null && nowMs - seenAt > graceMs) {
            resetMovement()
        }
        lastSeenAt = nowMs
    }

    protected fun completeRep(nowMs: Long): Boolean {
        val minInterval = thresholds.minRepIntervalMs
        if (lastRepAt != Long.MIN_VALUE && nowMs - lastRepAt < minInterval) {
            return false
        }
        count += 1
        lastRepAt = nowMs
        feedback = "Nice rep."
        return true
    }

    protected fun holdTransition(
        nextState: String,
        nowMs: Long,
        durationMs: Long,
        onTransition: () -> Unit
    ): Boolean {
        if (durationMs <= 0L) {
            pendingState = null
            onTransition()
            return true
        }
        if (pendingState != nextState) {
            pendingState = nextState
            pendingSince = nowMs
            return false
        }
        if (nowMs - pendingSince < durationMs) {
            return false
        }
        pendingState = null
        onTransition()
        return true
    }

    protected fun clearPending() {
        pendingState = null
    }

    protected fun result(angle: Double?): DetectorResult {
        return DetectorResult(
            count = count,
            state = state,
            feedback = feedback,
            angle = angle
        )
    }
}
