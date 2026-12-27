package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutConfigConstants
import com.wodgen.ultimate.data.WorkoutExercise
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Pure Kotlin deterministic auto-fixer for custom and generated workouts.
 * Always returns fresh immutable Workout copies. Zero Android or Compose imports.
 */
object WorkoutFixer {
    private val ROLE_ORDER = mapOf("primary" to 0, "compound" to 1, "accessory" to 2, "isolation" to 3)

    fun applyFix(
        workout: Workout,
        fix: CritiqueFix,
        config: WorkoutConfig,
        allExercises: List<Exercise>,
        injuryMap: Map<String, List<String>>
    ): Workout {
        val exerciseMap = allExercises.associateBy { it.id }
        val forbiddenTags = EngineUtils.buildForbiddenTags(config.avoid, injuryMap)
        val isStrength = TrainingMode.fromId(workout.mode) == TrainingMode.STRENGTH

        return when (fix) {
            is CritiqueFix.RemoveInvalidBuyIn -> workout.copy(buyIn = null)

            is CritiqueFix.TrimDeathByToSingle -> {
                if (workout.exercises.isEmpty()) return workout
                val idx = fix.keepIndex.coerceIn(0, workout.exercises.lastIndex)
                val kept = workout.exercises[idx].copy(reps = RepValue.Label("1 + 1 every min"))
                val maxCap = if (workout.isPartner) 20 else 15
                val capped = workout.timeCap.coerceIn(5, maxCap)
                workout.copy(
                    exercises = listOf(kept),
                    buyIn = null,
                    timeCap = capped,
                    rounds = capped
                )
            }

            is CritiqueFix.ConvertDeathByToEmom -> {
                val cappedMin = workout.timeCap.coerceIn(maxOf(4, workout.exercises.size), 60)
                val scaled = workout.exercises.map { slot ->
                    val reps = EmomStrategy.scaleReps(
                        ScalingEngine.calculateBaseReps(slot.exercise, workout.difficulty, cappedMin),
                        slot.exercise,
                        workout.difficulty,
                        cappedMin
                    )
                    slot.copy(reps = reps)
                }
                workout.copy(
                    template = "EMOM",
                    timeCap = cappedMin,
                    rounds = cappedMin,
                    exercises = scaled,
                    buyIn = null
                )
            }

            is CritiqueFix.RemoveDuplicate -> {
                if (fix.index !in workout.exercises.indices || workout.exercises.size <= 1) return workout
                val next = workout.exercises.toMutableList().apply { removeAt(fix.index) }.toList()
                recomputeWarmupIfPresent(workout.copy(exercises = next), config, forbiddenTags)
            }

            is CritiqueFix.SwapExercise -> {
                val replacement = exerciseMap[fix.replacementId] ?: return workout
                if (fix.isBuyIn) {
                    val curBuyIn = workout.buyIn ?: return workout
                    if (workout.exercises.any { it.exercise.id == replacement.id }) return workout
                    val newReps = defaultBuyInReps(replacement, workout.difficulty, workout.timeCap, workout.isPartner)
                    workout.copy(buyIn = curBuyIn.copy(exercise = replacement, reps = newReps))
                } else {
                    if (fix.index !in workout.exercises.indices) return workout
                    if (workout.exercises.withIndex().any { (i, s) -> i != fix.index && s.exercise.id == replacement.id }) {
                        return workout
                    }
                    if (workout.buyIn?.exercise?.id == replacement.id) return workout
                    val updatedSlot = if (isStrength) {
                        val goal = workout.strengthGoal ?: config.strengthConfig.goal
                        val role = StrengthGenerator.effectiveRole(replacement)
                        val rx = StrengthGenerator.defaultPrescription(goal, role, workout.difficulty, fix.index == 0)
                        val old = workout.exercises[fix.index]
                        old.copy(
                            exercise = replacement,
                            sets = rx.sets,
                            repRange = rx.repRange,
                            reps = RepValue.Label("${rx.sets} × ${rx.repRange}"),
                            restSeconds = rx.restSeconds,
                            rpeTarget = rx.rpeTarget,
                            role = role
                        )
                    } else {
                        val effectiveCfg = config.copy(
                            duration = workout.timeCap,
                            difficulty = workout.difficulty,
                            isPartner = workout.isPartner
                        )
                        val scaledReps = if (workout.template == "Ladder" && !ScalingEngine.usesFixedPrescription(replacement)) {
                            RepValue.Label(workout.ladderScheme ?: "21-15-9")
                        } else {
                            ScalingEngine.scale(replacement, effectiveCfg, workout.template)
                        }
                        workout.exercises[fix.index].copy(exercise = replacement, reps = scaledReps)
                    }
                    val nextList = workout.exercises.toMutableList().apply { this[fix.index] = updatedSlot }.toList()
                    recomputeWarmupIfPresent(workout.copy(exercises = nextList), config, forbiddenTags)
                }
            }

            is CritiqueFix.ReorderForFlow -> {
                val reordered = if (isStrength) {
                    optimizeStrengthOrder(workout.exercises)
                } else {
                    optimizeWodOrder(workout.exercises, workout.buyIn?.exercise)
                }
                workout.copy(exercises = reordered)
            }

            is CritiqueFix.ScaleReps -> {
                if (fix.isBuyIn) {
                    val b = workout.buyIn ?: return workout
                    workout.copy(buyIn = b.copy(reps = fix.newReps))
                } else {
                    if (fix.index !in workout.exercises.indices) return workout
                    val next = workout.exercises.toMutableList().apply {
                        this[fix.index] = this[fix.index].copy(reps = fix.newReps)
                    }.toList()
                    workout.copy(exercises = next)
                }
            }

            is CritiqueFix.AdjustRounds -> {
                val safeRounds = fix.newRounds.coerceIn(1, 500)
                when (workout.template) {
                    "EMOM" -> workout.copy(rounds = safeRounds, timeCap = safeRounds)
                    "Tabata" -> {
                        val mins = ceil(safeRounds / 2.0).toInt().coerceIn(4, 20)
                        workout.copy(timeCap = mins, rounds = mins * 2)
                    }
                    else -> workout.copy(rounds = safeRounds)
                }
            }

            is CritiqueFix.AdjustTimeCap -> {
                val safeCap = fix.newTimeCap.coerceIn(1, 240)
                val nextRounds = fix.newRounds ?: when (workout.template) {
                    "EMOM", "Death By" -> safeCap
                    "Tabata" -> safeCap * 2
                    else -> workout.rounds
                }
                workout.copy(timeCap = safeCap, rounds = nextRounds)
            }

            is CritiqueFix.AdjustLadderScheme -> {
                val effectiveCfg = config.copy(
                    duration = workout.timeCap,
                    difficulty = workout.difficulty,
                    isPartner = workout.isPartner
                )
                val nextEx = workout.exercises.map { slot ->
                    if (ScalingEngine.usesFixedPrescription(slot.exercise)) {
                        LadderStrategy.capFixedForRounds(slot, fix.rounds, effectiveCfg)
                    } else {
                        slot.copy(reps = RepValue.Label(fix.scheme))
                    }
                }
                workout.copy(
                    ladderScheme = fix.scheme,
                    rounds = fix.rounds,
                    exercises = nextEx
                )
            }

            is CritiqueFix.ApplyDifficultySubstitutions -> {
                val effectiveCfg = config.copy(
                    duration = workout.timeCap,
                    difficulty = workout.difficulty,
                    focus = workout.focus,
                    isPartner = workout.isPartner
                )
                val usedIds = mutableSetOf<String>()
                workout.buyIn?.let { usedIds.add(it.exercise.id) }
                val nextList = workout.exercises.map { slot ->
                    val needsSub = (workout.difficulty == "Beginner" || workout.difficulty == "Scaled") &&
                        (slot.exercise.intensity == "VeryHigh" ||
                            ScalingEngine.getSubstitution(slot.exercise.id, workout.difficulty) != null ||
                            (workout.difficulty == "Beginner" && "skill" in slot.exercise.tags))
                    if (!needsSub) {
                        usedIds.add(slot.exercise.id)
                        slot
                    } else {
                        val resolved = ScalingEngine.resolveExercise(
                            slot.exercise,
                            workout.difficulty,
                            exerciseMap,
                            effectiveCfg,
                            forbiddenTags
                        )
                        val chosen = if (resolved.id != slot.exercise.id && resolved.id !in usedIds) {
                            resolved
                        } else {
                            findSafeReplacement(
                                current = slot.exercise,
                                existingIds = usedIds + workout.exercises.map { it.exercise.id },
                                workout = workout,
                                config = effectiveCfg,
                                allExercises = allExercises,
                                forbiddenTags = forbiddenTags
                            ) ?: slot.exercise
                        }
                        usedIds.add(chosen.id)
                        val newReps = if (chosen.id != slot.exercise.id) {
                            if (workout.template == "Ladder" && !ScalingEngine.usesFixedPrescription(chosen)) {
                                RepValue.Label(workout.ladderScheme ?: "21-15-9")
                            } else {
                                ScalingEngine.scale(chosen, effectiveCfg, workout.template)
                            }
                        } else {
                            slot.reps
                        }
                        slot.copy(exercise = chosen, reps = newReps)
                    }
                }
                recomputeWarmupIfPresent(workout.copy(exercises = nextList), config, forbiddenTags)
            }

            is CritiqueFix.AlignStrengthPrescription -> {
                if (fix.index !in workout.exercises.indices) return workout
                val next = workout.exercises.toMutableList().apply {
                    val old = this[fix.index]
                    this[fix.index] = old.copy(
                        sets = fix.sets,
                        repRange = fix.repRange,
                        reps = RepValue.Label("${fix.sets} × ${fix.repRange}"),
                        restSeconds = fix.restSeconds,
                        rpeTarget = fix.rpeTarget
                    )
                }.toList()
                workout.copy(exercises = next)
            }

            is CritiqueFix.UnlinkClashingSuperset -> {
                val next = workout.exercises.map { slot ->
                    if (slot.supersetGroup?.startsWith(fix.groupPrefix) == true) {
                        slot.copy(supersetGroup = null)
                    } else {
                        slot
                    }
                }
                workout.copy(exercises = next)
            }

            is CritiqueFix.AttachWarmup -> {
                val warmup = if (isStrength) {
                    val split = workout.strengthSplit ?: workout.template
                    StrengthGenerator.buildWarmupForWorkout(split, workout.strengthFocus, workout.exercises, forbiddenTags)
                } else {
                    FlowRules.generateWarmupLogic(
                        workout.exercises,
                        config.copy(includeWarmup = true),
                        forbiddenTags
                    )
                }
                workout.copy(warmup = warmup)
            }
        }
    }

