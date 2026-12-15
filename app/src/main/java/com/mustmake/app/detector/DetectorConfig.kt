package com.mustmake.app.detector

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.math.sign

enum class DetectionMode {
    STRICT,
    FORGIVING
}

data class ModeConfig(
    val visibilityFloor: Double,
    val rangeFraction: Double,
    val phaseHoldMs: Long,
    val trackingGraceMs: Long,
    val movementScale: Double
)

data class LandmarkRequirements(
    val side: List<List<Int>> = emptyList(),
    val front: List<List<Int>> = emptyList(),
    val any: List<List<Int>> = emptyList()
)

data class DetectorThresholds(
    val mode: DetectionMode = DetectionMode.FORGIVING,
    val visibility: Double = 0.35,
    val bottomHoldMs: Long = 0L,
    val maxLostFramesGraceMs: Long = 450L,
    val maxFrameGapMs: Long = 450L,
    val movementScale: Double = 1.0,
    val settleMs: Long = 0L,
    val establishMs: Long = 120L,
    val returnMs: Long = 0L,
    val minRepIntervalMs: Long = 550L,
    // Squat
    val standing: Double = 0.0,
    val descending: Double = 0.0,
    val ascending: Double = 0.0,
    // Push-up
    val starting: Double = 0.0,
    val lowering: Double = 0.0,
    val returning: Double = 0.0,
    val minShoulderDropRatio: Double = 0.0,
    val maxSideAngleDifference: Double = 35.0,
    // Shared bottom
    val bottom: Double = 0.0,
    // Arm cycle
    val start: Double = 0.0,
    val active: Double = 0.0,
    val returnAngle: Double = 0.0,
    val minShoulderRiseRatio: Double = 0.0,
    val name: String = "",
    // Jumping jacks
    val armsDownMax: Double = 0.0,
    val armsUpMin: Double = 0.0,
    val feetClosedMax: Double = 0.0,
    val feetOpenMin: Double = 0.0,
    // Skipping rope
    val minFootClearance: Double = 0.0,
    val landingTolerance: Double = 0.0,
    // Plank
    val maxBodyLineAngle: Double = 0.0,
    val minFrontalBodyLineAngle: Double = 0.0,
    val maxHipDeviation: Double = 0.0,
    val minBodyLength: Double = 0.0,
    val minSupportArmAngle: Double = 0.0
)

/**
 * Exact thresholds, mode scaling, and landmark requirements ported from detectors/base.mjs,
 * detectors/cardio.mjs, and exercise-limits.mjs.
 */
object DetectorConfigs {
    const val MAX_PLANK_DURATION_SECONDS = 360
    const val DEFAULT_LOST_GRACE_MS = 450L
    const val DEFAULT_MIN_REP_INTERVAL_MS = 550L

    val DETECTION_MODE_CONFIG: Map<DetectionMode, ModeConfig> = mapOf(
        DetectionMode.STRICT to ModeConfig(
            visibilityFloor = 0.45,
            rangeFraction = 0.1,
            phaseHoldMs = 100L,
            trackingGraceMs = 220L,
            movementScale = 1.1
        ),
        DetectionMode.FORGIVING to ModeConfig(
            visibilityFloor = 0.0,
            rangeFraction = 0.1,
            phaseHoldMs = 0L,
            trackingGraceMs = 500L,
            movementScale = 0.9
        )
    )

    val EXERCISE_LANDMARK_REQUIREMENTS: Map<String, LandmarkRequirements> = mapOf(
        "squats" to LandmarkRequirements(
            side = listOf(listOf(23, 25, 27), listOf(24, 26, 28))
        ),
        "push-ups" to LandmarkRequirements(
            side = listOf(listOf(11, 13, 15), listOf(12, 14, 16)),
            front = listOf(listOf(11, 13, 15, 12, 14, 16))
        ),
        "pull-ups" to LandmarkRequirements(
            side = listOf(listOf(11, 13, 15), listOf(12, 14, 16)),
            front = listOf(listOf(11, 13, 15, 12, 14, 16))
        ),
        "biceps-curls" to LandmarkRequirements(
            side = listOf(listOf(11, 13, 15), listOf(12, 14, 16))
        ),
        "triceps-extension" to LandmarkRequirements(
            side = listOf(listOf(11, 13, 15), listOf(12, 14, 16))
        ),
        "shoulder-press" to LandmarkRequirements(
            side = listOf(listOf(11, 13, 15), listOf(12, 14, 16))
        ),
        "lateral-raises" to LandmarkRequirements(
            side = listOf(listOf(11, 13, 23), listOf(12, 14, 24))
        ),
        "jumping-jacks" to LandmarkRequirements(
            any = listOf(listOf(11, 12, 15, 16, 23, 24, 27, 28))
        ),
        "skipping-rope" to LandmarkRequirements(
            any = listOf(listOf(11, 12, 23, 24, 25, 26, 27, 28))
        ),
        "plank" to LandmarkRequirements(
            side = listOf(listOf(11, 13, 15, 23, 27), listOf(12, 14, 16, 24, 28)),
            front = listOf(listOf(11, 13, 15, 23, 27, 12, 14, 16, 24, 28))
        )
    )

