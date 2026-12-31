package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutConfigConstants
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure-Kotlin WOD critique rule engine (conditioning formats, pacing, clashes, balance, readiness, recovery).
 */
internal object WodWorkoutAnalyzer {
    private data class PacingSummary(
        val estimatedWorkSec: Int,
        val capUtilizationPct: Int,
        val perStationEmomSec: List<Int> = emptyList(),
        val parsedLadderReps: Int? = null,
        val parsedLadderRounds: Int? = null
    )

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
        val existingIds = (workout.exercises.map { it.exercise.id } + listOfNotNull(workout.buyIn?.exercise?.id)).toSet()
        val effectiveCfg = config.copy(
            duration = workout.timeCap,
            difficulty = workout.difficulty,
            focus = workout.focus,
            isPartner = workout.isPartner
        )

        // 1. SAFETY & GEAR (Profile check)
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

        // 2. DUPLICATES
        val seenIds = mutableSetOf<String>()
        workout.buyIn?.let { seenIds.add(it.exercise.id) }
        workout.exercises.forEachIndexed { idx, slot ->
            if (!seenIds.add(slot.exercise.id)) {
                val rep = WorkoutFixer.findSafeReplacement(slot.exercise, existingIds, workout, effectiveCfg, allExercises, forbiddenTags)
                findings.add(
                    CritiqueFinding(
                        id = "dup_$idx",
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
        }

        // 3. BUY-IN HYGIENE
        val buyIn = workout.buyIn
        val buyInSec = buyIn?.let { ScalingEngine.estimateSlotSeconds(it, workout.difficulty, workout.isPartner) } ?: 0.0
        if (buyIn != null) {
            if (workout.template in WorkoutConfigConstants.INTERVAL_TEMPLATES) {
                findings.add(
                    CritiqueFinding(
                        id = "buyin_interval",
                        code = CritiqueFindingCode.INVALID_BUY_IN_FORMAT,
                        severity = CritiqueSeverity.CRITICAL,
                        category = CritiqueCategory.PACING_AND_FORMAT,
                        deduction = 15,
                        exerciseIds = listOf(buyIn.exercise.id),
                        textArg = workout.template,
                        fix = CritiqueFix.RemoveInvalidBuyIn
                    )
                )
            } else {
                if (buyIn.exercise.id in WorkoutConfigConstants.BUY_IN_EXCLUDED_IDS || buyIn.exercise.intensity == "VeryHigh") {
                    val rep = WorkoutFixer.findSafeReplacement(buyIn.exercise, existingIds, workout, effectiveCfg, allExercises, forbiddenTags, forBuyIn = true)
                    findings.add(
                        CritiqueFinding(
                            id = "buyin_excl",
                            code = CritiqueFindingCode.BUY_IN_EXCLUDED_MOVE,
                            severity = CritiqueSeverity.WARNING,
                            category = CritiqueCategory.PACING_AND_FORMAT,
                            deduction = 8,
                            exerciseIds = listOf(buyIn.exercise.id),
                            fix = rep?.let { CritiqueFix.SwapExercise(-1, it.id, isBuyIn = true) }
                                ?: CritiqueFix.RemoveInvalidBuyIn
                        )
                    )
                }
                val maxBuyInSec = workout.timeCap * 60.0 * 0.25
                if (buyInSec > maxBuyInSec && workout.timeCap > 0) {
                    val trimmed = WorkoutFixer.trimRepsToTargetSeconds(buyIn, workout.timeCap * 60.0 * 0.20, workout.difficulty, workout.isPartner)
                    findings.add(
                        CritiqueFinding(
                            id = "buyin_long",
                            code = CritiqueFindingCode.BUY_IN_TOO_LONG,
                            severity = CritiqueSeverity.WARNING,
                            category = CritiqueCategory.PACING_AND_FORMAT,
                            deduction = 7,
                            exerciseIds = listOf(buyIn.exercise.id),
                            primaryValue = buyInSec.roundToInt(),
                            secondaryValue = workout.timeCap * 60,
                            fix = trimmed?.let { CritiqueFix.ScaleReps(-1, it, isBuyIn = true) }
                        )
                    )
                }
            }
        }

        // 4. FORMAT & PACING METRICS + CHECKS
        val targetCapSec = maxOf(60, workout.timeCap * 60)
        val pacing = evaluateFormatPacing(
            workout = workout,
            effectiveCfg = effectiveCfg,
            allExercises = allExercises,
            existingIds = existingIds,
            forbiddenTags = forbiddenTags,
            buyInSec = buyInSec,
            targetCapSec = targetCapSec,
            findings = findings
        )

        // 5. FATIGUE & FLOW: Adjacent same-pattern and CLASH_TAGS (including Buy-In -> slot 0)
        val clashTransitions = WorkoutAnalyzerSupport.computeClashTransitions(workout.exercises, buyIn?.exercise)
        val hasReorderingBenefit = workout.exercises.size >= 3 &&
            WorkoutAnalyzerSupport.clashCost(WorkoutFixer.optimizeWodOrder(workout.exercises, buyIn?.exercise), buyIn?.exercise) <
            WorkoutAnalyzerSupport.clashCost(workout.exercises, buyIn?.exercise)

        val samePatternTransitions = clashTransitions.filter { it.samePattern != null }
        val clashTagOnlyTransitions = clashTransitions.filter { it.samePattern == null && it.sharedClashTags.isNotEmpty() }

        samePatternTransitions.forEachIndexed { i, tr ->
            findings.add(
                CritiqueFinding(
                    id = "adj_pattern_$i",
                    code = CritiqueFindingCode.ADJACENT_SAME_PATTERN,
                    severity = CritiqueSeverity.WARNING,
                    category = CritiqueCategory.FATIGUE_AND_FLOW,
                    deduction = 9,
                    affectedIndices = listOfNotNull(if (tr.fromBuyIn) null else tr.fromIndex, tr.toIndex),
                    exerciseIds = listOf(tr.fromExerciseId, tr.toExerciseId),
                    textArg = tr.samePattern.orEmpty(),
                    fix = if (hasReorderingBenefit) CritiqueFix.ReorderForFlow else null
                )
            )
        }
        clashTagOnlyTransitions.forEachIndexed { i, tr ->
            findings.add(
                CritiqueFinding(
                    id = "adj_clash_$i",
                    code = CritiqueFindingCode.ADJACENT_CLASH_TAGS,
                    severity = CritiqueSeverity.WARNING,
                    category = CritiqueCategory.FATIGUE_AND_FLOW,
                    deduction = 6,
                    affectedIndices = listOfNotNull(if (tr.fromBuyIn) null else tr.fromIndex, tr.toIndex),
                    exerciseIds = listOf(tr.fromExerciseId, tr.toExerciseId),
                    tags = tr.sharedClashTags,
                    fix = if (hasReorderingBenefit) CritiqueFix.ReorderForFlow else null
                )
            )
        }

        // 6. MOVEMENT BALANCE
        val patternCounts = linkedMapOf<String, Int>()
        val intensityCounts = linkedMapOf<String, Int>()
        workout.exercises.forEach { slot ->
            val p = slot.exercise.pattern.ifEmpty { "Other" }
            patternCounts[p] = (patternCounts[p] ?: 0) + 1
            intensityCounts[slot.exercise.intensity] = (intensityCounts[slot.exercise.intensity] ?: 0) + 1
        }
        val pushCount = patternCounts["Push"] ?: 0
        val pullCount = patternCounts["Pull"] ?: 0
        if (workout.exercises.size >= 3 && abs(pushCount - pullCount) >= 2 && (pushCount == 0 || pullCount == 0)) {
            findings.add(
                CritiqueFinding(
                    id = "push_pull_skew",
                    code = CritiqueFindingCode.PUSH_PULL_IMBALANCE,
                    severity = CritiqueSeverity.SUGGESTION,
                    category = CritiqueCategory.MOVEMENT_BALANCE,
                    deduction = 6,
                    primaryValue = pushCount,
                    secondaryValue = pullCount
                )
            )
        }
        val dominant = patternCounts.maxByOrNull { it.value }
        if (workout.exercises.size >= 3 && dominant != null && dominant.value > workout.exercises.size / 2.0 &&
            workout.focus == "Balanced"
        ) {
            findings.add(
                CritiqueFinding(
                    id = "pattern_stack",
                    code = CritiqueFindingCode.SINGLE_PATTERN_STACK,
                    severity = CritiqueSeverity.WARNING,
                    category = CritiqueCategory.MOVEMENT_BALANCE,
                    deduction = 8,
                    primaryValue = dominant.value,
                    secondaryValue = workout.exercises.size,
                    textArg = dominant.key
                )
            )
        }

        // 7. DIFFICULTY READINESS
        val veryHighIndices = workout.exercises.withIndex().filter { it.value.exercise.intensity == "VeryHigh" }.map { it.index }
        val maxVeryHigh = when {
            workout.difficulty != "Rx" -> 0
            workout.timeCap <= 10 || workout.exercises.size <= 3 || workout.template in setOf("Tabata", "Death By") -> 1
            else -> 2
        }
        val skillMismatches = workout.exercises.withIndex().filter { (_, slot) ->
            when (workout.difficulty) {
                "Beginner" -> slot.exercise.intensity == "VeryHigh" || "skill" in slot.exercise.tags ||
                    ScalingEngine.getSubstitution(slot.exercise.id, "Beginner") != null
                "Scaled" -> slot.exercise.intensity == "VeryHigh" ||
                    ScalingEngine.getSubstitution(slot.exercise.id, "Scaled") != null
                else -> false
            }
        }
        if (skillMismatches.isNotEmpty()) {
            findings.add(
                CritiqueFinding(
                    id = "diff_skill",
                    code = CritiqueFindingCode.DIFFICULTY_SKILL_MISMATCH,
                    severity = CritiqueSeverity.WARNING,
                    category = CritiqueCategory.DIFFICULTY_READINESS,
                    deduction = min(15, 7 * skillMismatches.size),
                    affectedIndices = skillMismatches.map { it.index },
                    exerciseIds = skillMismatches.map { it.value.exercise.id },
                    textArg = workout.difficulty,
                    fix = CritiqueFix.ApplyDifficultySubstitutions
                )
            )
        } else if (workout.difficulty == "Rx" && veryHighIndices.size > maxVeryHigh) {
            val swapIdx = veryHighIndices.last()
            val rep = WorkoutFixer.findSafeReplacement(workout.exercises[swapIdx].exercise, existingIds, workout, effectiveCfg, allExercises, forbiddenTags)
            findings.add(
                CritiqueFinding(
                    id = "diff_vh_cap",
                    code = CritiqueFindingCode.DIFFICULTY_VERY_HIGH_EXCESS,
                    severity = CritiqueSeverity.WARNING,
                    category = CritiqueCategory.DIFFICULTY_READINESS,
                    deduction = 8,
                    affectedIndices = veryHighIndices,
                    exerciseIds = veryHighIndices.map { workout.exercises[it].exercise.id },
                    primaryValue = veryHighIndices.size,
                    secondaryValue = maxVeryHigh,
                    fix = rep?.let { CritiqueFix.SwapExercise(swapIdx, it.id) }
                )
            )
        }

        // 8. RECOVERY & WARMUP
        val recentOverlapIds = if (options.checkRecentHistory) {
            val recentFlat = recentExerciseIds.take(3).flatten().toSet()
            workout.exercises.map { it.exercise.id }.filter { it in recentFlat }.toSet()
        } else {
            emptySet()
        }
        if (recentOverlapIds.isNotEmpty()) {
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
                    id = "recent_overlap",
                    code = CritiqueFindingCode.RECENT_HISTORY_OVERLAP,
                    severity = CritiqueSeverity.SUGGESTION,
                    category = CritiqueCategory.RECOVERY_AND_VARIETY,
                    deduction = min(6, 3 * recentOverlapIds.size),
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
        val hasDemandingMoves = workout.exercises.any { it.exercise.intensity in setOf("High", "VeryHigh") } || workout.timeCap >= 12
        if (workout.warmup.isEmpty() && hasDemandingMoves) {
            findings.add(
                CritiqueFinding(
                    id = "missing_warmup",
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
            isStrength = false,
            checkSafety = options.checkEquipmentAndInjuries,
            hasRecent = options.checkRecentHistory && recentExerciseIds.isNotEmpty(),
            hasWeeklyHistory = options.checkRecentHistory && weeklySummary.sessionsLast7 >= 2
        )

        val metrics = WorkoutMetrics(
            estimatedWorkSeconds = pacing.estimatedWorkSec,
            targetCapSeconds = targetCapSec,
            capUtilizationPercent = pacing.capUtilizationPct,
            perStationEmomSeconds = pacing.perStationEmomSec,
            patternCounts = patternCounts,
            pushCount = pushCount,
            pullCount = pullCount,
            intensityCounts = intensityCounts,
            clashTransitions = clashTransitions,
            recentOverlapIds = recentOverlapIds,
            parsedLadderTotalReps = pacing.parsedLadderReps,
            parsedLadderRounds = pacing.parsedLadderRounds,
            weeklyLoad = weeklySummary
        )
        return WorkoutAnalyzerSupport.finalizeCritique(findings, metrics)
    }

    private fun evaluateFormatPacing(
        workout: Workout,
        effectiveCfg: WorkoutConfig,
        allExercises: List<Exercise>,
        existingIds: Set<String>,
        forbiddenTags: Set<String>,
        buyInSec: Double,
        targetCapSec: Int,
        findings: MutableList<CritiqueFinding>
    ): PacingSummary = when (workout.template) {
        "EMOM" -> {
            val rounds = workout.rounds ?: workout.timeCap
            val stationLimit = if (workout.difficulty == "Beginner") 35 else 40
            val stationSecs = workout.exercises.map { slot ->
                ScalingEngine.estimateWorkSeconds(slot.exercise, slot.reps, workout.difficulty, false).roundToInt()
            }
            val avgStation = if (stationSecs.isNotEmpty()) stationSecs.average() else 0.0

            if (workout.exercises.size > rounds) {
                findings.add(
                    CritiqueFinding(
                        id = "emom_unreached",
                        code = CritiqueFindingCode.INTERVAL_UNREACHED_STATIONS,
                        severity = CritiqueSeverity.CRITICAL,
                        category = CritiqueCategory.PACING_AND_FORMAT,
                        deduction = 18,
                        primaryValue = workout.exercises.size,
                        secondaryValue = rounds,
                        textArg = "EMOM",
                        fix = CritiqueFix.AdjustTimeCap(workout.exercises.size * 2, workout.exercises.size * 2)
                    )
                )
            } else if (workout.exercises.size > 1 && rounds % workout.exercises.size != 0) {
                val snapped = ceil(rounds.toDouble() / workout.exercises.size).toInt() * workout.exercises.size
                findings.add(
                    CritiqueFinding(
                        id = "emom_uneven",
                        code = CritiqueFindingCode.INTERVAL_UNEVEN_ROTATION,
                        severity = CritiqueSeverity.SUGGESTION,
                        category = CritiqueCategory.PACING_AND_FORMAT,
                        deduction = 4,
                        primaryValue = rounds,
                        secondaryValue = workout.exercises.size,
                        textArg = "EMOM",
                        fix = CritiqueFix.AdjustTimeCap(snapped, snapped)
                    )
                )
            }

            workout.exercises.forEachIndexed { idx, slot ->
                val sec = stationSecs[idx]
                if (sec > stationLimit) {
                    val isSevere = sec > 52
                    val cappedReps = EmomStrategy.scaleReps(slot.reps, slot.exercise, workout.difficulty, workout.timeCap)
                    val fixReps = if (cappedReps != slot.reps) cappedReps
                    else WorkoutFixer.trimRepsToTargetSeconds(slot, stationLimit.toDouble(), workout.difficulty, false)
                    findings.add(
                        CritiqueFinding(
                            id = "emom_over_$idx",
                            code = CritiqueFindingCode.EMOM_STATION_OVER_BUDGET,
                            severity = if (isSevere) CritiqueSeverity.CRITICAL else CritiqueSeverity.WARNING,
                            category = CritiqueCategory.PACING_AND_FORMAT,
                            deduction = if (isSevere) 15 else 9,
                            affectedIndices = listOf(idx),
                            exerciseIds = listOf(slot.exercise.id),
                            primaryValue = sec,
                            secondaryValue = stationLimit,
                            fix = fixReps?.let { CritiqueFix.ScaleReps(idx, it) }
                        )
                    )
                }
            }
            PacingSummary(
                estimatedWorkSec = (avgStation * rounds).roundToInt(),
                capUtilizationPct = ((avgStation / 60.0) * 100.0).roundToInt(),
                perStationEmomSec = stationSecs
            )
        }

        "Tabata" -> {
            val mins = workout.timeCap
            val rounds = workout.rounds ?: (mins * 2)
            if (mins !in 4..20) {
                val clamped = mins.coerceIn(4, 20)
                findings.add(
                    CritiqueFinding(
                        id = "tabata_cap",
                        code = CritiqueFindingCode.TABATA_CAP_OUT_OF_RANGE,
                        severity = CritiqueSeverity.WARNING,
                        category = CritiqueCategory.PACING_AND_FORMAT,
                        deduction = 10,
                        primaryValue = mins,
                        fix = CritiqueFix.AdjustTimeCap(clamped, clamped * 2)
                    )
                )
            }
            if (workout.exercises.size > rounds) {
                val neededMin = ceil(workout.exercises.size / 2.0).toInt().coerceIn(4, 20)
                findings.add(
                    CritiqueFinding(
                        id = "tabata_unreached",
                        code = CritiqueFindingCode.INTERVAL_UNREACHED_STATIONS,
                        severity = CritiqueSeverity.CRITICAL,
                        category = CritiqueCategory.PACING_AND_FORMAT,
                        deduction = 18,
                        primaryValue = workout.exercises.size,
                        secondaryValue = rounds,
                        textArg = "Tabata",
                        fix = CritiqueFix.AdjustTimeCap(neededMin, neededMin * 2)
                    )
                )
            } else if (workout.exercises.size > 1 && rounds % workout.exercises.size != 0) {
                val neededRounds = ceil(rounds.toDouble() / workout.exercises.size).toInt() * workout.exercises.size
                val neededMin = ceil(neededRounds / 2.0).toInt().coerceIn(4, 20)
                if ((neededMin * 2) % workout.exercises.size == 0) {
                    findings.add(
                        CritiqueFinding(
                            id = "tabata_uneven",
                            code = CritiqueFindingCode.INTERVAL_UNEVEN_ROTATION,
                            severity = CritiqueSeverity.SUGGESTION,
                            category = CritiqueCategory.PACING_AND_FORMAT,
                            deduction = 4,
                            primaryValue = rounds,
                            secondaryValue = workout.exercises.size,
                            textArg = "Tabata",
                            fix = CritiqueFix.AdjustTimeCap(neededMin, neededMin * 2)
                        )
                    )
                }
            }
            workout.exercises.forEachIndexed { idx, slot ->
                if (slot.exercise.id in WorkoutConfigConstants.TABATA_EXCLUDED_IDS) {
                    val rep = WorkoutFixer.findSafeReplacement(slot.exercise, existingIds, workout, effectiveCfg, allExercises, forbiddenTags)
                    findings.add(
                        CritiqueFinding(
                            id = "tabata_slow_$idx",
                            code = CritiqueFindingCode.TABATA_SLOW_MOVE,
                            severity = CritiqueSeverity.WARNING,
                            category = CritiqueCategory.PACING_AND_FORMAT,
                            deduction = 10,
                            affectedIndices = listOf(idx),
                            exerciseIds = listOf(slot.exercise.id),
                            fix = rep?.let { CritiqueFix.SwapExercise(idx, it.id) }
                        )
                    )
                }
            }
            PacingSummary(estimatedWorkSec = rounds * 20, capUtilizationPct = 67)
        }

        "Death By" -> {
            val maxCap = if (workout.isPartner) 20 else 15
            if (workout.exercises.size > 1) {
                val bestIdx = workout.exercises.indexOfFirst {
                    !ScalingEngine.usesFixedPrescription(it.exercise) &&
                        "skill" !in it.exercise.tags && it.exercise.intensity != "VeryHigh"
                }.takeIf { it >= 0 } ?: 0
                findings.add(
                    CritiqueFinding(
                        id = "deathby_multi",
                        code = CritiqueFindingCode.DEATH_BY_MULTI_MOVE,
                        severity = CritiqueSeverity.CRITICAL,
                        category = CritiqueCategory.PACING_AND_FORMAT,
                        deduction = 20,
                        primaryValue = workout.exercises.size,
                        fix = CritiqueFix.TrimDeathByToSingle(bestIdx)
                    )
                )
            }
            if (workout.timeCap > maxCap) {
                findings.add(
                    CritiqueFinding(
                        id = "deathby_cap",
                        code = CritiqueFindingCode.DEATH_BY_LONG_CAP,
                        severity = CritiqueSeverity.WARNING,
                        category = CritiqueCategory.PACING_AND_FORMAT,
                        deduction = 8,
                        primaryValue = workout.timeCap,
                        secondaryValue = maxCap,
                        fix = CritiqueFix.AdjustTimeCap(maxCap, maxCap)
                    )
                )
            }
            workout.exercises.forEachIndexed { idx, slot ->
                if (ScalingEngine.usesFixedPrescription(slot.exercise)) {
                    val rep = WorkoutFixer.findSafeReplacement(slot.exercise, existingIds, workout, effectiveCfg, allExercises, forbiddenTags)
                    findings.add(
                        CritiqueFinding(
                            id = "deathby_fixed_$idx",
                            code = CritiqueFindingCode.DEATH_BY_FIXED_MOVE,
                            severity = CritiqueSeverity.CRITICAL,
                            category = CritiqueCategory.PACING_AND_FORMAT,
                            deduction = 18,
                            affectedIndices = listOf(idx),
                            exerciseIds = listOf(slot.exercise.id),
                            fix = rep?.let { CritiqueFix.SwapExercise(idx, it.id) }
                        )
                    )
                } else if ("skill" in slot.exercise.tags || slot.exercise.intensity == "VeryHigh") {
                    val rep = WorkoutFixer.findSafeReplacement(slot.exercise, existingIds, workout, effectiveCfg, allExercises, forbiddenTags)
                    findings.add(
                        CritiqueFinding(
                            id = "deathby_skill_$idx",
                            code = CritiqueFindingCode.DEATH_BY_HIGH_SKILL,
                            severity = CritiqueSeverity.WARNING,
                            category = CritiqueCategory.DIFFICULTY_READINESS,
                            deduction = 10,
                            affectedIndices = listOf(idx),
                            exerciseIds = listOf(slot.exercise.id),
                            fix = rep?.let { CritiqueFix.SwapExercise(idx, it.id) }
                        )
                    )
                }
            }
            PacingSummary(estimatedWorkSec = (targetCapSec * 0.72).roundToInt(), capUtilizationPct = 72)
        }

        "RFT" -> {
            val rounds = maxOf(1, workout.rounds ?: 4)
            val roundSec = workout.exercises.sumOf {
                ScalingEngine.estimateSlotSeconds(it, workout.difficulty, workout.isPartner)
            }
            val totalSec = buyInSec + rounds * roundSec
            val estimatedWorkSec = totalSec.roundToInt()

            if (totalSec > targetCapSec * 0.96) {
                val avail = maxOf(60.0, targetCapSec * 0.82 - buyInSec)
                val fitRounds = floor(avail / maxOf(30.0, roundSec)).toInt().coerceIn(2, 10)
                val fix = if (fitRounds != rounds && fitRounds >= 2) {
                    CritiqueFix.AdjustRounds(fitRounds)
                } else {
                    val neededCap = ceil(totalSec / (60.0 * 0.85)).toInt().coerceIn(5, 120)
                    CritiqueFix.AdjustTimeCap(neededCap)
                }
                val severe = totalSec > targetCapSec * 1.25
                findings.add(
                    CritiqueFinding(
                        id = "rft_over",
                        code = CritiqueFindingCode.WORKOUT_OVER_CAP,
                        severity = if (severe) CritiqueSeverity.CRITICAL else CritiqueSeverity.WARNING,
                        category = CritiqueCategory.PACING_AND_FORMAT,
                        deduction = if (severe) 16 else 10,
                        primaryValue = estimatedWorkSec,
                        secondaryValue = targetCapSec,
                        fix = fix
                    )
                )
            } else if (totalSec < targetCapSec * 0.40 && workout.timeCap >= 8) {
                val avail = maxOf(60.0, targetCapSec * 0.78 - buyInSec)
                val fitRounds = floor(avail / maxOf(30.0, roundSec)).toInt().coerceIn(2, 10)
                findings.add(
                    CritiqueFinding(
                        id = "rft_under",
                        code = CritiqueFindingCode.WORKOUT_UNDER_CAP,
                        severity = CritiqueSeverity.SUGGESTION,
                        category = CritiqueCategory.PACING_AND_FORMAT,
                        deduction = 5,
                        primaryValue = estimatedWorkSec,
                        secondaryValue = targetCapSec,
                        fix = if (fitRounds > rounds) CritiqueFix.AdjustRounds(fitRounds) else null
                    )
                )
            }
            PacingSummary(
                estimatedWorkSec = estimatedWorkSec,
                capUtilizationPct = ((totalSec / targetCapSec) * 100.0).roundToInt()
            )
        }

        "Chipper" -> {
            val totalSec = buyInSec + workout.exercises.sumOf {
                ScalingEngine.estimateSlotSeconds(it, workout.difficulty, workout.isPartner)
            }
            val estimatedWorkSec = totalSec.roundToInt()
            if (totalSec > targetCapSec * 0.96) {
                val heaviestIdx = workout.exercises.indices.maxByOrNull {
                    ScalingEngine.estimateSlotSeconds(workout.exercises[it], workout.difficulty, workout.isPartner)
                } ?: 0
                val excess = totalSec - targetCapSec * 0.82
                val slotSec = ScalingEngine.estimateWorkSeconds(
                    workout.exercises[heaviestIdx].exercise,
                    workout.exercises[heaviestIdx].reps,
                    workout.difficulty,
                    workout.isPartner
                )
                val trimmed = WorkoutFixer.trimRepsToTargetSeconds(
                    workout.exercises[heaviestIdx],
                    maxOf(20.0, slotSec - excess),
                    workout.difficulty,
                    workout.isPartner
                )
                val neededCap = ceil(totalSec / (60.0 * 0.85)).toInt().coerceIn(5, 120)
                val severe = totalSec > targetCapSec * 1.25
                findings.add(
                    CritiqueFinding(
                        id = "chipper_over",
                        code = CritiqueFindingCode.WORKOUT_OVER_CAP,
                        severity = if (severe) CritiqueSeverity.CRITICAL else CritiqueSeverity.WARNING,
                        category = CritiqueCategory.PACING_AND_FORMAT,
                        deduction = if (severe) 16 else 10,
                        primaryValue = estimatedWorkSec,
                        secondaryValue = targetCapSec,
                        fix = trimmed?.let { CritiqueFix.ScaleReps(heaviestIdx, it) }
                            ?: CritiqueFix.AdjustTimeCap(neededCap)
                    )
                )
            } else if (totalSec < targetCapSec * 0.40 && workout.timeCap >= 8) {
                val fitCap = ceil(totalSec / (60.0 * 0.78)).toInt().coerceIn(5, 120)
                findings.add(
                    CritiqueFinding(
                        id = "chipper_under",
                        code = CritiqueFindingCode.WORKOUT_UNDER_CAP,
                        severity = CritiqueSeverity.SUGGESTION,
                        category = CritiqueCategory.PACING_AND_FORMAT,
                        deduction = 5,
                        primaryValue = estimatedWorkSec,
                        secondaryValue = targetCapSec,
                        fix = if (fitCap < workout.timeCap) CritiqueFix.AdjustTimeCap(fitCap) else null
                    )
                )
            }
            PacingSummary(
                estimatedWorkSec = estimatedWorkSec,
                capUtilizationPct = ((totalSec / targetCapSec) * 100.0).roundToInt()
            )
        }

        "Ladder" -> {
            val parsed = WorkoutAnalyzer.parseLadderScheme(workout.ladderScheme)
                ?: (maxOf(3, workout.rounds ?: 3) to 45)
            val option = LadderStrategy.LadderOption(
                scheme = workout.ladderScheme ?: "21-15-9",
                rounds = parsed.first,
                totalReps = parsed.second
            )
            val pace = ScalingEngine.difficultyPaceFactor(workout.difficulty)
            val partnerDiv = if (workout.isPartner) 1.85 else 1.0
            var ladderWork = 0.0
            for (slot in workout.exercises) {
                ladderWork += if (ScalingEngine.usesFixedPrescription(slot.exercise)) {
                    option.rounds * ScalingEngine.estimateSlotSeconds(slot, workout.difficulty, workout.isPartner)
                } else {
                    option.totalReps * ScalingEngine.secondsPerUnit(slot.exercise) * pace / partnerDiv + option.rounds * 5.0
                }
            }
            val totalSec = buyInSec + ladderWork
            val estimatedWorkSec = totalSec.roundToInt()

            if (totalSec > targetCapSec * 0.96) {
                val bestFit = LadderStrategy.pickFittingScheme(workout.exercises, workout.buyIn, effectiveCfg, workout.timeCap)
                val severe = totalSec > targetCapSec * 1.25
                val fix = if (bestFit.scheme != workout.ladderScheme) {
                    CritiqueFix.AdjustLadderScheme(bestFit.scheme, bestFit.rounds)
                } else {
                    CritiqueFix.AdjustTimeCap(ceil(totalSec / (60.0 * 0.85)).toInt().coerceIn(5, 120))
                }
                findings.add(
                    CritiqueFinding(
                        id = "ladder_over",
                        code = CritiqueFindingCode.WORKOUT_OVER_CAP,
                        severity = if (severe) CritiqueSeverity.CRITICAL else CritiqueSeverity.WARNING,
                        category = CritiqueCategory.PACING_AND_FORMAT,
                        deduction = if (severe) 16 else 10,
                        primaryValue = estimatedWorkSec,
                        secondaryValue = targetCapSec,
                        fix = fix
                    )
                )
            } else if (totalSec < targetCapSec * 0.40 && workout.timeCap >= 8) {
                val bestFit = LadderStrategy.pickFittingScheme(workout.exercises, workout.buyIn, effectiveCfg, workout.timeCap)
                findings.add(
                    CritiqueFinding(
                        id = "ladder_under",
                        code = CritiqueFindingCode.WORKOUT_UNDER_CAP,
                        severity = CritiqueSeverity.SUGGESTION,
                        category = CritiqueCategory.PACING_AND_FORMAT,
                        deduction = 5,
                        primaryValue = estimatedWorkSec,
                        secondaryValue = targetCapSec,
                        fix = if (bestFit.scheme != workout.ladderScheme) {
                            CritiqueFix.AdjustLadderScheme(bestFit.scheme, bestFit.rounds)
                        } else null
                    )
                )
            }
            PacingSummary(
                estimatedWorkSec = estimatedWorkSec,
                capUtilizationPct = ((totalSec / targetCapSec) * 100.0).roundToInt(),
                parsedLadderReps = parsed.second,
                parsedLadderRounds = parsed.first
            )
        }

        else -> {
            // AMRAP: evaluate single-round flow against time cap
            val roundSec = workout.exercises.sumOf {
                ScalingEngine.estimateSlotSeconds(it, workout.difficulty, workout.isPartner)
            }
            val maxRoundSec = min(targetCapSec * 0.55, 330.0)
            if (roundSec > maxRoundSec) {
                val heaviestIdx = workout.exercises.indices.maxByOrNull {
                    ScalingEngine.estimateSlotSeconds(workout.exercises[it], workout.difficulty, workout.isPartner)
                } ?: 0
                val excess = roundSec - min(targetCapSec * 0.42, 270.0)
                val curSlot = workout.exercises[heaviestIdx]
                val curWork = ScalingEngine.estimateWorkSeconds(curSlot.exercise, curSlot.reps, workout.difficulty, workout.isPartner)
                val trimmed = WorkoutFixer.trimRepsToTargetSeconds(curSlot, maxOf(15.0, curWork - excess), workout.difficulty, workout.isPartner)
                findings.add(
                    CritiqueFinding(
                        id = "amrap_long_round",
                        code = CritiqueFindingCode.AMRAP_ROUND_TOO_LONG,
                        severity = CritiqueSeverity.WARNING,
                        category = CritiqueCategory.PACING_AND_FORMAT,
                        deduction = 10,
                        affectedIndices = listOf(heaviestIdx),
                        primaryValue = roundSec.roundToInt(),
                        secondaryValue = maxRoundSec.roundToInt(),
                        fix = trimmed?.let { CritiqueFix.ScaleReps(heaviestIdx, it) }
                    )
                )
            } else if (roundSec < 25.0 && workout.exercises.isNotEmpty()) {
                findings.add(
                    CritiqueFinding(
                        id = "amrap_short_round",
                        code = CritiqueFindingCode.AMRAP_ROUND_TOO_SHORT,
                        severity = CritiqueSeverity.SUGGESTION,
                        category = CritiqueCategory.PACING_AND_FORMAT,
                        deduction = 5,
                        primaryValue = roundSec.roundToInt()
                    )
                )
            }
            PacingSummary(
                estimatedWorkSec = roundSec.roundToInt(),
                capUtilizationPct = if (roundSec > 0.0) ((roundSec / targetCapSec) * 100.0).roundToInt() else 0
            )
        }
    }
}