    /**
     * Strict 5-stage deterministic auto-fix pipeline:
     * 1) Structural format hygiene
     * 2) Safety, gear, format-pool & difficulty swaps (deduplicated)
     * 3) Optimal movement ordering & Strength superset hygiene
     * 4) Volume, pacing & interval rotation fit
     * 5) Warmup pairing against final exercises
     * Includes a non-regression guard so fixing never lowers the critique score.
     */
    fun applyAllFixes(
        workout: Workout,
        config: WorkoutConfig,
        options: CritiqueOptions,
        allExercises: List<Exercise>,
        injuryMap: Map<String, List<String>>,
        recentExerciseIds: List<List<String>> = emptyList(),
        history: List<HistoryEntry> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): Workout {
        if (workout.exercises.isEmpty()) return workout
        val baseline = WorkoutAnalyzer.analyze(workout, config, options, allExercises, injuryMap, recentExerciseIds, history, nowMillis)
        var current = workout

        // Stage 1: Structural format hygiene & duplicate removal
        repeat(4) {
            val c = WorkoutAnalyzer.analyze(current, config, options, allExercises, injuryMap, recentExerciseIds, history, nowMillis)
            val structural = c.findings.firstOrNull {
                it.fix is CritiqueFix.RemoveInvalidBuyIn ||
                    it.fix is CritiqueFix.TrimDeathByToSingle ||
                    it.fix is CritiqueFix.RemoveDuplicate ||
                    (it.code == CritiqueFindingCode.TABATA_CAP_OUT_OF_RANGE && it.fix != null) ||
                    (it.code == CritiqueFindingCode.DEATH_BY_LONG_CAP && it.fix != null)
            }?.fix ?: return@repeat
            current = applyFix(current, structural, config, allExercises, injuryMap)
        }

        // Stage 2: Safety, gear, Tabata/metcon, and difficulty skill swaps
        repeat(current.exercises.size + 3) {
            val c = WorkoutAnalyzer.analyze(current, config, options, allExercises, injuryMap, recentExerciseIds, history, nowMillis)
            val swapFix = c.findings
                .sortedBy { severityRank(it.severity) }
                .firstOrNull {
                    it.fix is CritiqueFix.SwapExercise || it.fix is CritiqueFix.ApplyDifficultySubstitutions
                }?.fix ?: return@repeat
            val next = applyFix(current, swapFix, config, allExercises, injuryMap)
            if (next == current) return@repeat
            current = next
        }

        // Stage 3: Optimal ordering & superset clashing fix
        repeat(3) {
            val c = WorkoutAnalyzer.analyze(current, config, options, allExercises, injuryMap, recentExerciseIds, history, nowMillis)
            val flowFix = c.findings.firstOrNull {
                it.fix is CritiqueFix.ReorderForFlow || it.fix is CritiqueFix.UnlinkClashingSuperset
            }?.fix ?: return@repeat
            val next = applyFix(current, flowFix, config, allExercises, injuryMap)
            if (next == current) return@repeat
            current = next
        }

        // Stage 4: Volume, pacing, rounds, ladder & Strength prescription alignment
        repeat(current.exercises.size + 4) {
            val c = WorkoutAnalyzer.analyze(current, config, options, allExercises, injuryMap, recentExerciseIds, history, nowMillis)
            val pacingFix = c.findings
                .sortedBy { severityRank(it.severity) }
                .firstOrNull {
                    it.fix is CritiqueFix.ScaleReps ||
                        it.fix is CritiqueFix.AdjustRounds ||
                        it.fix is CritiqueFix.AdjustTimeCap ||
                        it.fix is CritiqueFix.AdjustLadderScheme ||
                        it.fix is CritiqueFix.AlignStrengthPrescription
                }?.fix ?: return@repeat
            val next = applyFix(current, pacingFix, config, allExercises, injuryMap)
            if (next == current) return@repeat
            current = next
        }

        // Stage 5: Warmup pairing
        val beforeWarmup = WorkoutAnalyzer.analyze(current, config, options, allExercises, injuryMap, recentExerciseIds, history, nowMillis)
        val warmupFix = beforeWarmup.findings.firstOrNull { it.fix is CritiqueFix.AttachWarmup }?.fix
        if (warmupFix != null) {
            current = applyFix(current, warmupFix, config, allExercises, injuryMap)
        }

        val after = WorkoutAnalyzer.analyze(current, config, options, allExercises, injuryMap, recentExerciseIds, history, nowMillis)
        return if (after.score >= baseline.score) current else workout
    }