    val SQUAT_THRESHOLDS = DetectorThresholds(
        visibility = 0.35,
        standing = 150.0,
        descending = 140.0,
        bottom = 115.0,
        ascending = 125.0,
        settleMs = 0L,
        establishMs = 150L,
        returnMs = 0L,
        minRepIntervalMs = 600L
    )

    val PUSH_UP_THRESHOLDS = DetectorThresholds(
        visibility = 0.3,
        starting = 140.0,
        lowering = 128.0,
        bottom = 115.0,
        returning = 125.0,
        minShoulderDropRatio = 0.05,
        settleMs = 0L,
        establishMs = 120L,
        returnMs = 0L,
        maxLostFramesGraceMs = 500L,
        maxSideAngleDifference = 35.0,
        minRepIntervalMs = 550L
    )

    val PLANK_THRESHOLDS = DetectorThresholds(
        visibility = 0.35,
        maxBodyLineAngle = 60.0,
        minFrontalBodyLineAngle = 75.0,
        maxHipDeviation = 0.24,
        minBodyLength = 0.18,
        minSupportArmAngle = 45.0,
        maxFrameGapMs = 500L
    )

    val JUMPING_JACK_THRESHOLDS = DetectorThresholds(
        visibility = 0.35,
        armsDownMax = 0.48,
        armsUpMin = 0.58,
        feetClosedMax = 0.85,
        feetOpenMin = 0.92,
        settleMs = 0L,
        establishMs = 120L,
        returnMs = 0L,
        minRepIntervalMs = 320L
    )

    val SKIPPING_ROPE_THRESHOLDS = DetectorThresholds(
        visibility = 0.35,
        minFootClearance = 0.04,
        landingTolerance = 0.018,
        settleMs = 0L,
        establishMs = 120L,
        returnMs = 0L,
        minRepIntervalMs = 240L
    )

    val EXERCISE_THRESHOLDS: Map<String, DetectorThresholds> = mapOf(
        "pull-ups" to DetectorThresholds(
            visibility = 0.35,
            start = 140.0,
            active = 130.0,
            bottom = 108.0,
            returnAngle = 128.0,
            settleMs = 0L,
            establishMs = 120L,
            returnMs = 0L,
            minRepIntervalMs = 600L,
            maxSideAngleDifference = 35.0,
            minShoulderRiseRatio = 0.05,
            name = "pull-up"
        ),
        "biceps-curls" to DetectorThresholds(
            visibility = 0.3,
            start = 132.0,
            active = 122.0,
            bottom = 108.0,
            returnAngle = 120.0,
            settleMs = 0L,
            establishMs = 100L,
            returnMs = 0L,
            minRepIntervalMs = 500L,
            name = "biceps curl"
        ),
        "triceps-extension" to DetectorThresholds(
            visibility = 0.3,
            start = 85.0,
            active = 98.0,
            bottom = 130.0,
            returnAngle = 112.0,
            settleMs = 0L,
            establishMs = 100L,
            returnMs = 0L,
            minRepIntervalMs = 500L,
            name = "triceps extension"
        ),
        "shoulder-press" to DetectorThresholds(
            visibility = 0.3,
            start = 110.0,
            active = 118.0,
            bottom = 136.0,
            returnAngle = 120.0,
            settleMs = 0L,
            establishMs = 100L,
            returnMs = 0L,
            minRepIntervalMs = 550L,
            name = "shoulder press"
        ),
        "lateral-raises" to DetectorThresholds(
            visibility = 0.35,
            start = 38.0,
            active = 48.0,
            bottom = 72.0,
            returnAngle = 52.0,
            settleMs = 0L,
            establishMs = 120L,
            returnMs = 0L,
            minRepIntervalMs = 550L,
            name = "lateral raise"
        )
    )

