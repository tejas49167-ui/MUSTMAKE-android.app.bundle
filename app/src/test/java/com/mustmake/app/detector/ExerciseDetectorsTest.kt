package com.mustmake.app.detector

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.tan

/**
 * Kotlin port of ../MUSTMAKE/frontend/tests/exercise-detectors.test.mjs covering all 10 exercises.
 */
class ExerciseDetectorsTest {

    private fun basePose(visibility: Double = 0.95): MutableList<PoseLandmark> {
        return MutableList(33) { PoseLandmark(0.5, 0.5, 0.0, visibility, visibility) }
    }

    private fun setPoints(
        landmarks: MutableList<PoseLandmark>,
        points: Map<Int, PoseLandmark>
    ): MutableList<PoseLandmark> {
        for ((index, pt) in points) {
            landmarks[index] = pt
        }
        return landmarks
    }

    private fun squatPose(angle: Int): List<PoseLandmark> {
        val landmarks = basePose()
        val hip = when (angle) {
            180 -> PoseLandmark(0.5, 0.35, 0.0, 0.95, 0.95)
            90 -> PoseLandmark(0.7, 0.55, 0.0, 0.95, 0.95)
            else -> PoseLandmark(0.65, 0.397, 0.0, 0.95, 0.95)
        }
        return setPoints(
            landmarks,
            mapOf(
                23 to hip,
                25 to PoseLandmark(0.5, 0.55, 0.0, 0.95, 0.95),
                27 to PoseLandmark(0.5, 0.75, 0.0, 0.95, 0.95)
            )
        )
    }

    private fun pushUpPose(angle: Int): List<PoseLandmark> {
        val landmarks = basePose()
        val shoulderDrop = max(0, 180 - angle) / 90.0 * 0.032
        fun armPoints(sx: Double, sy: Double, wx: Double, wy: Double): Triple<PoseLandmark, PoseLandmark, PoseLandmark> {
            val dx = wx - sx
            val dy = wy - sy
            val length = hypot(dx, dy)
            val height = length / (2.0 * tan(angle * PI / 360.0))
            return Triple(
                PoseLandmark(sx, sy, 0.0, 0.95, 0.95),
                PoseLandmark((sx + wx) / 2.0 - dy / length * height, (sy + wy) / 2.0 + dx / length * height, 0.0, 0.95, 0.95),
                PoseLandmark(wx, wy, 0.0, 0.95, 0.95)
            )
        }
        val (ls, le, lw) = armPoints(0.25, 0.45 + shoulderDrop, 0.65, 0.5)
        val (rs, re, rw) = armPoints(0.25, 0.5 + shoulderDrop, 0.65, 0.55)
        return setPoints(
            landmarks,
            mapOf(
                11 to ls, 13 to le, 15 to lw,
                12 to rs, 14 to re, 16 to rw,
                23 to PoseLandmark(0.55, 0.51, 0.0, 0.95, 0.95),
                24 to PoseLandmark(0.55, 0.56, 0.0, 0.95, 0.95),
                27 to PoseLandmark(0.85, 0.52, 0.0, 0.95, 0.95),
                28 to PoseLandmark(0.85, 0.57, 0.0, 0.95, 0.95)
            )
        )
    }

    private fun plankPose(hipY: Double = 0.5): List<PoseLandmark> {
        val landmarks = basePose()
        return setPoints(
            landmarks,
            mapOf(
                11 to PoseLandmark(0.2, 0.5, 0.0, 0.95, 0.95),
                13 to PoseLandmark(0.3, 0.55, 0.0, 0.95, 0.95),
                15 to PoseLandmark(0.4, 0.55, 0.0, 0.95, 0.95),
                23 to PoseLandmark(0.5, hipY, 0.0, 0.95, 0.95),
                27 to PoseLandmark(0.8, 0.5, 0.0, 0.95, 0.95),
                12 to PoseLandmark(0.2, 0.5, 0.0, 0.95, 0.95),
                14 to PoseLandmark(0.3, 0.55, 0.0, 0.95, 0.95),
                16 to PoseLandmark(0.4, 0.55, 0.0, 0.95, 0.95),
                24 to PoseLandmark(0.5, hipY, 0.0, 0.95, 0.95),
                28 to PoseLandmark(0.8, 0.5, 0.0, 0.95, 0.95)
            )
        )
    }

