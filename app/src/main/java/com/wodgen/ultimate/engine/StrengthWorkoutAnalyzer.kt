package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure-Kotlin Strength critique rule engine (ordering, supersets, goal alignment, muscle volume, recovery).
 */
internal object StrengthWorkoutAnalyzer {
    private val ROLE_ORDER = mapOf("primary" to 0, "compound" to 1, "accessory" to 2, "isolation" to 3)

    fun analyze(
        workout: Workout,
        config: WorkoutConfig,
        options: CritiqueOptions,
        allExercises: List<Exercise>,
        injuryMap: Map<String, List<String>>,
        recentExerciseIds: List<List<String>>,
        weeklySummary: WeeklyLoadSummary
    ): WorkoutCritique {
        val findings = mutableListOf<CritiqueFinding>()
        val forbiddenTags = EngineUtils.buildForbiddenTags(config.avoid, injuryMap)
        val existingIds = workout.exercises.map { it.exercise.id }.toSet()
        val effectiveCfg = config.copy(
            mode = TrainingMode.STRENGTH.id,
            difficulty = workout.difficulty
        )
        val goal = workout.strengthGoal ?: workout.focus.takeIf { it in StrengthGenerator.GOALS } ?: config.strengthConfig.goal

        // 1. SAFETY & GEAR
        if (options.checkEquipmentAndInjuries) {
            WorkoutAnalyzerSupport.checkSafetyAndGear(
                workout = workout,
                config = effectiveCfg,
                forbiddenTags = forbiddenTags,
                injuryMap = injuryMap,
                allExercises = allExercises,
                existingIds = existingIds,
                findings = findings
            )
        }

        // 2. DUPLICATES & METCON LEAKS
        val seenIds = mutableSetOf<String>()
        workout.exercises.forEachIndexed { idx, slot ->
            if (!seenIds.add(slot.exercise.id)) {
                val rep = WorkoutFixer.findSafeReplacement(slot.exercise, existingIds, workout, effectiveCfg, allExercises, forbiddenTags)
                findings.add(
                    CritiqueFinding(
                        id = "str_dup_$idx",
                        code = CritiqueFindingCode.DUPLICATE_EXERCISE,
                        severity = CritiqueSeverity.WARNING,
                        category = CritiqueCategory.FATIGUE_AND_FLOW,
                        deduction = 8,
                        affectedIndices = listOf(idx),
                        exerciseIds = listOf(slot.exercise.id),
                        fix = rep?.let { CritiqueFix.SwapExercise(idx, it.id) }
                            ?: if (workout.exercises.size > 1) CritiqueFix.RemoveDuplicate(idx) else null
                    )
                )
            }
            if (StrengthGenerator.isMetconDrill(slot.exercise)) {
                val rep = WorkoutFixer.findSafeReplacement(slot.exercise, existingIds, workout, effectiveCfg, allExercises, forbiddenTags)
                findings.add(
                    CritiqueFinding(
                        id = "str_metcon_$idx",
                        code = CritiqueFindingCode.STRENGTH_METCON_LEAK,
                        severity = CritiqueSeverity.WARNING,
                        category = CritiqueCategory.PACING_AND_FORMAT,
                        deduction = 9,
                        affectedIndices = listOf(idx),
                        exerciseIds = listOf(slot.exercise.id),
                        fix = rep?.let { CritiqueFix.SwapExercise(idx, it.id) }
                    )
                )
            }
        }

        // 3. EXERCISE ORDERING (primary -> compound -> accessory -> isolation)
        val roles = workout.exercises.map { it.role ?: StrengthGenerator.effectiveRole(it.exercise) }
        val roleRanks = roles.map { ROLE_ORDER[it] ?: 2 }
        var invertedAt = -1
        for (i in 0 until roleRanks.lastIndex) {
            if (roleRanks[i] > roleRanks[i + 1]) {
                invertedAt = i
                break
            }
        }
        if (invertedAt >= 0) {
            findings.add(
                CritiqueFinding(
                    id = "str_order",
                    code = CritiqueFindingCode.STRENGTH_ORDER_INVERTED,
                    severity = CritiqueSeverity.WARNING,
                    category = CritiqueCategory.FATIGUE_AND_FLOW,
                    deduction = 12,
                    affectedIndices = listOf(invertedAt, invertedAt + 1),
                    exerciseIds = listOf(workout.exercises[invertedAt].exercise.id, workout.exercises[invertedAt + 1].exercise.id),
                    textArg = roles[invertedAt],
                    secondaryTextArg = roles[invertedAt + 1],
                    fix = CritiqueFix.ReorderForFlow
                )
            )
        }

        // 4. SUPERSET AGONIST-CLASH CHECK
        val supersetGroups = workout.exercises.withIndex()
            .filter { !it.value.supersetGroup.isNullOrBlank() }
            .groupBy { it.value.supersetGroup!!.take(1) }
        supersetGroups.forEach { (prefix, members) ->
            if (members.size >= 2) {
                val a = members[0].value.exercise
                val b = members[1].value.exercise
                val primaryA = a.muscles.firstOrNull()
                val primaryB = b.muscles.firstOrNull()
                if (a.pattern == b.pattern || (primaryA != null && primaryA == primaryB)) {
                    findings.add(
                        CritiqueFinding(
                            id = "str_ss_clash_$prefix",
                            code = CritiqueFindingCode.STRENGTH_SUPERSET_CLASH,
                            severity = CritiqueSeverity.WARNING,
                            category = CritiqueCategory.FATIGUE_AND_FLOW,
                            deduction = 8,
                            affectedIndices = members.map { it.index },
                            exerciseIds = members.map { it.value.exercise.id },
                            textArg = prefix,
                            fix = CritiqueFix.UnlinkClashingSuperset(prefix)
                        )
                    )
                }
            }
        }

        // 5. GOAL ALIGNMENT & DURATION ESTIMATE
        var estSeconds = 180 // warmup/setup baseline
        val handledSupersets = mutableSetOf<String>()
        workout.exercises.forEachIndexed { idx, slot ->
            val sets = slot.sets ?: 3
            val rest = slot.restSeconds ?: 90
            val group = slot.supersetGroup?.take(1)
            if (group != null && (supersetGroups[group]?.size ?: 0) >= 2) {
                if (handledSupersets.add(group)) {
                    val pair = supersetGroups[group]!!
                    val pairSets = pair.maxOf { it.value.sets ?: 3 }
                    val pairRest = pair.maxOf { it.value.restSeconds ?: 75 }
                    estSeconds += pairSets * (35 * pair.size + pairRest) + 60
                }
            } else {
                estSeconds += sets * (35 + rest) + 60
            }

            // Goal rep/rest alignment check for primary/compound lifts
            val role = roles[idx]
            val repNum = StrengthSessionEngine.parseDefaultReps(slot.repRange ?: slot.reps.asDisplay())
            val expected = StrengthGenerator.defaultPrescription(goal, role, workout.difficulty, idx == 0)
            val isGoalMismatch = when (goal) {
                "Strength" -> (role == "primary" && (repNum > 8 || rest < 120))
                "Hypertrophy" -> (role in setOf("primary", "compound") && (repNum < 5 || repNum > 18))
                "Endurance" -> (repNum < 10 || rest > 120)
                else -> false
            }
            if (isGoalMismatch) {
                findings.add(
                    CritiqueFinding(
                        id = "str_goal_$idx",
                        code = CritiqueFindingCode.STRENGTH_GOAL_MISMATCH,
                        severity = CritiqueSeverity.SUGGESTION,
                        category = CritiqueCategory.PACING_AND_FORMAT,
                        deduction = 5,
                        affectedIndices = listOf(idx),
                        exerciseIds = listOf(slot.exercise.id),
                        textArg = goal,
                        fix = CritiqueFix.AlignStrengthPrescription(
                            index = idx,
                            sets = expected.sets,
                            repRange = expected.repRange,
                            restSeconds = expected.restSeconds,
                            rpeTarget = expected.rpeTarget
                        )
                    )
                )
            }
        }

        val targetCapSec = maxOf(1200, workout.timeCap * 60)
        val capUtilPct = ((estSeconds.toDouble() / targetCapSec) * 100.0).roundToInt()
        if (estSeconds > targetCapSec * 1.25) {
            val fitMin = ((ceil(estSeconds / 60.0 / 5.0).toInt()) * 5).coerceIn(20, 90)
            findings.add(
                CritiqueFinding(
                    id = "str_dur_over",
                    code = CritiqueFindingCode.STRENGTH_DURATION_OVER,
                    severity = CritiqueSeverity.WARNING,
                    category = CritiqueCategory.PACING_AND_FORMAT,
                    deduction = 9,
                    primaryValue = estSeconds,
                    secondaryValue = targetCapSec,
                    fix = if (fitMin > workout.timeCap) CritiqueFix.AdjustTimeCap(fitMin) else null
                )
            )
        } else if (estSeconds < targetCapSec * 0.45 && workout.timeCap >= 35) {
            val fitMin = ((ceil(estSeconds / 60.0 / 5.0).toInt()) * 5).coerceIn(20, 90)
            findings.add(
                CritiqueFinding(
                    id = "str_dur_under",
                    code = CritiqueFindingCode.STRENGTH_DURATION_UNDER,
                    severity = CritiqueSeverity.SUGGESTION,
                    category = CritiqueCategory.PACING_AND_FORMAT,
                    deduction = 4,
                    primaryValue = estSeconds,
                    secondaryValue = targetCapSec,
                    fix = if (fitMin < workout.timeCap) CritiqueFix.AdjustTimeCap(fitMin) else null
                )
            )
        }

        // 6. MUSCLE VOLUME & ANTAGONIST BALANCE
        val patternCounts = linkedMapOf<String, Int>()
        val intensityCounts = linkedMapOf<String, Int>()
        val muscleSetCounts = linkedMapOf<String, Int>()
        var totalHardSets = 0
        workout.exercises.forEach { slot ->
            val sets = slot.sets ?: 3
            totalHardSets += sets
            val p = slot.exercise.pattern.ifEmpty { "Other" }
            patternCounts[p] = (patternCounts[p] ?: 0) + 1
            intensityCounts[slot.exercise.intensity] = (intensityCounts[slot.exercise.intensity] ?: 0) + 1
            slot.exercise.muscles.firstOrNull()?.let { primaryMuscle ->
                muscleSetCounts[primaryMuscle] = (muscleSetCounts[primaryMuscle] ?: 0) + sets
            }
        }
        val overloadedMuscle = muscleSetCounts.entries.firstOrNull { it.value > 16 }
        if (overloadedMuscle != null) {
            findings.add(
                CritiqueFinding(
                    id = "str_muscle_overload",
                    code = CritiqueFindingCode.STRENGTH_MUSCLE_OVERLOAD,
                    severity = CritiqueSeverity.WARNING,
                    category = CritiqueCategory.MOVEMENT_BALANCE,
                    deduction = 8,
                    primaryValue = overloadedMuscle.value,
                    textArg = overloadedMuscle.key
                )
            )
        }
        val pushCount = patternCounts["Push"] ?: 0
        val pullCount = patternCounts["Pull"] ?: 0
        val split = workout.strengthSplit ?: workout.template
        if (split in setOf("Full Body", "Upper") && workout.exercises.size >= 3 &&
            abs(pushCount - pullCount) >= 2 && (pushCount == 0 || pullCount == 0)
        ) {
            findings.add(
                CritiqueFinding(
                    id = "str_antag",
                    code = CritiqueFindingCode.STRENGTH_ANTAGONIST_IMBALANCE,
                    severity = CritiqueSeverity.WARNING,
                    category = CritiqueCategory.MOVEMENT_BALANCE,
                    deduction = 8,
                    primaryValue = pushCount,
                    secondaryValue = pullCount
                )
            )
        }

        // 7. RECENT HISTORY & WARMUP
        val recentOverlapIds = if (options.checkRecentHistory) {
            val recentFlat = recentExerciseIds.take(3).flatten().toSet()
            workout.exercises.map { it.exercise.id }.filter { it in recentFlat }.toSet()
        } else {
            emptySet()
        }
        if (recentOverlapIds.size >= 2) {
            val firstIdx = workout.exercises.indexOfFirst { it.exercise.id in recentOverlapIds }
            val rep = if (firstIdx >= 0) {
                WorkoutFixer.findSafeReplacement(
                    workout.exercises[firstIdx].exercise,
                    existingIds + recentOverlapIds,
                    workout,
                    effectiveCfg,
                    allExercises,
                    forbiddenTags
                )
            } else null
            findings.add(
                CritiqueFinding(
                    id = "str_recent",
                    code = CritiqueFindingCode.RECENT_HISTORY_OVERLAP,
                    severity = CritiqueSeverity.SUGGESTION,
                    category = CritiqueCategory.RECOVERY_AND_VARIETY,
                    deduction = min(6, 2 * recentOverlapIds.size),
                    affectedIndices = workout.exercises.indices.filter { workout.exercises[it].exercise.id in recentOverlapIds },
                    exerciseIds = recentOverlapIds.toList(),
                    primaryValue = recentOverlapIds.size,
                    fix = if (firstIdx >= 0 && rep != null) CritiqueFix.SwapExercise(firstIdx, rep.id) else null
                )
            )
        }
        if (options.checkRecentHistory && weeklySummary.sessionsLast7 > 0) {
            findings.addAll(
                WeeklyLoadAnalyzer.evaluateAgainstWorkout(
                    workout = workout,
                    summary = weeklySummary,
                    config = effectiveCfg,
                    allExercises = allExercises,
                    forbiddenTags = forbiddenTags
                )
            )
        }
        if (workout.warmup.isEmpty() && roles.any { it == "primary" }) {
            findings.add(
                CritiqueFinding(
                    id = "str_warmup",
                    code = CritiqueFindingCode.MISSING_WARMUP,
                    severity = CritiqueSeverity.SUGGESTION,
                    category = CritiqueCategory.RECOVERY_AND_VARIETY,
                    deduction = 4,
                    fix = CritiqueFix.AttachWarmup
                )
            )
        }

        WorkoutAnalyzerSupport.addPositiveStrengths(
            findings = findings,
            isStrength = true,
            checkSafety = options.checkEquipmentAndInjuries,
            hasRecent = options.checkRecentHistory && recentExerciseIds.isNotEmpty(),
            hasWeeklyHistory = options.checkRecentHistory && weeklySummary.sessionsLast7 >= 2
        )

        val metrics = WorkoutMetrics(
            estimatedWorkSeconds = estSeconds,
            targetCapSeconds = targetCapSec,
            capUtilizationPercent = capUtilPct,
            patternCounts = patternCounts,
            pushCount = pushCount,
            pullCount = pullCount,
            intensityCounts = intensityCounts,
            clashTransitions = emptyList(),
            muscleSetCounts = muscleSetCounts,
            totalHardSets = totalHardSets,
            recentOverlapIds = recentOverlapIds,
            weeklyLoad = weeklySummary
        )
        return WorkoutAnalyzerSupport.finalizeCritique(findings, metrics)
    }
}