    private fun severityRank(s: CritiqueSeverity): Int = when (s) {
        CritiqueSeverity.CRITICAL -> 0
        CritiqueSeverity.WARNING -> 1
        CritiqueSeverity.SUGGESTION -> 2
        CritiqueSeverity.STRENGTH -> 3
    }

    fun findSafeReplacement(
        current: Exercise,
        existingIds: Set<String>,
        workout: Workout,
        config: WorkoutConfig,
        allExercises: List<Exercise>,
        forbiddenTags: Set<String>,
        forBuyIn: Boolean = false
    ): Exercise? {
        val isStrength = TrainingMode.fromId(workout.mode) == TrainingMode.STRENGTH
        val effectiveCfg = config.copy(difficulty = workout.difficulty, focus = workout.focus)
        val candidates = allExercises.filter { ex ->
            if (ex.id == current.id || ex.id in existingIds) return@filter false
            if (isStrength) {
                StrengthGenerator.isStrengthEligible(ex, effectiveCfg, forbiddenTags)
            } else {
                if (!EngineUtils.isExerciseValid(ex, effectiveCfg, forbiddenTags, requiredMode = "wod")) return@filter false
                if (effectiveCfg.difficulty == "Beginner" && "skill" in ex.tags &&
                    ScalingEngine.getSubstitution(ex.id, effectiveCfg.difficulty) == null
                ) return@filter false
                if (forBuyIn) {
                    "skill" !in ex.tags && ex.intensity != "VeryHigh" &&
                        ex.id !in WorkoutConfigConstants.BUY_IN_EXCLUDED_IDS &&
                        (!ScalingEngine.usesFixedPrescription(ex) || ex.id in WorkoutConfigConstants.BUY_IN_MONOSTRUCTURAL_IDS)
                } else {
                    when (workout.template) {
                        "Tabata" -> ex.id !in WorkoutConfigConstants.TABATA_EXCLUDED_IDS
                        "Death By" -> !ScalingEngine.usesFixedPrescription(ex) &&
                            "skill" !in ex.tags && ex.intensity != "VeryHigh"
                        else -> true
                    }
                }
            }
        }
        if (candidates.isEmpty()) return null

        // Prefer Skill Substitution chain first if applicable
        if (!isStrength && workout.difficulty != "Rx") {
            val subChain = ScalingEngine.getSubstitutionChain(current.id, workout.difficulty)
            val candById = candidates.associateBy { it.id }
            subChain.firstOrNull { it in candById }?.let { return candById[it] }
        }

        // Next prefer same movement pattern, same equipment/bodyweight, lower clash overlap
        return candidates.sortedWith(
            compareByDescending<Exercise> { it.pattern == current.pattern }
                .thenByDescending { it.equipment == current.equipment || it.equipment == "Bodyweight" }
                .thenBy { if (it.intensity == "VeryHigh") 1 else 0 }
                .thenBy { it.name }
        ).firstOrNull()
    }