    private fun armExercisePose(slug: String, angle: Int): MutableList<PoseLandmark> {
        val landmarks = basePose()
        val sides = listOf(
            Triple(11, 13, 15) to (23 to 1.0),
            Triple(12, 14, 16) to (24 to -1.0)
        )
        for ((arm, hipDir) in sides) {
            val (sIdx, eIdx, wIdx) = arm
            val (hIdx, dir) = hipDir
            val shoulder = PoseLandmark(0.5 + dir * 0.045, 0.32, 0.0, 0.95, 0.95)
            val hip = PoseLandmark(shoulder.x, 0.62, 0.0, 0.95, 0.95)
            val rad = angle * PI / 180.0
            val elbow: PoseLandmark
            val wrist: PoseLandmark
            if (slug == "lateral-raises") {
                elbow = PoseLandmark(shoulder.x + dir * 0.2 * sin(rad), shoulder.y + 0.2 * cos(rad), 0.0, 0.95, 0.95)
                wrist = PoseLandmark(elbow.x + dir * 0.18 * sin(rad), elbow.y + 0.18 * cos(rad), 0.0, 0.95, 0.95)
            } else {
                elbow = PoseLandmark(shoulder.x, 0.52, 0.0, 0.95, 0.95)
                wrist = PoseLandmark(elbow.x + dir * 0.2 * sin(rad), elbow.y - 0.2 * cos(rad), 0.0, 0.95, 0.95)
            }
            landmarks[sIdx] = shoulder
            landmarks[eIdx] = elbow
            landmarks[wIdx] = wrist
            landmarks[hIdx] = hip
        }
        return landmarks
    }

    private fun jumpingJackPose(open: Boolean): List<PoseLandmark> {
        val landmarks = basePose()
        return setPoints(
            landmarks,
            mapOf(
                11 to PoseLandmark(0.42, 0.5, 0.0, 0.95, 0.95),
                12 to PoseLandmark(0.58, 0.5, 0.0, 0.95, 0.95),
                15 to PoseLandmark(0.18, if (open) 0.12 else 0.55, 0.0, 0.95, 0.95),
                16 to PoseLandmark(0.82, if (open) 0.12 else 0.55, 0.0, 0.95, 0.95),
                23 to PoseLandmark(0.46, 0.62, 0.0, 0.95, 0.95),
                24 to PoseLandmark(0.54, 0.62, 0.0, 0.95, 0.95),
                27 to PoseLandmark(if (open) 0.25 else 0.499, 0.9, 0.0, 0.95, 0.95),
                28 to PoseLandmark(if (open) 0.75 else 0.501, 0.9, 0.0, 0.95, 0.95)
            )
        )
    }

    private fun skippingRopePose(jumping: Boolean): List<PoseLandmark> {
        val landmarks = basePose()
        val hipY = if (jumping) 0.49 else 0.55
        return setPoints(
            landmarks,
            mapOf(
                11 to PoseLandmark(0.45, hipY - 0.2, 0.0, 0.95, 0.95),
                12 to PoseLandmark(0.55, hipY - 0.2, 0.0, 0.95, 0.95),
                23 to PoseLandmark(0.46, hipY, 0.0, 0.95, 0.95),
                24 to PoseLandmark(0.54, hipY, 0.0, 0.95, 0.95),
                25 to PoseLandmark(0.46, hipY + 0.13, 0.0, 0.95, 0.95),
                26 to PoseLandmark(0.54, hipY + 0.13, 0.0, 0.95, 0.95),
                27 to PoseLandmark(0.46, hipY + 0.26, 0.0, 0.95, 0.95),
                28 to PoseLandmark(0.54, hipY + 0.26, 0.0, 0.95, 0.95)
            )
        )
    }

    private fun feed(detector: ExerciseDetector, landmarks: List<PoseLandmark>, startMs: Long, frames: Int = 8) {
        for (frame in 0 until frames) {
            detector.update(landmarks, startMs + frame * 100L)
        }
    }

    @Test
    fun squatDetectorCountsFullCycleAndRejectsPartial() {
        val detector = SquatDetector()
        feed(detector, squatPose(180), 0)
        feed(detector, squatPose(140), 800)
        assertEquals(0, detector.count)
        feed(detector, squatPose(180), 1600)
        assertEquals(0, detector.count)

        feed(detector, squatPose(140), 2400)
        feed(detector, squatPose(90), 3200)
        assertEquals(0, detector.count)
        feed(detector, squatPose(140), 4000)
        feed(detector, squatPose(180), 4800)
        assertEquals(1, detector.count)
        feed(detector, squatPose(180), 5600)
        assertEquals(1, detector.count)
    }

