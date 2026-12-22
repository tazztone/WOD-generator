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
        injuryMap: Map<String, List<String>>
    ): Workout {
        val exerciseMap = exerciseDb.associateBy { it.id }
        val forbiddenTags = EngineUtils.buildForbiddenTags(config.avoid, injuryMap)

        val basePool = exerciseDb.filter { EngineUtils.isExerciseValid(it, config, forbiddenTags) }
        val uniquePool = Pipeline.focusRelevanceFilter(
            Pipeline.skillFilter(basePool, config),
            config
        )

        val template = if (config.templateType == "Random") {
            StrategyFactory.getRandomTemplate()
        } else {
            config.templateType
        }

        val strategy = StrategyFactory.getStrategy(template)
        val params = strategy.calculateParams(config)

        var buyIn: WorkoutExercise? = null
        if (config.duration > WorkoutConfigConstants.BUY_IN_MIN_DURATION &&
            random.nextDouble() < WorkoutConfigConstants.BUY_IN_CHANCE
        ) {
            val buyInPatterns = WorkoutConfigConstants.BUY_IN_PATTERNS[config.focus]
                ?: WorkoutConfigConstants.BUY_IN_PATTERNS.getValue("Default")

            val buyInPool = uniquePool
                .filter { it.pattern in buyInPatterns }
                .map { ScalingEngine.resolveExercise(it, config.difficulty, exerciseMap) }
                .filter { EngineUtils.isExerciseValid(it, config, forbiddenTags) }
                .distinctBy { it.id }

            if (buyInPool.isNotEmpty()) {
                val picked = buyInPool[random.nextInt(buyInPool.size)]
                val baseReps = if (picked.pattern == "Cardio") {
                    RepValue.Label(WorkoutConfigConstants.BUY_IN_CARDIO_REPS)
                } else {
                    RepValue.Count(WorkoutConfigConstants.BUY_IN_DEFAULT_REPS)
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

        val targetCount = if (template == "Death By") minOf(2, config.numExercises) else config.numExercises
        val buyInId = buyIn?.exercise?.id

        val selected = mutableListOf<WorkoutExercise>()
        val selectedIds = mutableSetOf<String>()
        val balance = mutableMapOf(
            "Push" to 0, "Pull" to 0, "Squat" to 0, "Hinge" to 0, "Core" to 0, "Cardio" to 0
        )

        fun filterResolvable(candidates: List<Exercise>): List<Exercise> = candidates.filter { ex ->
            val resolved = ScalingEngine.resolveExercise(ex, config.difficulty, exerciseMap)
            if (!EngineUtils.isExerciseValid(resolved, config, forbiddenTags)) return@filter false
            if (resolved.id in selectedIds) return@filter false
            if (buyInId != null && resolved.id == buyInId) return@filter false
            true
        }

        for (i in 0 until targetCount) {
            val buyInCtx = if (i == 0) buyIn?.exercise else null
            val dynamicFiltered = Pipeline.overlapFilter(
                Pipeline.alreadySelectedFilter(uniquePool, selectedIds),
                selected,
                buyInCtx
            )
            var candidates = filterResolvable(dynamicFiltered)
            if (candidates.isEmpty()) {
                candidates = filterResolvable(uniquePool.filter { it.id !in selectedIds })
            }
            if (candidates.isEmpty()) break

            val scored = Pipeline.scoreCandidates(candidates, config, balance)
            val rawPick = Pipeline.weightedPick(scored) ?: break
            val resolved = ScalingEngine.resolveExercise(rawPick, config.difficulty, exerciseMap)

            val reps = ladderReps ?: ScalingEngine.scale(resolved, config, template)
            selected.add(WorkoutExercise(exercise = resolved, reps = reps))
            selectedIds.add(resolved.id)
            balance[resolved.pattern] = (balance[resolved.pattern] ?: 0) + 1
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
            warmup = FlowRules.generateWarmupLogic(selected, config),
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
        val newEx = ScalingEngine.resolveExercise(rawEx, config.difficulty, exerciseMap)
        val existingReps = workout.exercises[index].reps
        val reps = if (workout.template == "Ladder" && existingReps is RepValue.Label) {
            existingReps
        } else {
            ScalingEngine.scale(newEx, config, workout.template)
        }
        val newExercises = workout.exercises.toMutableList().apply {
            this[index] = WorkoutExercise(exercise = newEx, reps = reps)
        }.toList()
        val forbiddenTags = EngineUtils.buildForbiddenTags(config.avoid, injuryMap)
        return workout.copy(
            exercises = newExercises,
            warmup = FlowRules.generateWarmupLogic(newExercises, config),
            strength = FlowRules.generateStrengthLogic(newExercises, config, forbiddenTags)
        )
    }
}