    fun defaultBuyInReps(ex: Exercise, difficulty: String, timeCap: Int, isPartner: Boolean): RepValue {
        val diffMult = when (difficulty) {
            "Beginner" -> WorkoutConfigConstants.BEGINNER_MULTIPLIER
            "Scaled" -> WorkoutConfigConstants.SCALED_MULTIPLIER
            else -> 1.0
        }
        val base: RepValue = when {
            ex.id == "run" || ex.id == "shuttle_run" -> RepValue.Label(
                if (difficulty == "Beginner") "200m" else if (timeCap <= 12) "400m" else "600m"
            )
            ex.id in WorkoutConfigConstants.NON_CALORIE_MACHINE_IDS -> RepValue.Label(
                if (difficulty == "Beginner") "20m" else "40m"
            )
            ScalingEngine.isCalorieMachine(ex) -> RepValue.Count(
                maxOf(8, ceil(30 * diffMult).toInt())
            )
            else -> {
                val raw = when (ex.intensity) {
                    "High" -> 25
                    "Medium" -> 35
                    else -> 50
                }
                RepValue.Count(maxOf(10, ceil(raw * diffMult).toInt()))
            }
        }
        return if (isPartner) base.doubledIfNumeric() else base
    }

    /**
     * Exact minimum-clash ordering for <= 8 movements, greedy fallback for > 8.
     * Minimizes adjacent same-pattern transitions first (weight 10), then shared CLASH_TAGS (weight 3 each).
     */
    fun optimizeWodOrder(
        exercises: List<WorkoutExercise>,
        buyIn: Exercise?
    ): List<WorkoutExercise> {
        if (exercises.size <= 1) return exercises
        if (exercises.size <= 8) {
            var bestCost = Int.MAX_VALUE
            var bestOrder: List<WorkoutExercise> = exercises
            val used = BooleanArray(exercises.size)
            val current = ArrayList<WorkoutExercise>(exercises.size)

            fun dfs(depth: Int, costSoFar: Int, prev: Exercise?) {
                if (costSoFar >= bestCost) return
                if (depth == exercises.size) {
                    bestCost = costSoFar
                    bestOrder = current.toList()
                    return
                }
                for (i in exercises.indices) {
                    if (used[i]) continue
                    val next = exercises[i]
                    val edgeCost = if (prev != null) transitionPenalty(prev, next.exercise) else 0
                    used[i] = true
                    current.add(next)
                    dfs(depth + 1, costSoFar + edgeCost, next.exercise)
                    current.removeAt(current.lastIndex)
                    used[i] = false
                }
            }

            dfs(0, 0, buyIn)
            return bestOrder
        }

        // Greedy fallback for 9+ movements
        val remaining = exercises.toMutableList()
        val result = mutableListOf<WorkoutExercise>()
        var prev: Exercise? = buyIn
        while (remaining.isNotEmpty()) {
            val pickIdx = if (prev == null) {
                0
            } else {
                remaining.indices.minByOrNull { idx -> transitionPenalty(prev!!, remaining[idx].exercise) } ?: 0
            }
            val chosen = remaining.removeAt(pickIdx)
            result.add(chosen)
            prev = chosen.exercise
        }
        return result
    }