    @Test
    fun pushUpDetectorCountsCompletedCycleOnceAndRejectsIncomplete() {
        val detector = PushUpDetector()
        feed(detector, pushUpPose(180), 0)
        feed(detector, pushUpPose(130), 800)
        feed(detector, pushUpPose(180), 1600)
        assertEquals(0, detector.count)

        feed(detector, pushUpPose(130), 2400)
        feed(detector, pushUpPose(90), 3200)
        feed(detector, pushUpPose(130), 4000)
        feed(detector, pushUpPose(180), 4800)
        assertEquals(1, detector.count)
    }

    @Test
    fun plankTimerAccruesOnlyWhileAlignedAndVisible() {
        val detector = PlankTimerDetector()
        detector.update(plankPose(), 0)
        detector.update(plankPose(), 110)
        assertEquals(110L, detector.elapsedMs)

        val badForm = detector.update(plankPose(0.68), 220)
        assertFalse(badForm.isCorrect)
        assertEquals(110L, detector.elapsedMs)

        detector.update(plankPose(), 330)
        detector.update(plankPose(), 440)
        assertEquals(220L, detector.elapsedMs)

        val lost = detector.update(null, 550)
        assertFalse(lost.isCorrect)
        detector.update(plankPose(), 660)
        assertEquals(220L, detector.elapsedMs)
        detector.update(plankPose(), 770)
        assertEquals(330L, detector.elapsedMs)
    }

    @Test
    fun plankTimerCapsAtSixMinutes() {
        val detector = PlankTimerDetector()
        for (frame in 0..721) {
            detector.update(plankPose(), frame * 500L)
        }
        assertEquals(360_000L, detector.elapsedMs)
        assertEquals(360, detector.count)
    }

    @Test
    fun armDetectorsCountFullRangeCycleInStrictAndForgivingModes() {
        val cases = listOf(
            "pull-ups" to listOf(170, 135, 75, 115, 170),
            "biceps-curls" to listOf(170, 140, 60, 85, 170),
            "triceps-extension" to listOf(50, 80, 165, 140, 50),
            "shoulder-press" to listOf(90, 110, 170, 150, 90),
            "lateral-raises" to listOf(10, 35, 120, 95, 10)
        )
        for (mode in listOf(DetectionMode.FORGIVING, DetectionMode.STRICT)) {
            for ((slug, sequence) in cases) {
                val detector = ExerciseArmDetector(slug, mode)
                var time = 0L
                for (angle in sequence + sequence.first()) {
                    feed(detector, armExercisePose(slug, angle), time, 7)
                    time += 700L
                }
                assertEquals("$slug ($mode) should count 1 rep", 1, detector.count)
            }
        }
    }

    @Test
    fun strictModeRespectsVisibilityFloor() {
        val strict = ExerciseArmDetector("biceps-curls", DetectionMode.STRICT)
        val forgiving = ExerciseArmDetector("biceps-curls", DetectionMode.FORGIVING)
        var time = 0L
        for (angle in listOf(170, 60, 170, 170)) {
            val lm = armExercisePose("biceps-curls", angle)
            for (idx in listOf(11, 13, 15, 12, 14, 16)) {
                lm[idx] = lm[idx].copy(visibility = 0.4, presence = 0.4)
            }
            feed(strict, lm, time, 7)
            feed(forgiving, lm, time, 7)
            time += 700L
        }
        assertEquals(0, strict.count)
        assertEquals(1, forgiving.count)
    }

    @Test
    fun jumpingJackDetectorRequiresOpenAndClosedCycle() {
        val strict = JumpingJackDetector(mode = DetectionMode.STRICT)
        feed(strict, jumpingJackPose(false), 0, 6)
        feed(strict, jumpingJackPose(true), 600, 6)
        feed(strict, jumpingJackPose(false), 1200, 6)
        assertEquals(1, strict.count)
    }

    @Test
    fun skippingRopeDetectorRequiresJumpAndLandingCycle() {
        val strict = SkippingRopeDetector(mode = DetectionMode.STRICT)
        var time = 0L
        for (jumping in listOf(false, true, false)) {
            feed(strict, skippingRopePose(jumping), time, 6)
            time += 600L
        }
        assertEquals(1, strict.count)
    }

    @Test
    fun factoryCoversAllTenAiExercises() {
        val aiSlugs = listOf(
            "push-ups", "pull-ups", "squats", "plank", "jumping-jacks",
            "skipping-rope", "biceps-curls", "shoulder-press",
            "lateral-raises", "triceps-extension"
        )
        for (slug in aiSlugs) {
            val detector = ExerciseDetectorFactory.create(slug, DetectionMode.STRICT)
            assertNotNull("$slug should have a detector", detector)
            assertTrue(detector is ExerciseDetector)
        }
        assertNull(ExerciseDetectorFactory.create("running"))
        assertNull(ExerciseDetectorFactory.create("walking"))
    }
}
