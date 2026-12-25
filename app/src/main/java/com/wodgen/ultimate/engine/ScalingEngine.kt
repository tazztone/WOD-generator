package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutConfigConstants
import com.wodgen.ultimate.data.WorkoutExercise
import kotlin.math.ceil

object ScalingEngine {
    private val RUN_IDS = setOf("run", "shuttle_run")
    private val TIME_BASED_IDS = setOf(
        "plank", "side_plank", "plank_shoulder_tap", "plank_reach", "copenhagen_plank", "wall_sit", "stair_climb"
    )
    private val OTHER_FIXED_IDS = setOf("hswalk", "l_sit", "farmers_walk", "bear_crawl", "rope_climb", "wall_walk", "tgu")
    private val FAST_REP_IDS = setOf(
        "jumping_jack", "high_knees", "butt_kicks", "flutter_kick", "mtn_climber",
        "pogo_jump", "lateral_hop", "bicycle_crunch", "russian_twist"
    )
    private val LEADING_DIGITS = Regex("^(\\d+)")

    /** Distance, time, calorie, or fixed low-count moves; rep schemes (Ladder, Death By, buy-in counts) make no sense for them. */
    fun usesFixedPrescription(ex: Exercise): Boolean =
        ex.id in RUN_IDS || ex.id in TIME_BASED_IDS || (ex.id_g != null && ex.id_g in TIME_BASED_IDS) ||
            ex.id in OTHER_FIXED_IDS || ex.id in WorkoutConfigConstants.NON_CALORIE_MACHINE_IDS ||
            (ex.equipment == "Machine" && ex.pattern == "Cardio")

    fun isCalorieMachine(ex: Exercise?): Boolean =
        ex != null && ex.equipment == "Machine" && ex.pattern == "Cardio" &&
            ex.id !in WorkoutConfigConstants.NON_CALORIE_MACHINE_IDS

    fun difficultyPaceFactor(difficulty: String): Double = when (difficulty) {
        "Beginner" -> 1.25
        "Scaled" -> 1.12
        else -> 1.0
    }

    /** Estimated solo seconds per single rep/calorie at Rx pace (before difficulty pace factor). */
    fun secondsPerUnit(ex: Exercise): Double = when {
        ex.id == "tgu" -> 16.0
        ex.id == "rope_climb" || ex.id == "wall_walk" -> 14.0
        ex.id == "inchworm" -> 6.0
        ex.id in setOf("cluster", "devil_press", "bmu", "rmu") -> 5.5
        ex.id in setOf(
            "thruster_bb", "db_thruster", "snatch_bb", "clean_bb", "hspu",
            "pistol", "dragon_flag", "bbjo", "burpee_broad_jump", "oh_lunge_db", "ohs_bb"
        ) -> 4.2
        ex.id == "burpee" -> 3.8
        ex.id in WorkoutConfigConstants.JUMP_ROPE_IDS -> 0.75
        ex.id in FAST_REP_IDS -> 0.9
        isCalorieMachine(ex) -> 3.2
        ex.intensity == "VeryHigh" -> 4.2
        ex.intensity == "High" -> 2.8
        ex.intensity == "Medium" -> 2.1
        else -> 1.5
    }

    /** Estimated seconds to perform a single movement prescription (excluding transition). */
    fun estimateWorkSeconds(
        ex: Exercise,
        reps: RepValue,
        difficulty: String,
        isPartner: Boolean = false
    ): Double {
        val pace = difficultyPaceFactor(difficulty)
        val rawSeconds = when (reps) {
            is RepValue.Count -> reps.amount * secondsPerUnit(ex) * pace
            is RepValue.Label -> {
                val text = reps.text.trim()
                val num = LEADING_DIGITS.find(text)?.groupValues?.get(1)?.toDoubleOrNull()
                when {
                    text.equals("Max", ignoreCase = true) -> 20.0
                    text.endsWith("s") && num != null -> num
                    text.endsWith("m") && num != null -> {
                        val perMeter = when (ex.id) {
                            "run", "shuttle_run" -> 0.28
                            "sled_drag", "sled_push" -> 1.1
                            "farmers_walk" -> 0.7
                            "bear_crawl" -> 1.4
                            else -> 0.5
                        }
                        num * perMeter * pace
                    }
                    text.endsWith("ft") && num != null -> {
                        val perFoot = if (ex.id == "hswalk") 1.1 else 0.5
                        num * perFoot * pace
                    }
                    else -> 25.0
                }
            }
        }
        return if (isPartner) rawSeconds / 1.85 else rawSeconds
    }

