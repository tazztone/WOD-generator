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
import kotlin.math.floor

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

        val basePool = exerciseDb.filter { EngineUtils.isExerciseValid(it, config, forbiddenTags, requiredMode = "wod") }
        val staticFiltered = Pipeline.focusRelevanceFilter(
            Pipeline.skillFilter(basePool, config),
            config
        )
        // Resolve substitutions with equipment/injury/focus awareness, validate, deduplicate, and re-check focus relevance.
        val resolvedPool = Pipeline.focusRelevanceFilter(
            staticFiltered
                .map { ScalingEngine.resolveExercise(it, config.difficulty, exerciseMap, config, forbiddenTags) }
                .filter { EngineUtils.isExerciseValid(it, config, forbiddenTags, requiredMode = "wod") }
                .distinctBy { it.id },
            config
        )

        val template = if (config.templateType == "Random") {
            StrategyFactory.getRandomTemplate()
        } else {
            config.templateType
        }
        val uniquePool = Pipeline.formatPoolFilter(resolvedPool, template)

        val strategy = StrategyFactory.getStrategy(template)
        val params = strategy.calculateParams(config)
        val recentPenalty = Pipeline.recentPenalties(recentExerciseIds)

        var buyIn: WorkoutExercise? = null
        // Buy-Ins belong only on continuous-clock workouts, never interval clocks (EMOM/Tabata/Death By).
        if (template !in WorkoutConfigConstants.INTERVAL_TEMPLATES &&
            config.duration > WorkoutConfigConstants.BUY_IN_MIN_DURATION &&
            random.nextDouble() < WorkoutConfigConstants.BUY_IN_CHANCE
        ) {
            buyIn = buildBuyIn(uniquePool, config, params.timeCap, recentPenalty)
        }

        val targetCount = when (template) {
            "Death By" -> 1
            // Interval formats rotate one movement per interval; extra movements would never come up.
            "EMOM", "Tabata" -> minOf(config.numExercises, params.rounds ?: config.numExercises)
            else -> config.numExercises
        }
        val maxVeryHigh = when {
            config.difficulty != "Rx" -> 0
            config.duration <= 10 || targetCount <= 3 || template in setOf("Tabata", "Death By") -> 1
            else -> 2
        }
        val buyInId = buyIn?.exercise?.id

        val selected = mutableListOf<WorkoutExercise>()
        val selectedIds = mutableSetOf<String>()
        var veryHighCount = 0
        val balance = mutableMapOf(
            "Push" to 0, "Pull" to 0, "Squat" to 0, "Hinge" to 0, "Core" to 0, "Cardio" to 0
        )

        fun excludeBuyIn(pool: List<Exercise>): List<Exercise> =
            if (buyInId != null) pool.filter { it.id != buyInId } else pool

        fun applyVeryHighCap(pool: List<Exercise>): List<Exercise> =
            if (veryHighCount >= maxVeryHigh) pool.filterNot { it.intensity == "VeryHigh" } else pool

        for (i in 0 until targetCount) {
            val buyInCtx = if (i == 0) buyIn?.exercise else null
            val unselected = excludeBuyIn(Pipeline.alreadySelectedFilter(uniquePool, selectedIds))
            if (unselected.isEmpty()) break

            val stage1 = Pipeline.overlapFilter(unselected, selected, buyInCtx, enforceClashTags = true)
            val stage2 = Pipeline.overlapFilter(unselected, selected, buyInCtx, enforceClashTags = false)
            val candidates = applyVeryHighCap(stage1)
                .ifEmpty { applyVeryHighCap(stage2) }
                .ifEmpty { applyVeryHighCap(unselected) }
                .ifEmpty { stage1 }
                .ifEmpty { stage2 }
                .ifEmpty { unselected }

            val scored = Pipeline.scoreCandidates(candidates, config, balance, recentPenalty)
            val picked = Pipeline.weightedPick(scored) ?: break

            val reps = ScalingEngine.scale(picked, config, template)
            selected.add(WorkoutExercise(exercise = picked, reps = reps))
            selectedIds.add(picked.id)
            if (picked.intensity == "VeryHigh") veryHighCount++
            balance[picked.pattern] = (balance[picked.pattern] ?: 0) + 1
        }

        val paced = paceWorkout(template, selected, buyIn, params, config)

        return Workout(
            id = "wod-${UUID.randomUUID()}",
            template = template,
            timeCap = params.timeCap,
            rounds = paced.rounds,
            ladderScheme = paced.ladderScheme,
            exercises = paced.exercises,
            buyIn = buyIn,
            isPartner = config.isPartner,
            difficulty = config.difficulty,
            focus = config.focus.ifEmpty { "Balanced" },
            generatedAt = nowIso(),
            warmup = FlowRules.generateWarmupLogic(paced.exercises, config, forbiddenTags),
            strength = FlowRules.generateStrengthLogic(paced.exercises, config, forbiddenTags)
        )
    }

    private data class PacedResult(
        val exercises: List<WorkoutExercise>,
        val rounds: Int?,
        val ladderScheme: String?
    )

    private fun buildBuyIn(
        uniquePool: List<Exercise>,
        config: WorkoutConfig,
        timeCap: Int,
        recentPenalty: Map<String, Double>
    ): WorkoutExercise? {
        val buyInPatterns = WorkoutConfigConstants.BUY_IN_PATTERNS[config.focus]
            ?: WorkoutConfigConstants.BUY_IN_PATTERNS.getValue("Default")

        val buyInPool = uniquePool.filter {
            it.pattern in buyInPatterns && "skill" !in it.tags && it.intensity != "VeryHigh" &&
                it.id !in WorkoutConfigConstants.BUY_IN_EXCLUDED_IDS &&
                (!ScalingEngine.usesFixedPrescription(it) || it.id in WorkoutConfigConstants.BUY_IN_MONOSTRUCTURAL_IDS)
        }
        if (buyInPool.isEmpty()) return null

        val buyInCandidates = buyInPool.filter { it.id !in recentPenalty }.ifEmpty { buyInPool }
        val picked = buyInCandidates[random.nextInt(buyInCandidates.size)]
        val diffMult = when (config.difficulty) {
            "Beginner" -> WorkoutConfigConstants.BEGINNER_MULTIPLIER
            "Scaled" -> WorkoutConfigConstants.SCALED_MULTIPLIER
            else -> 1.0
        }
        fun scaled(n: Int) = maxOf(1, ceil(n * diffMult).toInt())

        val baseReps: RepValue = when {
            picked.id == "run" || picked.id == "shuttle_run" -> RepValue.Label(
                when {
                    timeCap < 20 -> if (config.difficulty == "Beginner") "200m" else "400m"
                    timeCap <= 35 -> when (config.difficulty) {
                        "Beginner" -> "400m"
                        "Scaled" -> "600m"
                        else -> "800m"
                    }
                    else -> if (config.difficulty == "Beginner") "600m" else "800m"
                }
            )
            picked.id in WorkoutConfigConstants.NON_CALORIE_MACHINE_IDS ->
                RepValue.Label(if (config.difficulty == "Beginner") "30m" else "40m")
            ScalingEngine.isCalorieMachine(picked) -> {
                val baseCal = when {
                    timeCap < 20 -> 25
                    timeCap <= 35 -> 30
                    else -> 40
                }
                RepValue.Count(scaled(baseCal))
            }
            picked.id == "du" || picked.id == "jumprope_crossover" -> RepValue.Count(
                when (config.difficulty) {
                    "Beginner" -> 50
                    "Scaled" -> 60
                    else -> 80
                }
            )
            picked.id == "su" -> RepValue.Count(
                when (config.difficulty) {
                    "Beginner" -> 60
                    "Scaled" -> 80
                    else -> 100
                }
            )
            else -> {
                val baseCount = when (picked.intensity) {
                    "High" -> 25
                    "Medium" -> 35
                    else -> WorkoutConfigConstants.BUY_IN_DEFAULT_REPS
                }
                RepValue.Count(scaled(baseCount))
            }
        }

        val partnered = if (config.isPartner) baseReps.doubledIfNumeric() else baseReps
        val capped = capBuyInToBudget(picked, partnered, config, timeCap)
        return WorkoutExercise(exercise = picked, reps = capped)
    }

    private fun capBuyInToBudget(
        ex: Exercise,
        reps: RepValue,
        config: WorkoutConfig,
        timeCap: Int
    ): RepValue {
        val maxSec = timeCap * 60.0 * 0.22
        val estSec = ScalingEngine.estimateWorkSeconds(ex, reps, config.difficulty, config.isPartner)
        if (estSec <= maxSec) return reps

        if (reps is RepValue.Count) {
            val pace = ScalingEngine.difficultyPaceFactor(config.difficulty)
            val partnerMult = if (config.isPartner) 1.85 else 1.0
            val maxUnits = floor(maxSec * partnerMult / (ScalingEngine.secondsPerUnit(ex) * pace)).toInt()
            val floorMin = if (ScalingEngine.isCalorieMachine(ex) || ex.intensity == "High") 8 else 10
            return RepValue.Count(maxOf(floorMin, minOf(reps.amount, maxUnits)))
        }
        if (reps is RepValue.Label && (ex.id == "run" || ex.id == "shuttle_run")) {
            for (dist in listOf(600, 400, 200)) {
                val candidate = RepValue.Label("${dist}m")
                if (ScalingEngine.estimateWorkSeconds(ex, candidate, config.difficulty, config.isPartner) <= maxSec) {
                    return candidate
                }
            }
            return RepValue.Label("200m")
        }
        return reps
    }

    private fun paceWorkout(
        template: String,
        selected: List<WorkoutExercise>,
        buyIn: WorkoutExercise?,
        params: StrategyParams,
        config: WorkoutConfig
    ): PacedResult {
        if (selected.isEmpty()) {
            return PacedResult(selected, params.rounds, params.ladderScheme)
        }
        val buyInSec = buyIn?.let { ScalingEngine.estimateSlotSeconds(it, config.difficulty, config.isPartner) } ?: 0.0
        val budgetSec = params.timeCap * 60.0 * 0.85
        val availSec = maxOf(60.0, budgetSec - buyInSec)

        return when (template) {
            "RFT" -> {
                val roundSec = selected.sumOf { ScalingEngine.estimateSlotSeconds(it, config.difficulty, config.isPartner) }
                if (roundSec * 2.0 <= availSec) {
                    val rounds = floor(availSec / maxOf(1.0, roundSec)).toInt().coerceIn(2, 8)
                    PacedResult(selected, rounds, null)
                } else {
                    val trimmed = trimSlotsToBudget(selected, availSec / 2.0, config)
                    PacedResult(trimmed, 2, null)
                }
            }
            "Chipper" -> {
                val totalSec = selected.sumOf { ScalingEngine.estimateSlotSeconds(it, config.difficulty, config.isPartner) }
                val exercises = if (totalSec > availSec) {
                    trimSlotsToBudget(selected, availSec, config)
                } else {
                    selected
                }
                PacedResult(exercises, 1, null)
            }
            "AMRAP" -> {
                val maxRoundSec = minOf(params.timeCap * 60.0 * 0.55, 300.0)
                val roundSec = selected.sumOf { ScalingEngine.estimateSlotSeconds(it, config.difficulty, config.isPartner) }
                val exercises = if (roundSec > maxRoundSec) {
                    trimSlotsToBudget(selected, maxRoundSec, config)
                } else {
                    selected
                }
                PacedResult(exercises, null, null)
            }
            "Ladder" -> {
                val picked = LadderStrategy.pickFittingScheme(selected, buyIn, config, params.timeCap)
                val schemeLabel = RepValue.Label(picked.scheme)
                val exercises = selected.map { slot ->
                    if (ScalingEngine.usesFixedPrescription(slot.exercise)) {
                        LadderStrategy.capFixedForRounds(slot, picked.rounds, config)
                    } else {
                        slot.copy(reps = schemeLabel)
                    }
                }
                PacedResult(exercises, picked.rounds, picked.scheme)
            }
            else -> PacedResult(selected, params.rounds, params.ladderScheme)
        }
    }

    private fun trimSlotsToBudget(
        slots: List<WorkoutExercise>,
        targetSec: Double,
        config: WorkoutConfig
    ): List<WorkoutExercise> {
        val transitionSec = slots.size * 5.0
        val currentWorkSec = slots.sumOf {
            ScalingEngine.estimateWorkSeconds(it.exercise, it.reps, config.difficulty, config.isPartner)
        }
        val targetWorkSec = maxOf(30.0, targetSec - transitionSec)
        if (currentWorkSec <= targetWorkSec || currentWorkSec <= 0.0) return slots

        val ratio = (targetWorkSec / currentWorkSec).coerceIn(0.25, 1.0)
        return slots.map { slot ->
            val ex = slot.exercise
            when (val r = slot.reps) {
                is RepValue.Count -> {
                    val minFloor = when {
                        ex.id == "rope_climb" || ex.id == "wall_walk" || ex.id == "tgu" -> 1
                        ex.intensity == "VeryHigh" || ScalingEngine.isCalorieMachine(ex) -> 3
                        ex.id in WorkoutConfigConstants.JUMP_ROPE_IDS -> 15
                        else -> 4
                    }
                    val trimmed = floor(r.amount * ratio).toInt().coerceIn(minFloor, r.amount)
                    slot.copy(reps = RepValue.Count(trimmed))
                }
                is RepValue.Label -> {
                    val text = r.text
                    when {
                        (ex.id == "run" || ex.id == "shuttle_run") && text.endsWith("m") -> {
                            val dist = text.removeSuffix("m").toIntOrNull()
                            if (dist != null && dist > 150) {
                                val scaled = (floor((dist * ratio) / 50.0).toInt() * 50).coerceIn(150, dist)
                                slot.copy(reps = RepValue.Label("${scaled}m"))
                            } else slot
                        }
                        ex.id in WorkoutConfigConstants.NON_CALORIE_MACHINE_IDS && text.endsWith("m") -> {
                            val dist = text.removeSuffix("m").toIntOrNull()
                            if (dist != null && dist > 15) {
                                val scaled = (floor((dist * ratio) / 5.0).toInt() * 5).coerceIn(15, dist)
                                slot.copy(reps = RepValue.Label("${scaled}m"))
                            } else slot
                        }
                        ex.id == "farmers_walk" && text.endsWith("m") -> {
                            val dist = text.removeSuffix("m").toIntOrNull()
                            if (dist != null && dist > 20) {
                                val scaled = (floor((dist * ratio) / 10.0).toInt() * 10).coerceIn(20, dist)
                                slot.copy(reps = RepValue.Label("${scaled}m"))
                            } else slot
                        }
                        ex.id == "bear_crawl" && text.endsWith("m") -> {
                            val dist = text.removeSuffix("m").toIntOrNull()
                            if (dist != null && dist > 10) {
                                val scaled = (floor((dist * ratio) / 5.0).toInt() * 5).coerceIn(10, dist)
                                slot.copy(reps = RepValue.Label("${scaled}m"))
                            } else slot
                        }
                        text.endsWith("s") -> {
                            val secs = text.removeSuffix("s").toIntOrNull()
                            val minHold = if (ex.id == "l_sit") 15 else 20
                            if (secs != null && secs > minHold) {
                                val scaled = (floor((secs * ratio) / 5.0).toInt() * 5).coerceIn(minHold, secs)
                                slot.copy(reps = RepValue.Label("${scaled}s"))
                            } else slot
                        }
                        else -> slot
                    }
                }
            }
        }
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
            duration = if (workout.timeCap > 0) workout.timeCap else config.duration,
            focus = workout.focus
        )
        val forbiddenTags = EngineUtils.buildForbiddenTags(effectiveConfig.avoid, injuryMap)
        val newEx = ScalingEngine.resolveExercise(rawEx, effectiveConfig.difficulty, exerciseMap, effectiveConfig, forbiddenTags)
        if (workout.template == "Death By" && ScalingEngine.usesFixedPrescription(newEx)) return workout
        if (workout.buyIn?.exercise?.id == newEx.id ||
            workout.exercises.withIndex().any { (i, we) -> i != index && we.exercise.id == newEx.id }
        ) {
            return workout
        }
        val ladderLabel = workout.ladderScheme?.takeIf { it.isNotBlank() }?.let { RepValue.Label(it) }
            ?: (workout.exercises[index].reps as? RepValue.Label)
        val baseSlot = if (workout.template == "Ladder" && ladderLabel != null && !ScalingEngine.usesFixedPrescription(newEx)) {
            WorkoutExercise(exercise = newEx, reps = ladderLabel)
        } else {
            val scaledSlot = WorkoutExercise(exercise = newEx, reps = ScalingEngine.scale(newEx, effectiveConfig, workout.template))
            if (workout.template == "Ladder") {
                LadderStrategy.capFixedForRounds(scaledSlot, workout.rounds ?: 5, effectiveConfig)
            } else {
                scaledSlot
            }
        }
        val newExercises = workout.exercises.toMutableList().apply {
            this[index] = baseSlot
        }.toList()
        return workout.copy(
            exercises = newExercises,
            warmup = FlowRules.generateWarmupLogic(newExercises, effectiveConfig, forbiddenTags),
            strength = FlowRules.generateStrengthLogic(newExercises, effectiveConfig, forbiddenTags)
        )
    }
}