    fun visibleRequirement(
        landmarks: List<PoseLandmark>?,
        indexes: List<List<Int>>,
        threshold: Double
    ): Boolean {
        if (landmarks == null) return false
        return indexes.any { group ->
            group.all { index ->
                index in landmarks.indices && Geometry.visible(landmarks[index], threshold)
            }
        }
    }

    fun detectionThresholds(
        thresholds: DetectorThresholds,
        mode: DetectionMode,
        startKey: String? = null
    ): DetectorThresholds {
        val config = DETECTION_MODE_CONFIG.getValue(mode)
        val direction = if (mode == DetectionMode.STRICT) 1.0 else -1.0

        var armsUpMin = thresholds.armsUpMin
        var armsDownMax = thresholds.armsDownMax
        if (thresholds.armsUpMin > 0.0 || thresholds.armsDownMax > 0.0) {
            val adj = abs(thresholds.armsUpMin - thresholds.armsDownMax) * config.rangeFraction * direction
            armsUpMin += adj
            armsDownMax -= adj
        }

        var feetOpenMin = thresholds.feetOpenMin
        var feetClosedMax = thresholds.feetClosedMax
        if (thresholds.feetOpenMin > 0.0 || thresholds.feetClosedMax > 0.0) {
            val adj = abs(thresholds.feetOpenMin - thresholds.feetClosedMax) * config.rangeFraction * direction
            feetOpenMin += adj
            feetClosedMax -= adj
        }

        var minFootClearance = thresholds.minFootClearance
        var landingTolerance = thresholds.landingTolerance
        if (thresholds.minFootClearance > 0.0) {
            minFootClearance *= config.movementScale
            landingTolerance /= config.movementScale
        }

        var maxBodyLineAngle = thresholds.maxBodyLineAngle
        var minFrontalBodyLineAngle = thresholds.minFrontalBodyLineAngle
        var maxHipDeviation = thresholds.maxHipDeviation
        var minSupportArmAngle = thresholds.minSupportArmAngle
        if (thresholds.maxBodyLineAngle > 0.0) {
            val modeDirection = if (mode == DetectionMode.STRICT) -1.0 else 1.0
            maxBodyLineAngle *= 1.0 + config.rangeFraction * modeDirection
            minFrontalBodyLineAngle += (90.0 - thresholds.minFrontalBodyLineAngle) * config.rangeFraction * direction
            maxHipDeviation *= config.movementScale
            minSupportArmAngle *= config.movementScale
        }

        var standing = thresholds.standing
        var starting = thresholds.starting
        var start = thresholds.start
        var bottom = thresholds.bottom

        when (startKey) {
            "standing" -> {
                val sd = sign(thresholds.standing - thresholds.bottom)
                val adj = abs(thresholds.standing - thresholds.bottom) * config.rangeFraction * direction
                standing = thresholds.standing + sd * adj
                bottom = thresholds.bottom - sd * adj
            }
            "starting" -> {
                val sd = sign(thresholds.starting - thresholds.bottom)
                val adj = abs(thresholds.starting - thresholds.bottom) * config.rangeFraction * direction
                starting = thresholds.starting + sd * adj
                bottom = thresholds.bottom - sd * adj
            }
            "start" -> {
                val sd = sign(thresholds.start - thresholds.bottom)
                val adj = abs(thresholds.start - thresholds.bottom) * config.rangeFraction * direction
                start = thresholds.start + sd * adj
                bottom = thresholds.bottom - sd * adj
            }
        }

        return thresholds.copy(
            mode = mode,
            visibility = maxOf(thresholds.visibility, config.visibilityFloor),
            bottomHoldMs = config.phaseHoldMs,
            maxLostFramesGraceMs = config.trackingGraceMs,
            maxFrameGapMs = min(thresholds.maxFrameGapMs, config.trackingGraceMs),
            movementScale = config.movementScale,
            minRepIntervalMs = (thresholds.minRepIntervalMs * config.movementScale).roundToLong(),
            armsUpMin = armsUpMin,
            armsDownMax = armsDownMax,
            feetOpenMin = feetOpenMin,
            feetClosedMax = feetClosedMax,
            minFootClearance = minFootClearance,
            landingTolerance = landingTolerance,
            maxBodyLineAngle = maxBodyLineAngle,
            minFrontalBodyLineAngle = minFrontalBodyLineAngle,
            maxHipDeviation = maxHipDeviation,
            minSupportArmAngle = minSupportArmAngle,
            standing = standing,
            starting = starting,
            start = start,
            bottom = bottom
        )
    }
}
