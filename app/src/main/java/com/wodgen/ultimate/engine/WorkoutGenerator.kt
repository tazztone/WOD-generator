package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutConfigConstants
import com.wodgen.ultimate.data.WorkoutExercise
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.ceil

object WorkoutGenerator {
    private val random = SecureRandom()

    fun nowIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    fun generateWorkout(
        config: WorkoutConfig,
        exerciseDb: List<Exercise>,
        injuryMap: Map<String, List<String>>,
        recentExerciseIds: List<List<String>> = emptyList()
    ): Workout {
        val exerciseMap = exerciseDb.associateBy { it.id }
        val forbiddenTags = EngineUtils.buildForbiddenTags(config.avoid, injuryMap)

        val basePool = exerciseDb.filter { EngineUtils.isExerciseValid(it, config, forbiddenTags) }
        val staticFiltered = Pipeline.focusRelevanceFilter(
            Pipeline.skillFilter(basePool, config),
            config
        )
        // Resolve substitutions, validate, deduplicate, and re-check focus relevance before scoring
        // (prevents 3-4x Beginner substitution stacking and Dumbbell leaking into Gymnastics).
        val resolvedPool = Pipeline.focusRelevanceFilter(
            staticFiltered
                .map { ScalingEngine.resolveExercise(it, config.difficulty, exerciseMap) }
                .filter { EngineUtils.isExerciseValid(it, config, forbiddenTags) }
                .distinctBy { it.id },
            config
        )

        val template = if (config.templateType == "Random") {
            StrategyFactory.getRandomTemplate()
        } else {
            config.templateType
        }
        // "Death By Plank/Run/Row" has no rep meaning.
        val uniquePool = if (template == "Death By") {
            resolvedPool.filterNot { ScalingEngine.usesFixedPrescription(it) }.ifEmpty { resolvedPool }
        } else {
            resolvedPool
        }

        val strategy = StrategyFactory.getStrategy(template)
        val params = strategy.calculateParams(config)
        val recentPenalty = Pipeline.recentPenalties(recentExerciseIds)

        var buyIn: WorkoutExercise? = null
        if (config.duration > WorkoutConfigConstants.BUY_IN_MIN_DURATION &&
            random.nextDouble() < WorkoutConfigConstants.BUY_IN_CHANCE
        ) {
            val buyInPatterns = WorkoutConfigConstants.BUY_IN_PATTERNS[config.focus]
                ?: WorkoutConfigConstants.BUY_IN_PATTERNS.getValue("Default")

            val buyInPool = uniquePool.filter {
                it.pattern in buyInPatterns && "skill" !in it.tags && it.intensity != "VeryHigh" &&
                    it.id !in WorkoutConfigConstants.BUY_IN_EXCLUDED_IDS &&
                    (!ScalingEngine.usesFixedPrescription(it) || it.id in WorkoutConfigConstants.BUY_IN_MONOSTRUCTURAL_IDS)
            }

            if (buyInPool.isNotEmpty()) {
                val buyInCandidates = buyInPool.filter { it.id !in recentPenalty }.ifEmpty { buyInPool }
                val picked = buyInCandidates[random.nextInt(buyInCandidates.size)]
                val beginner = config.difficulty == "Beginner"
                fun scaled(n: Int) = if (beginner) ceil(n * WorkoutConfigConstants.BEGINNER_MULTIPLIER).toInt() else n
                val isShort = params.timeCap < 20
                val baseReps = when {
                    picked.id == "run" || picked.id == "shuttle_run" -> RepValue.Label(
                        when {
                            isShort && beginner -> WorkoutConfigConstants.RUN_SHORT
                            isShort || beginner -> WorkoutConfigConstants.RUN_DEFAULT
                            else -> WorkoutConfigConstants.RUN_EXTRA_LONG
                        }
                    )
                    picked.id in WorkoutConfigConstants.NON_CALORIE_MACHINE_IDS ->
                        RepValue.Label("40m")
                    picked.equipment == "Machine" && picked.pattern == "Cardio" ->
                        RepValue.Count(scaled(WorkoutConfigConstants.BUY_IN_CALORIES))
                    picked.id in WorkoutConfigConstants.JUMP_ROPE_IDS ->
                        RepValue.Count(if (beginner) 50 else 100)
                    else -> RepValue.Count(scaled(WorkoutConfigConstants.BUY_IN_DEFAULT_REPS))
                }
                val finalReps = if (config.isPartner) baseReps.doubledIfNumeric() else baseReps
                buyIn = WorkoutExercise(exercise = picked, reps = finalReps)
            }
        }

        val ladderReps = if (template == "Ladder") {
            params.ladderScheme?.let { RepValue.Label(it) }
                ?: strategy.scaleReps(RepValue.Count(0), null, config.difficulty, config.duration)
        } else {
            null
        }

        val targetCount = when (template) {
            "Death By" -> minOf(2, config.numExercises)
            // Interval formats rotate one movement per interval; extra movements would never come up.
            "EMOM", "Tabata" -> minOf(config.numExercises, params.rounds ?: config.numExercises)
            else -> config.numExercises
        }
        val buyInId = buyIn?.exercise?.id

        val selected = mutableListOf<WorkoutExercise>()
        val selectedIds = mutableSetOf<String>()
        val balance = mutableMapOf(
            "Push" to 0, "Pull" to 0, "Squat" to 0, "Hinge" to 0, "Core" to 0, "Cardio" to 0
        )

        fun excludeBuyIn(pool: List<Exercise>): List<Exercise> =
            if (buyInId != null) pool.filter { it.id != buyInId } else pool

        for (i in 0 until targetCount) {
            val buyInCtx = if (i == 0) buyIn?.exercise else null
            var candidates = excludeBuyIn(
                Pipeline.overlapFilter(
                    Pipeline.alreadySelectedFilter(uniquePool, selectedIds),
                    selected,
                    buyInCtx
                )
            )
            if (candidates.isEmpty()) {
                candidates = excludeBuyIn(uniquePool.filter { it.id !in selectedIds })
            }
            if (candidates.isEmpty()) break

            val scored = Pipeline.scoreCandidates(candidates, config, balance, recentPenalty)
            val picked = Pipeline.weightedPick(scored) ?: break

            val reps = ladderReps?.takeUnless { ScalingEngine.usesFixedPrescription(picked) }
                ?: ScalingEngine.scale(picked, config, template)
            selected.add(WorkoutExercise(exercise = picked, reps = reps))
            selectedIds.add(picked.id)
            balance[picked.pattern] = (balance[picked.pattern] ?: 0) + 1
        }

        return Workout(
            id = "wod-${UUID.randomUUID()}",
            template = template,
            timeCap = params.timeCap,
            rounds = params.rounds,
            ladderScheme = (ladderReps as? RepValue.Label)?.text,
            exercises = selected,
            buyIn = buyIn,
            isPartner = config.isPartner,
            difficulty = config.difficulty,
            focus = config.focus.ifEmpty { "Balanced" },
            generatedAt = nowIso(),
            warmup = FlowRules.generateWarmupLogic(selected, config, forbiddenTags),
            strength = FlowRules.generateStrengthLogic(selected, config, forbiddenTags)
        )
    }

