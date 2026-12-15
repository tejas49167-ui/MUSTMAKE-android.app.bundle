package com.mustmake.app.model

import androidx.annotation.DrawableRes
import com.mustmake.app.R

/**
 * Metadata for an AI-monitored exercise defined in MUSTMAKE's exercise catalog.
 */
data class ExerciseDefinition(
    val slug: String,
    val name: String,
    @param:DrawableRes val imageRes: Int,
    val isPlank: Boolean = false,
    val isJumpCount: Boolean = false,
    val maxReviewedValue: Int = 150
) {
    val correctionFieldLabel: String
        get() = when {
            isPlank -> "Plank time (seconds)"
            isJumpCount -> "Jumps"
            else -> "Repetitions"
        }
}

object ExerciseCatalog {
    val exercises: List<ExerciseDefinition> = listOf(
        ExerciseDefinition(
            slug = "push-ups",
            name = "Push-ups",
            imageRes = R.drawable.pushups
        ),
        ExerciseDefinition(
            slug = "pull-ups",
            name = "Pull-ups",
            imageRes = R.drawable.pullups
        ),
        ExerciseDefinition(
            slug = "squats",
            name = "Squats",
            imageRes = R.drawable.squats
        ),
        ExerciseDefinition(
            slug = "plank",
            name = "Plank",
            imageRes = R.drawable.plank,
            isPlank = true,
            maxReviewedValue = 360
        ),
        ExerciseDefinition(
            slug = "jumping-jacks",
            name = "Jumping Jacks",
            imageRes = R.drawable.jummping_jacks
        ),
        ExerciseDefinition(
            slug = "skipping-rope",
            name = "Skipping Rope",
            imageRes = R.drawable.skipping,
            isJumpCount = true
        ),
        ExerciseDefinition(
            slug = "biceps-curls",
            name = "Biceps Curls",
            imageRes = R.drawable.dumbellcurls
        ),
        ExerciseDefinition(
            slug = "shoulder-press",
            name = "Shoulder Press",
            imageRes = R.drawable.shoulderpress
        ),
        ExerciseDefinition(
            slug = "lateral-raises",
            name = "Lateral Raises",
            imageRes = R.drawable.lateral_raises
        ),
        ExerciseDefinition(
            slug = "triceps-extension",
            name = "Triceps Extension",
            imageRes = R.drawable.triceps_extension
        )
    )
}
