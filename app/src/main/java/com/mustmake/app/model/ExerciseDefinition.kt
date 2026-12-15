package com.mustmake.app.model

import androidx.annotation.DrawableRes
import com.mustmake.app.R

enum class WorkoutMode(val label: String) {
    AI("AI Mode"),
    MANUAL("Manual Entry")
}

enum class ManualFieldInputType {
    INTEGER,
    DECIMAL
}

/**
 * Input field metadata for manual workout entry matching MUSTMAKE's exercise catalog.
 */
data class ManualFieldSpec(
    val name: String,
    val label: String,
    val inputType: ManualFieldInputType,
    val min: String,
    val max: String? = null,
    val step: String = "1"
)

private val REPS_FIELD = ManualFieldSpec(
    name = "reps",
    label = "Reps",
    inputType = ManualFieldInputType.INTEGER,
    min = "1",
    max = "150",
    step = "1"
)

private val SETS_FIELD = ManualFieldSpec(
    name = "sets",
    label = "Sets",
    inputType = ManualFieldInputType.INTEGER,
    min = "1",
    max = "10",
    step = "1"
)

private val WEIGHT_FIELD = ManualFieldSpec(
    name = "weight",
    label = "Weight per hand (kg)",
    inputType = ManualFieldInputType.DECIMAL,
    min = "0",
    max = "60",
    step = "0.5"
)

private val PLANK_DURATION_FIELD = ManualFieldSpec(
    name = "duration",
    label = "Duration (seconds)",
    inputType = ManualFieldInputType.INTEGER,
    min = "1",
    max = "360",
    step = "1"
)

private val JUMPS_FIELD = ManualFieldSpec(
    name = "amount",
    label = "Jumps",
    inputType = ManualFieldInputType.INTEGER,
    min = "1",
    max = null,
    step = "1"
)

private val DURATION_MINUTES_FIELD = ManualFieldSpec(
    name = "durationMinutes",
    label = "Duration (minutes)",
    inputType = ManualFieldInputType.DECIMAL,
    min = "0.1",
    max = null,
    step = "0.1"
)

private val SETS_REPS_FIELDS = listOf(REPS_FIELD, SETS_FIELD)
private val WEIGHTED_SETS_REPS_FIELDS = listOf(WEIGHT_FIELD, REPS_FIELD, SETS_FIELD)

/**
 * Metadata for an exercise defined in MUSTMAKE's exercise catalog.
 */
data class ExerciseDefinition(
    val slug: String,
    val name: String,
    @param:DrawableRes val imageRes: Int,
    val isPlank: Boolean = false,
    val isJumpCount: Boolean = false,
    val maxReviewedValue: Int = 150,
    val manualFields: List<ManualFieldSpec> = SETS_REPS_FIELDS,
    val availableModes: List<WorkoutMode> = listOf(WorkoutMode.AI, WorkoutMode.MANUAL)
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
            imageRes = R.drawable.pushups,
            manualFields = SETS_REPS_FIELDS
        ),
        ExerciseDefinition(
            slug = "pull-ups",
            name = "Pull-ups",
            imageRes = R.drawable.pullups,
            manualFields = SETS_REPS_FIELDS
        ),
        ExerciseDefinition(
            slug = "squats",
            name = "Squats",
            imageRes = R.drawable.squats,
            manualFields = SETS_REPS_FIELDS
        ),
        ExerciseDefinition(
            slug = "plank",
            name = "Plank",
            imageRes = R.drawable.plank,
            isPlank = true,
            maxReviewedValue = 360,
            manualFields = listOf(PLANK_DURATION_FIELD)
        ),
        ExerciseDefinition(
            slug = "jumping-jacks",
            name = "Jumping Jacks",
            imageRes = R.drawable.jummping_jacks,
            manualFields = SETS_REPS_FIELDS
        ),
        ExerciseDefinition(
            slug = "skipping-rope",
            name = "Skipping Rope",
            imageRes = R.drawable.skipping,
            isJumpCount = true,
            manualFields = listOf(JUMPS_FIELD, DURATION_MINUTES_FIELD)
        ),
        ExerciseDefinition(
            slug = "biceps-curls",
            name = "Biceps Curls",
            imageRes = R.drawable.dumbellcurls,
            manualFields = WEIGHTED_SETS_REPS_FIELDS
        ),
        ExerciseDefinition(
            slug = "shoulder-press",
            name = "Shoulder Press",
            imageRes = R.drawable.shoulderpress,
            manualFields = WEIGHTED_SETS_REPS_FIELDS
        ),
        ExerciseDefinition(
            slug = "lateral-raises",
            name = "Lateral Raises",
            imageRes = R.drawable.lateral_raises,
            manualFields = WEIGHTED_SETS_REPS_FIELDS
        ),
        ExerciseDefinition(
            slug = "triceps-extension",
            name = "Triceps Extension",
            imageRes = R.drawable.triceps_extension,
            manualFields = WEIGHTED_SETS_REPS_FIELDS
        )
    )
}
