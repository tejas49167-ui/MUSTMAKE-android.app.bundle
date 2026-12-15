package com.mustmake.app.detector

/**
 * Factory mapping each supported exercise slug to its detector state machine.
 */
object ExerciseDetectorFactory {
    fun create(
        slug: String,
        mode: DetectionMode = DetectionMode.STRICT,
        frontView: Boolean = false
    ): ExerciseDetector? {
        return when (slug) {
            "squats" -> SquatDetector(mode = mode)
            "push-ups" -> PushUpDetector(mode = mode, frontView = frontView)
            "plank" -> PlankTimerDetector(mode = mode)
            "jumping-jacks" -> JumpingJackDetector(mode = mode)
            "skipping-rope" -> SkippingRopeDetector(mode = mode)
            "pull-ups" -> if (frontView) {
                FrontPullUpDetector(mode = mode)
            } else {
                ExerciseArmDetector(slug, mode = mode)
            }
            "biceps-curls",
            "triceps-extension",
            "shoulder-press",
            "lateral-raises" -> ExerciseArmDetector(slug, mode = mode)
            else -> null
        }
    }
}
