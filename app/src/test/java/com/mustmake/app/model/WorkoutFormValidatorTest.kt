package com.mustmake.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutFormValidatorTest {

    private fun exerciseBySlug(slug: String): ExerciseDefinition {
        return ExerciseCatalog.exercises.first { it.slug == slug }
    }

    @Test
    fun allCatalogExercisesSupportAiAndManualModesWithExpectedFields() {
        assertEquals(10, ExerciseCatalog.exercises.size)
        for (exercise in ExerciseCatalog.exercises) {
            assertEquals(
                listOf(WorkoutMode.AI, WorkoutMode.MANUAL),
                exercise.availableModes
            )
        }

        for (slug in listOf("push-ups", "pull-ups", "squats", "jumping-jacks")) {
            assertEquals(
                listOf("reps", "sets"),
                exerciseBySlug(slug).manualFields.map { it.name }
            )
        }

        assertEquals(
            listOf("duration"),
            exerciseBySlug("plank").manualFields.map { it.name }
        )

        assertEquals(
            listOf("amount", "durationMinutes"),
            exerciseBySlug("skipping-rope").manualFields.map { it.name }
        )

        for (slug in listOf("biceps-curls", "shoulder-press", "lateral-raises", "triceps-extension")) {
            assertEquals(
                listOf("weight", "reps", "sets"),
                exerciseBySlug(slug).manualFields.map { it.name }
            )
        }
    }

    @Test
    fun validatesSetsAndRepsFields() {
        val pushUps = exerciseBySlug("push-ups")
        val reps = pushUps.manualFields[0]
        val sets = pushUps.manualFields[1]

        assertEquals("1–150 reps.", WorkoutFormValidator.validateManualField("", reps))
        assertEquals("Cannot be zero.", WorkoutFormValidator.validateManualField("0", reps))
        assertEquals("1–150 reps.", WorkoutFormValidator.validateManualField("1.5", reps))
        assertEquals("Don't lie, enter truth.", WorkoutFormValidator.validateManualField("151", reps))
        assertEquals("", WorkoutFormValidator.validateManualField("1", reps))
        assertEquals("", WorkoutFormValidator.validateManualField("150", reps))

        assertEquals("1–10 sets.", WorkoutFormValidator.validateManualField("", sets))
        assertEquals("Cannot be zero.", WorkoutFormValidator.validateManualField("0", sets))
        assertEquals("1–10 sets.", WorkoutFormValidator.validateManualField("11", sets))
        assertEquals("", WorkoutFormValidator.validateManualField("3", sets))
    }

    @Test
    fun validatesPlankDurationField() {
        val duration = exerciseBySlug("plank").manualFields.single()

        assertEquals("1–360 sec.", WorkoutFormValidator.validateManualField("", duration))
        assertEquals("Cannot be zero.", WorkoutFormValidator.validateManualField("0", duration))
        assertEquals("1–360 sec.", WorkoutFormValidator.validateManualField("361", duration))
        assertEquals("", WorkoutFormValidator.validateManualField("60", duration))
        assertEquals("", WorkoutFormValidator.validateManualField("360", duration))
    }

    @Test
    fun validatesSkippingRopeFields() {
        val rope = exerciseBySlug("skipping-rope")
        val jumps = rope.manualFields[0]
        val minutes = rope.manualFields[1]

        assertEquals("Enter 1 or more jumps.", WorkoutFormValidator.validateManualField("", jumps))
        assertEquals("Cannot be zero.", WorkoutFormValidator.validateManualField("0", jumps))
        assertEquals("Enter 1 or more jumps.", WorkoutFormValidator.validateManualField("-5", jumps))
        assertEquals("Enter a smaller count.", WorkoutFormValidator.validateManualField("999999999999", jumps))
        assertEquals("", WorkoutFormValidator.validateManualField("250", jumps))

        assertEquals("At least 0.1 min.", WorkoutFormValidator.validateManualField("", minutes))
        assertEquals("Cannot be zero.", WorkoutFormValidator.validateManualField("0", minutes))
        assertEquals("At least 0.1 min.", WorkoutFormValidator.validateManualField("0.05", minutes))
        assertEquals("Enter up to 1440 min.", WorkoutFormValidator.validateManualField("1441", minutes))
        assertEquals("", WorkoutFormValidator.validateManualField("0.1", minutes))
        assertEquals("", WorkoutFormValidator.validateManualField(".5", minutes))
        assertEquals("", WorkoutFormValidator.validateManualField("2.5", minutes))
    }

    @Test
    fun validatesDumbbellWeightInHalfKgIncrements() {
        val curls = exerciseBySlug("biceps-curls")
        val weight = curls.manualFields[0]

        assertEquals("0–60 kg.", WorkoutFormValidator.validateManualField("", weight))
        assertEquals("0–60 kg.", WorkoutFormValidator.validateManualField("-0.5", weight))
        assertEquals("0–60 kg.", WorkoutFormValidator.validateManualField("60.5", weight))
        assertEquals("Use 0.5 kg increments.", WorkoutFormValidator.validateManualField("12.3", weight))
        assertEquals("", WorkoutFormValidator.validateManualField("0", weight))
        assertEquals("", WorkoutFormValidator.validateManualField("7.5", weight))
        assertEquals("", WorkoutFormValidator.validateManualField("60.0", weight))

        val formErrors = WorkoutFormValidator.validateManualForm(
            values = mapOf("weight" to "10", "reps" to "12", "sets" to "4"),
            fields = curls.manualFields
        )
        assertTrue(formErrors.values.all { it.isEmpty() })
    }

    @Test
    fun validatesAiReviewedValues() {
        val squats = exerciseBySlug("squats")
        assertEquals(null to "Cannot be zero.", WorkoutFormValidator.validateReviewedValue("0", squats))
        assertEquals(null to "Don't lie, enter truth.", WorkoutFormValidator.validateReviewedValue("151", squats))
        assertEquals(25 to "", WorkoutFormValidator.validateReviewedValue("25", squats))

        val plank = exerciseBySlug("plank")
        assertEquals(null to "1–360 sec.", WorkoutFormValidator.validateReviewedValue("361", plank))
        assertEquals(120 to "", WorkoutFormValidator.validateReviewedValue("120", plank))

        val rope = exerciseBySlug("skipping-rope")
        val (invalidRope, ropeErr) = WorkoutFormValidator.validateReviewedValue("", rope)
        assertNull(invalidRope)
        assertEquals("1–150 jumps.", ropeErr)
    }
}