    /**
     * Pure immutable swap: returns a fresh Workout copy with the exercise replaced and warmup/strength recalculated.
     */
    fun swapExercise(
        workout: Workout,
        index: Int,
        newExerciseId: String,
        config: WorkoutConfig,
        exerciseMap: Map<String, Exercise>,
        injuryMap: Map<String, List<String>>
    ): Workout {
        if (index < 0 || index >= workout.exercises.size) return workout
        val rawEx = exerciseMap[newExerciseId] ?: return workout
        // Preserve the workout's own scaling traits even if builder config has changed.
        val effectiveConfig = config.copy(
            difficulty = workout.difficulty,
            isPartner = workout.isPartner,
            duration = if (workout.timeCap > 0) workout.timeCap else config.duration
        )
        val newEx = ScalingEngine.resolveExercise(rawEx, effectiveConfig.difficulty, exerciseMap)
        if (workout.template == "Death By" && ScalingEngine.usesFixedPrescription(newEx)) return workout
        if (workout.buyIn?.exercise?.id == newEx.id ||
            workout.exercises.withIndex().any { (i, we) -> i != index && we.exercise.id == newEx.id }
        ) {
            return workout
        }
        val ladderLabel = workout.ladderScheme?.takeIf { it.isNotBlank() }?.let { RepValue.Label(it) }
            ?: (workout.exercises[index].reps as? RepValue.Label)
        val reps = if (workout.template == "Ladder" && ladderLabel != null && !ScalingEngine.usesFixedPrescription(newEx)) {
            ladderLabel
        } else {
            ScalingEngine.scale(newEx, effectiveConfig, workout.template)
        }
        val newExercises = workout.exercises.toMutableList().apply {
            this[index] = WorkoutExercise(exercise = newEx, reps = reps)
        }.toList()
        val forbiddenTags = EngineUtils.buildForbiddenTags(effectiveConfig.avoid, injuryMap)
        return workout.copy(
            exercises = newExercises,
            warmup = FlowRules.generateWarmupLogic(newExercises, effectiveConfig, forbiddenTags),
            strength = FlowRules.generateStrengthLogic(newExercises, effectiveConfig, forbiddenTags)
        )
    }
}