    fun estimateSlotSeconds(
        slot: WorkoutExercise,
        difficulty: String,
        isPartner: Boolean = false
    ): Double = estimateWorkSeconds(slot.exercise, slot.reps, difficulty, isPartner) + 5.0

    fun calculateBaseReps(exercise: Exercise, difficulty: String, duration: Int): RepValue {
        val isExtraLong = duration > WorkoutConfigConstants.DURATION_EXTRA_LONG
        val isExtreme = duration > WorkoutConfigConstants.DURATION_EXTREME
        val isShort = duration < WorkoutConfigConstants.DURATION_SHORT

        if (exercise.id in RUN_IDS) {
            val label = when {
                difficulty == "Beginner" -> when {
                    isExtreme -> "600m"
                    isExtraLong -> "400m"
                    isShort -> "150m"
                    else -> "200m"
                }
                isExtreme -> WorkoutConfigConstants.RUN_EXTREME
                isExtraLong -> WorkoutConfigConstants.RUN_EXTRA_LONG
                isShort -> WorkoutConfigConstants.RUN_SHORT
                else -> WorkoutConfigConstants.RUN_DEFAULT
            }
            return RepValue.Label(label)
        }

        if (exercise.id in TIME_BASED_IDS || (exercise.id_g != null && exercise.id_g in TIME_BASED_IDS)) {
            val secs = when (difficulty) {
                "Beginner" -> "30s"
                "Scaled" -> "40s"
                else -> "45s"
            }
            return RepValue.Label(secs)
        }

        if (exercise.id == "bear_crawl") {
            val dist = when {
                difficulty == "Beginner" -> if (isShort) "10m" else "15m"
                isShort -> "15m"
                isExtraLong -> "30m"
                else -> "20m"
            }
            return RepValue.Label(dist)
        }

        if (exercise.id in WorkoutConfigConstants.NON_CALORIE_MACHINE_IDS) {
            val label = when {
                difficulty == "Beginner" -> when {
                    isExtreme -> "60m"
                    isExtraLong -> "40m"
                    isShort -> "15m"
                    else -> "25m"
                }
                isExtreme -> "100m"
                isExtraLong -> "60m"
                isShort -> "20m"
                else -> "40m"
            }
            return RepValue.Label(label)
        }

        if (isCalorieMachine(exercise)) {
            val baseCal = when {
                isExtreme -> WorkoutConfigConstants.MACHINE_REPS_EXTREME
                isExtraLong -> WorkoutConfigConstants.MACHINE_REPS_EXTRA_LONG
                isShort -> WorkoutConfigConstants.MACHINE_REPS_SHORT
                else -> WorkoutConfigConstants.MACHINE_REPS_DEFAULT
            }
            val scaledCal = when (difficulty) {
                "Beginner" -> ceil(baseCal * WorkoutConfigConstants.BEGINNER_MULTIPLIER).toInt()
                "Scaled" -> ceil(baseCal * WorkoutConfigConstants.SCALED_MULTIPLIER).toInt()
                else -> baseCal
            }
            return RepValue.Count(scaledCal)
        }

        if (exercise.id == "rope_climb" || exercise.id == "wall_walk") {
            return RepValue.Count(if (difficulty == "Rx") 3 else 2)
        }
        if (exercise.id == "tgu") {
            return RepValue.Count(if (difficulty == "Rx") 6 else 4)
        }
        if (exercise.id == "farmers_walk") {
            return RepValue.Label(if (difficulty == "Beginner") "30m" else "50m")
        }
        if (exercise.id == "hswalk") return RepValue.Label("50ft")
        if (exercise.id == "l_sit") {
            return RepValue.Label(
                when (difficulty) {
                    "Beginner" -> "15s"
                    "Scaled" -> "20s"
                    else -> "30s"
                }
            )
        }

        var baseReps = when {
            exercise.id == "inchworm" -> 8
            exercise.id == "du" || exercise.id == "jumprope_crossover" -> WorkoutConfigConstants.SPECIAL_DU_REPS
            exercise.id == "su" -> WorkoutConfigConstants.SPECIAL_SU_REPS
            exercise.intensity == "VeryHigh" -> WorkoutConfigConstants.INTENSITY_VERY_HIGH_REPS
            exercise.intensity == "High" -> WorkoutConfigConstants.INTENSITY_HIGH_REPS
            else -> WorkoutConfigConstants.DEFAULT_REPS
        }

        when (difficulty) {
            "Beginner" -> {
                baseReps = ceil(baseReps * WorkoutConfigConstants.BEGINNER_MULTIPLIER).toInt()
                if (exercise.id in WorkoutConfigConstants.JUMP_ROPE_IDS) {
                    baseReps = WorkoutConfigConstants.SPECIAL_BEGINNER_JUMP_REPS
                }
            }
            "Scaled" -> {
                baseReps = ceil(baseReps * WorkoutConfigConstants.SCALED_MULTIPLIER).toInt()
                if (exercise.id == "su") baseReps = WorkoutConfigConstants.SPECIAL_SCALED_SU_REPS
            }
        }

        return RepValue.Count(maxOf(1, baseReps))
    }