    fun transitionPenalty(a: Exercise, b: Exercise): Int {
        var cost = 0
        if (a.pattern == b.pattern) cost += 10
        val aTags = a.tags.filter { it in WorkoutConfigConstants.CLASH_TAGS }.toSet()
        val shared = b.tags.count { it in aTags }
        cost += shared * 3
        return cost
    }

    fun optimizeStrengthOrder(exercises: List<WorkoutExercise>): List<WorkoutExercise> {
        if (exercises.size <= 1) return exercises
        return exercises.withIndex()
            .sortedWith(
                compareBy<IndexedValue<WorkoutExercise>> {
                    val role = it.value.role ?: StrengthGenerator.effectiveRole(it.value.exercise)
                    ROLE_ORDER[role] ?: 2
                }.thenBy { it.index }
            )
            .map { it.value }
    }

    fun trimRepsToTargetSeconds(
        slot: WorkoutExercise,
        targetSec: Double,
        difficulty: String,
        isPartner: Boolean
    ): RepValue? {
        val currentSec = ScalingEngine.estimateWorkSeconds(slot.exercise, slot.reps, difficulty, isPartner)
        if (currentSec <= targetSec) return null
        val reps = slot.reps
        if (reps is RepValue.Count) {
            val ratio = (targetSec / currentSec).coerceIn(0.2, 0.95)
            val scaled = maxOf(1, floor(reps.amount * ratio).toInt())
            return if (scaled < reps.amount) RepValue.Count(scaled) else null
        }
        if (reps is RepValue.Label) {
            val text = reps.text.trim()
            val num = Regex("^(\\d+)").find(text)?.groupValues?.get(1)?.toIntOrNull() ?: return null
            val ratio = (targetSec / currentSec).coerceIn(0.25, 0.9)
            return when {
                text.endsWith("m") -> {
                    val step = if (num >= 200) 50 else 10
                    val scaled = maxOf(step, ((num * ratio) / step).roundToInt() * step)
                    if (scaled < num) RepValue.Label("${scaled}m") else null
                }
                text.endsWith("ft") -> {
                    val scaled = maxOf(10, ((num * ratio) / 5.0).roundToInt() * 5)
                    if (scaled < num) RepValue.Label("${scaled}ft") else null
                }
                text.endsWith("s") -> {
                    val scaled = maxOf(10, ((num * ratio) / 5.0).roundToInt() * 5)
                    if (scaled < num) RepValue.Label("${scaled}s") else null
                }
                else -> null
            }
        }
        return null
    }

    private fun recomputeWarmupIfPresent(
        workout: Workout,
        config: WorkoutConfig,
        forbiddenTags: Set<String>
    ): Workout {
        if (workout.warmup.isEmpty()) return workout
        val isStrength = TrainingMode.fromId(workout.mode) == TrainingMode.STRENGTH
        val nextWarmup = if (isStrength) {
            StrengthGenerator.buildWarmupForWorkout(
                workout.strengthSplit ?: workout.template,
                workout.strengthFocus,
                workout.exercises,
                forbiddenTags
            )
        } else {
            FlowRules.generateWarmupLogic(workout.exercises, config.copy(includeWarmup = true), forbiddenTags)
        }
        return workout.copy(warmup = nextWarmup)
    }
}
