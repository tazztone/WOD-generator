package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutConfigConstants
import kotlin.math.ceil

object ScalingEngine {
    private val RUN_IDS = setOf("run", "shuttle_run")
    private val TIME_BASED_IDS = setOf(
        "plank", "side_plank", "plank_shoulder_tap", "plank_reach", "copenhagen_plank", "wall_sit"
    )
    private val OTHER_FIXED_IDS = setOf("hswalk", "l_sit", "farmers_walk", "rope_climb", "wall_walk", "tgu")

    /** Distance, time, calorie, or fixed low-count moves; rep schemes (Ladder, Death By, buy-in counts) make no sense for them. */
    fun usesFixedPrescription(ex: Exercise): Boolean =
        ex.id in RUN_IDS || ex.id in TIME_BASED_IDS || (ex.id_g != null && ex.id_g in TIME_BASED_IDS) ||
            ex.id in OTHER_FIXED_IDS || (ex.equipment == "Machine" && ex.pattern == "Cardio")

    fun calculateBaseReps(exercise: Exercise, difficulty: String, duration: Int): RepValue {
        val isExtraLong = duration > WorkoutConfigConstants.DURATION_EXTRA_LONG
        val isExtreme = duration > WorkoutConfigConstants.DURATION_EXTREME
        val isShort = duration < WorkoutConfigConstants.DURATION_SHORT

        if (exercise.id in RUN_IDS) {
            val label = when {
                isExtreme -> WorkoutConfigConstants.RUN_EXTREME
                isExtraLong -> WorkoutConfigConstants.RUN_EXTRA_LONG
                isShort -> WorkoutConfigConstants.RUN_SHORT
                else -> WorkoutConfigConstants.RUN_DEFAULT
            }
            return RepValue.Label(label)
        }

        if (exercise.id in TIME_BASED_IDS || (exercise.id_g != null && exercise.id_g in TIME_BASED_IDS)) {
            return RepValue.Label("45s")
        }

        if (exercise.id in WorkoutConfigConstants.NON_CALORIE_MACHINE_IDS) {
            val label = when {
                isExtreme -> "100m"
                isExtraLong -> "60m"
                isShort -> "20m"
                else -> "40m"
            }
            return RepValue.Label(label)
        }

        if (exercise.equipment == "Machine" && exercise.pattern == "Cardio") {
            val reps = when {
                isExtreme -> WorkoutConfigConstants.MACHINE_REPS_EXTREME
                isExtraLong -> WorkoutConfigConstants.MACHINE_REPS_EXTRA_LONG
                isShort -> WorkoutConfigConstants.MACHINE_REPS_SHORT
                else -> WorkoutConfigConstants.MACHINE_REPS_DEFAULT
            }
            return RepValue.Count(reps)
        }

        var baseReps = WorkoutConfigConstants.DEFAULT_REPS
        if (exercise.intensity == "High") baseReps = WorkoutConfigConstants.INTENSITY_HIGH_REPS
        if (exercise.intensity == "VeryHigh") baseReps = WorkoutConfigConstants.INTENSITY_VERY_HIGH_REPS

        if (exercise.id == "rope_climb" || exercise.id == "wall_walk") return RepValue.Count(3)
        if (exercise.id == "tgu") return RepValue.Count(if (difficulty == "Beginner") 4 else 6)
        if (exercise.id == "farmers_walk") return RepValue.Label("50m")
        if (exercise.id == "hswalk") return RepValue.Label("50ft")
        if (exercise.id == "l_sit") return RepValue.Label("30s")

        if (exercise.id == "du" || exercise.id == "jumprope_crossover") baseReps = WorkoutConfigConstants.SPECIAL_DU_REPS
        if (exercise.id == "su") baseReps = WorkoutConfigConstants.SPECIAL_SU_REPS

        if (difficulty == "Beginner") {
            baseReps = ceil(baseReps * WorkoutConfigConstants.BEGINNER_MULTIPLIER).toInt()
            if (exercise.id in WorkoutConfigConstants.JUMP_ROPE_IDS) {
                baseReps = WorkoutConfigConstants.SPECIAL_BEGINNER_JUMP_REPS
            }
        }

        return RepValue.Count(baseReps)
    }

    fun getReps(exercise: Exercise, difficulty: String, format: String, duration: Int): RepValue {
        val strategy = StrategyFactory.getStrategy(format)
        val baseReps = calculateBaseReps(exercise, difficulty, duration)
        return strategy.scaleReps(baseReps, exercise, difficulty, duration)
    }

    fun getSubstitution(exerciseId: String, difficulty: String): String? {
        if (difficulty == "Rx") return null
        return WorkoutConfigConstants.SUBSTITUTIONS[difficulty]?.get(exerciseId)
    }

    fun scale(exercise: Exercise, config: WorkoutConfig, template: String): RepValue {
        val reps = getReps(exercise, config.difficulty, template, config.duration)
        return if (config.isPartner) reps.doubledIfNumeric() else reps
    }

    fun resolveExercise(
        exercise: Exercise,
        difficulty: String,
        exerciseMap: Map<String, Exercise>
    ): Exercise {
        val subId = getSubstitution(exercise.id, difficulty)
        if (subId != null) {
            exerciseMap[subId]?.let { return it }
        }
        return exercise
    }

    fun formatReps(reps: RepValue, exercise: Exercise?): String {
        if (reps is RepValue.Label) return reps.text
        val amount = (reps as RepValue.Count).amount
        if (exercise != null &&
            exercise.equipment == "Machine" &&
            exercise.pattern == "Cardio" &&
            exercise.id !in WorkoutConfigConstants.NON_CALORIE_MACHINE_IDS
        ) {
            return "$amount Cal"
        }
        return amount.toString()
    }
}