    fun getReps(exercise: Exercise, difficulty: String, format: String, duration: Int): RepValue {
        val strategy = StrategyFactory.getStrategy(format)
        val baseReps = calculateBaseReps(exercise, difficulty, duration)
        return strategy.scaleReps(baseReps, exercise, difficulty, duration)
    }

    fun getSubstitution(exerciseId: String, difficulty: String): String? {
        if (difficulty == "Rx") return null
        return WorkoutConfigConstants.SUBSTITUTIONS[difficulty]?.get(exerciseId)?.firstOrNull()
    }

    fun getSubstitutionChain(exerciseId: String, difficulty: String): List<String> {
        if (difficulty == "Rx") return emptyList()
        return WorkoutConfigConstants.SUBSTITUTIONS[difficulty]?.get(exerciseId).orEmpty()
    }

    fun scale(exercise: Exercise, config: WorkoutConfig, template: String): RepValue {
        val reps = getReps(exercise, config.difficulty, template, config.duration)
        // Interval clocks (EMOM/Tabata/Death By) have fixed per-interval windows; partners alternate/share without doubling per-minute caps.
        return if (config.isPartner && template !in WorkoutConfigConstants.INTERVAL_TEMPLATES) {
            reps.doubledIfNumeric()
        } else {
            reps
        }
    }

    fun resolveExercise(
        exercise: Exercise,
        difficulty: String,
        exerciseMap: Map<String, Exercise>,
        config: WorkoutConfig? = null,
        forbiddenTags: Set<String> = emptySet()
    ): Exercise {
        val chain = getSubstitutionChain(exercise.id, difficulty)
        if (chain.isEmpty()) return exercise
        val candidates = chain.mapNotNull { exerciseMap[it] }
        if (config != null) {
            val effectiveCfg = config.copy(difficulty = difficulty)
            candidates.firstOrNull { cand ->
                EngineUtils.isExerciseValid(cand, effectiveCfg, forbiddenTags) &&
                    Pipeline.focusRelevanceFilter(listOf(cand), effectiveCfg).isNotEmpty()
            }?.let { return it }
        }
        return candidates.firstOrNull() ?: exercise
    }

    fun formatReps(reps: RepValue, exercise: Exercise?): String {
        if (reps is RepValue.Label) return reps.text
        val amount = (reps as RepValue.Count).amount
        if (isCalorieMachine(exercise)) {
            return "$amount Cal"
        }
        return amount.toString()
    }
}
