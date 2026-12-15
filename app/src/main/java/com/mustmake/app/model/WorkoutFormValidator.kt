package com.mustmake.app.model

import java.math.BigDecimal

/**
 * Validation helpers for AI-reviewed counts and MUSTMAKE manual workout entry fields.
 */
object WorkoutFormValidator {
    private val INTEGER_REGEX = Regex("""^-?\d+$""")
    private val DECIMAL_REGEX = Regex("""^-?(\d+(\.\d+)?|\.\d+)$""")
    private val MAX_UNBOUNDED_COUNT = BigDecimal(Int.MAX_VALUE)
    private val MAX_DURATION_MINUTES = BigDecimal("1440")

    fun validateReviewedValue(
        rawInput: String,
        exercise: ExerciseDefinition
    ): Pair<Int?, String> {
        val trimmed = rawInput.trim()
        val parsed = trimmed.toIntOrNull()
        val min = 1
        val max = exercise.maxReviewedValue
        if (trimmed.isEmpty() || parsed == null) {
            val unit = when {
                exercise.isPlank -> " sec"
                exercise.isJumpCount -> " jumps"
                else -> " reps"
            }
            return null to "$min–$max$unit."
        }
        if (parsed < min) {
            return null to "Cannot be zero."
        }
        if (parsed > max) {
            return null to if (exercise.isPlank) {
                "1–$max sec."
            } else {
                "Don't lie, enter truth."
            }
        }
        return parsed to ""
    }

    fun validateManualField(rawInput: String, spec: ManualFieldSpec): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return emptyOrFormatError(spec)
        }

        val minVal = BigDecimal(spec.min)
        val maxVal = spec.max?.let(::BigDecimal)

        return when (spec.inputType) {
            ManualFieldInputType.INTEGER -> {
                if (!INTEGER_REGEX.matches(trimmed)) {
                    return emptyOrFormatError(spec)
                }
                val parsed = trimmed.toBigDecimalOrNull() ?: return emptyOrFormatError(spec)
                if (minVal > BigDecimal.ZERO && parsed.compareTo(BigDecimal.ZERO) == 0) {
                    return "Cannot be zero."
                }
                if (parsed < minVal) {
                    return emptyOrFormatError(spec)
                }
                if (maxVal != null && parsed > maxVal) {
                    return if (spec.name == "reps") {
                        "Don't lie, enter truth."
                    } else {
                        emptyOrFormatError(spec)
                    }
                }
                if (maxVal == null && parsed > MAX_UNBOUNDED_COUNT) {
                    return "Enter a smaller count."
                }
                ""
            }

            ManualFieldInputType.DECIMAL -> {
                if (!DECIMAL_REGEX.matches(trimmed)) {
                    return emptyOrFormatError(spec)
                }
                val parsed = trimmed.toBigDecimalOrNull() ?: return emptyOrFormatError(spec)
                if (spec.name == "durationMinutes") {
                    if (parsed.compareTo(BigDecimal.ZERO) == 0) {
                        return "Cannot be zero."
                    }
                    if (parsed < minVal) {
                        return "At least ${spec.min} min."
                    }
                    if (parsed > MAX_DURATION_MINUTES) {
                        return "Enter up to 1440 min."
                    }
                    return ""
                }

                if (parsed < minVal || (maxVal != null && parsed > maxVal)) {
                    return "${spec.min}–${spec.max} kg."
                }
                val stepVal = BigDecimal(spec.step)
                if (parsed.remainder(stepVal).compareTo(BigDecimal.ZERO) != 0) {
                    return "Use ${spec.step} kg increments."
                }
                ""
            }
        }
    }

    fun validateManualForm(
        values: Map<String, String>,
        fields: List<ManualFieldSpec>
    ): Map<String, String> {
        return fields.associate { spec ->
            spec.name to validateManualField(values[spec.name].orEmpty(), spec)
        }
    }

    private fun emptyOrFormatError(spec: ManualFieldSpec): String {
        return when (spec.name) {
            "reps" -> "${spec.min}–${spec.max} reps."
            "sets" -> "${spec.min}–${spec.max} sets."
            "duration" -> "${spec.min}–${spec.max} sec."
            "amount" -> "Enter 1 or more jumps."
            "durationMinutes" -> "At least ${spec.min} min."
            "weight" -> "${spec.min}–${spec.max} kg."
            else -> if (spec.max != null) "${spec.min}–${spec.max}." else "At least ${spec.min}."
        }
    }
}
