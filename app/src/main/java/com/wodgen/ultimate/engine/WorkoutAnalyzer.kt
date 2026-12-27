package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutConfigConstants
import com.wodgen.ultimate.data.WorkoutExercise
import java.util.UUID
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure Kotlin offline Workout Critique & Programming Analyzer.
 * Evaluates any custom, generated, or logged WOD or Strength workout across 6 coaching pillars
 * using WOD Gen's local biomechanics, pacing, safety, and balance rules. Zero Android/Compose imports.
 */
object WorkoutAnalyzer {
    private val ROLE_ORDER = mapOf("primary" to 0, "compound" to 1, "accessory" to 2, "isolation" to 3)
    private val PILLAR_MAX_DEDUCTION = mapOf(
        CritiqueCategory.SAFETY_AND_GEAR to 30,
        CritiqueCategory.PACING_AND_FORMAT to 25,
        CritiqueCategory.FATIGUE_AND_FLOW to 20,
        CritiqueCategory.MOVEMENT_BALANCE to 15,
        CritiqueCategory.DIFFICULTY_READINESS to 15,
        CritiqueCategory.RECOVERY_AND_VARIETY to 15
    )

    /**
     * Parses both catalog schemes ("21-15-9", "10-9-8...1", "2-4-6...14") and custom sequences ("15-12-9", "5-10-15-20").
     * Returns (rounds, totalReps) or null if unparseable.
     */
    fun parseLadderScheme(scheme: String?): Pair<Int, Int>? {
        val raw = scheme?.trim().orEmpty()
        if (raw.isEmpty()) return null
        LadderStrategy.catalog.firstOrNull { it.scheme.equals(raw, ignoreCase = true) }?.let {
            return it.rounds to it.totalReps
        }
        // Ellipsis arithmetic progression e.g. "1-2-3...8" or "10-9-8...1"
        if ("..." in raw) {
            val parts = raw.split("...")
            if (parts.size == 2) {
                val head = Regex("\\d+").findAll(parts[0]).mapNotNull { it.value.toIntOrNull() }.toList()
                val end = Regex("\\d+").find(parts[1])?.value?.toIntOrNull()
                if (head.size >= 2 && end != null) {
                    val step = head[1] - head[0]
                    if (step != 0) {
                        val seq = mutableListOf<Int>()
                        var cur = head[0]
                        var guard = 0
                        while (guard < 40 && ((step > 0 && cur <= end) || (step < 0 && cur >= end))) {
                            if (cur > 0) seq.add(cur)
                            cur += step
                            guard++
                        }
                        if (seq.isNotEmpty()) return seq.size to seq.sum()
                    }
                }
            }
        }
        val nums = Regex("\\d+").findAll(raw).mapNotNull { it.value.toIntOrNull() }.filter { it > 0 }.toList()
        return if (nums.size >= 2) nums.size to nums.sum() else null
    }

    /** Creates a sensible default WorkoutExercise when adding an exercise in the Custom Builder. */
    fun makeCustomWorkoutExercise(
        exercise: Exercise,
        mode: TrainingMode,
        template: String,
        difficulty: String,
        duration: Int,
        isPartner: Boolean,
        ladderScheme: String? = null,
        strengthGoal: String = "Hypertrophy",
        index: Int = 0
    ): WorkoutExercise {
        if (mode == TrainingMode.STRENGTH) {
            val role = StrengthGenerator.effectiveRole(exercise)
            val rx = StrengthGenerator.defaultPrescription(strengthGoal, role, difficulty, index == 0)
            return WorkoutExercise(
                exercise = exercise,
                reps = RepValue.Label("${rx.sets} × ${rx.repRange}"),
                sets = rx.sets,
                repRange = rx.repRange,
                restSeconds = rx.restSeconds,
                supersetGroup = null,
                rpeTarget = rx.rpeTarget,
                role = role
            )
        }
        val effectiveCfg = WorkoutConfig(
            duration = duration,
            difficulty = difficulty,
            isPartner = isPartner
        )
        val reps = when (template) {
            "Tabata" -> RepValue.Label("Max")
            "Death By" -> RepValue.Label("1 + 1 every min")
            "Ladder" -> {
                if (ScalingEngine.usesFixedPrescription(exercise)) {
                    ScalingEngine.scale(exercise, effectiveCfg, "RFT")
                } else {
                    RepValue.Label(ladderScheme?.takeIf { it.isNotBlank() } ?: "21-15-9")
                }
            }
            else -> ScalingEngine.scale(exercise, effectiveCfg, template)
        }
        return WorkoutExercise(exercise = exercise, reps = reps)
    }

    /** Builds a clean starter custom workout skeleton for zero-friction onboarding. */
    fun buildStarterWorkout(
        presetId: String,
        mode: TrainingMode,
        config: WorkoutConfig,
        allExercises: List<Exercise>,
        injuryMap: Map<String, List<String>>
    ): Workout {
        val forbidden = EngineUtils.buildForbiddenTags(config.avoid, injuryMap)
        if (mode == TrainingMode.STRENGTH) {
            val split = when (presetId) {
                "upper" -> "Upper"
                "lower" -> "Lower"
                else -> "Full Body"
            }
            val cfg = config.copy(
                mode = TrainingMode.STRENGTH.id,
                strengthConfig = config.strengthConfig.copy(split = split, numExercises = 4, autoExerciseCount = false)
            )
            return StrengthGenerator.generateWorkout(cfg, allExercises, injuryMap).copy(
                id = "custom-str-${UUID.randomUUID()}",
                title = null
            )
        }
        val (template, count, duration) = when (presetId) {
            "couplet" -> Triple("RFT", 2, 12)
            "emom" -> Triple("EMOM", 3, 12)
            else -> Triple("AMRAP", 3, 15)
        }
        val cfg = config.copy(
            mode = TrainingMode.WOD.id,
            templateType = template,
            numExercises = count,
            duration = duration,
            includeWarmup = config.includeWarmup
        )
        val poolCount = allExercises.count { EngineUtils.isExerciseValid(it, cfg, forbidden, requiredMode = "wod") }
        if (poolCount == 0) {
            return Workout(
                id = "custom-wod-${UUID.randomUUID()}",
                mode = TrainingMode.WOD.id,
                template = template,
                timeCap = duration,
                rounds = if (template == "RFT") 4 else if (template == "EMOM") duration else null,
                difficulty = config.difficulty,
                focus = config.focus
            )
        }
        return WorkoutGenerator.generateWorkout(cfg, allExercises, injuryMap).copy(
            id = "custom-wod-${UUID.randomUUID()}",
            title = null
        )
    }

    fun analyze(
        workout: Workout,
        config: WorkoutConfig,
        options: CritiqueOptions = CritiqueOptions(),
        allExercises: List<Exercise>,
        injuryMap: Map<String, List<String>>,
        recentExerciseIds: List<List<String>> = emptyList(),
        history: List<HistoryEntry> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): WorkoutCritique {
        val weeklySummary = WeeklyLoadAnalyzer.summarize(history, nowMillis)
        if (workout.exercises.isEmpty()) {
            return WorkoutCritique(
                score = 0,
                grade = CritiqueGrade.HIGH_RISK,
                metrics = WorkoutMetrics(
                    targetCapSeconds = workout.timeCap * 60,
                    weeklyLoad = weeklySummary
                ),
                findings = listOf(
                    CritiqueFinding(
                        id = "empty",
                        code = CritiqueFindingCode.EMPTY_WORKOUT,
                        severity = CritiqueSeverity.CRITICAL,
                        category = CritiqueCategory.PACING_AND_FORMAT
                    )
                ),
                isEmpty = true
            )
        }
        return if (TrainingMode.fromId(workout.mode) == TrainingMode.STRENGTH) {
            analyzeStrength(workout, config, options, allExercises, injuryMap, recentExerciseIds, weeklySummary)
        } else {
            analyzeWod(workout, config, options, allExercises, injuryMap, recentExerciseIds, weeklySummary)
        }
    }

    fun applyFix(
        workout: Workout,
        fix: CritiqueFix,
        config: WorkoutConfig,
        allExercises: List<Exercise>,
        injuryMap: Map<String, List<String>>
    ): Workout = WorkoutFixer.applyFix(workout, fix, config, allExercises, injuryMap)

    fun applyAllFixes(
        workout: Workout,
        config: WorkoutConfig,
        options: CritiqueOptions = CritiqueOptions(),
        allExercises: List<Exercise>,
        injuryMap: Map<String, List<String>>,
        recentExerciseIds: List<List<String>> = emptyList(),
        history: List<HistoryEntry> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): Workout = WorkoutFixer.applyAllFixes(workout, config, options, allExercises, injuryMap, recentExerciseIds, history, nowMillis)

    private fun analyzeWod(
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
            checkSafetyAndGear(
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
                            secondaryValue = (workout.timeCap * 60),
                            fix = trimmed?.let { CritiqueFix.ScaleReps(-1, it, isBuyIn = true) }
                        )
                    )
                }
            }
        }

        // 4. FORMAT & PACING METRICS + CHECKS
        val targetCapSec = maxOf(60, workout.timeCap * 60)
        var estimatedWorkSec = 0
        var capUtilizationPct = 0
        var perStationEmomSec = emptyList<Int>()
        var parsedLadderReps: Int? = null
        var parsedLadderRounds: Int? = null

        when (workout.template) {
            "EMOM" -> {
                val rounds = workout.rounds ?: workout.timeCap
                val stationLimit = if (workout.difficulty == "Beginner") 35 else 40
                val stationSecs = workout.exercises.map { slot ->
                    ScalingEngine.estimateWorkSeconds(slot.exercise, slot.reps, workout.difficulty, false).roundToInt()
                }
                perStationEmomSec = stationSecs
                val avgStation = if (stationSecs.isNotEmpty()) stationSecs.average() else 0.0
                estimatedWorkSec = (avgStation * rounds).roundToInt()
                capUtilizationPct = ((avgStation / 60.0) * 100.0).roundToInt()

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
            }

            "Tabata" -> {
                val mins = workout.timeCap
                val rounds = workout.rounds ?: (mins * 2)
                estimatedWorkSec = rounds * 20
                capUtilizationPct = 67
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
            }

            "Death By" -> {
                val maxCap = if (workout.isPartner) 20 else 15
                estimatedWorkSec = (targetCapSec * 0.72).roundToInt()
                capUtilizationPct = 72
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
            }

            "RFT" -> {
                val rounds = maxOf(1, workout.rounds ?: 4)
                val roundSec = workout.exercises.sumOf {
                    ScalingEngine.estimateSlotSeconds(it, workout.difficulty, workout.isPartner)
                }
                val totalSec = buyInSec + rounds * roundSec
                estimatedWorkSec = totalSec.roundToInt()
                capUtilizationPct = ((totalSec / targetCapSec) * 100.0).roundToInt()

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
            }

            "Chipper" -> {
                val totalSec = buyInSec + workout.exercises.sumOf {
                    ScalingEngine.estimateSlotSeconds(it, workout.difficulty, workout.isPartner)
                }
                estimatedWorkSec = totalSec.roundToInt()
                capUtilizationPct = ((totalSec / targetCapSec) * 100.0).roundToInt()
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
            }

            "Ladder" -> {
                val parsed = parseLadderScheme(workout.ladderScheme)
                    ?: (maxOf(3, workout.rounds ?: 3) to 45)
                parsedLadderRounds = parsed.first
                parsedLadderReps = parsed.second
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
                estimatedWorkSec = totalSec.roundToInt()
                capUtilizationPct = ((totalSec / targetCapSec) * 100.0).roundToInt()

                if (totalSec > targetCapSec * 0.96) {
                    val bestFit = LadderStrategy.pickFittingScheme(workout.exercises, buyIn, effectiveCfg, workout.timeCap)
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
                    val bestFit = LadderStrategy.pickFittingScheme(workout.exercises, buyIn, effectiveCfg, workout.timeCap)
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
            }

            else -> {
                // AMRAP: evaluate single-round flow against time cap
                val roundSec = workout.exercises.sumOf {
                    ScalingEngine.estimateSlotSeconds(it, workout.difficulty, workout.isPartner)
                }
                estimatedWorkSec = roundSec.roundToInt()
                val maxRoundSec = min(targetCapSec * 0.55, 330.0)
                capUtilizationPct = if (roundSec > 0.0) ((roundSec / targetCapSec) * 100.0).roundToInt() else 0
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
            }
        }

        // 5. FATIGUE & FLOW: Adjacent same-pattern and CLASH_TAGS (including Buy-In -> slot 0)
        val clashTransitions = computeClashTransitions(workout.exercises, buyIn?.exercise)
        val hasReorderingBenefit = workout.exercises.size >= 3 &&
            clashCost(WorkoutFixer.optimizeWodOrder(workout.exercises, buyIn?.exercise), buyIn?.exercise) <
            clashCost(workout.exercises, buyIn?.exercise)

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

        // POSITIVE STRENGTHS
        addPositiveStrengths(
            findings = findings,
            isStrength = false,
            checkSafety = options.checkEquipmentAndInjuries,
            hasRecent = options.checkRecentHistory && recentExerciseIds.isNotEmpty(),
            hasWeeklyHistory = options.checkRecentHistory && weeklySummary.sessionsLast7 >= 2
        )

        val metrics = WorkoutMetrics(
            estimatedWorkSeconds = estimatedWorkSec,
            targetCapSeconds = targetCapSec,
            capUtilizationPercent = capUtilizationPct,
            perStationEmomSeconds = perStationEmomSec,
            patternCounts = patternCounts,
            pushCount = pushCount,
            pullCount = pullCount,
            intensityCounts = intensityCounts,
            clashTransitions = clashTransitions,
            recentOverlapIds = recentOverlapIds,
            parsedLadderTotalReps = parsedLadderReps,
            parsedLadderRounds = parsedLadderRounds,
            weeklyLoad = weeklySummary
        )
        return finalizeCritique(findings, metrics)
    }

    private fun analyzeStrength(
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
            checkSafetyAndGear(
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

        addPositiveStrengths(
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
        return finalizeCritique(findings, metrics)
    }

    private fun checkSafetyAndGear(
        workout: Workout,
        config: WorkoutConfig,
        forbiddenTags: Set<String>,
        injuryMap: Map<String, List<String>>,
        allExercises: List<Exercise>,
        existingIds: Set<String>,
        findings: MutableList<CritiqueFinding>
    ) {
        val slotsToCheck = buildList {
            workout.buyIn?.let { add(Triple(-1, it, true)) }
            workout.exercises.forEachIndexed { idx, slot -> add(Triple(idx, slot, false)) }
        }
        slotsToCheck.forEach { (idx, slot, isBuyIn) ->
            val ex = slot.exercise
            val hitTags = if (forbiddenTags.isNotEmpty()) ex.tags.filter { it in forbiddenTags } else emptyList()
            if (hitTags.isNotEmpty()) {
                val matchedAreas = config.avoid.filter { area ->
                    val areaTags = injuryMap[area].orEmpty().toSet()
                    ex.tags.any { it in areaTags }
                }
                val rep = WorkoutFixer.findSafeReplacement(ex, existingIds, workout, config, allExercises, forbiddenTags, forBuyIn = isBuyIn)
                findings.add(
                    CritiqueFinding(
                        id = "inj_${if (isBuyIn) "buyin" else idx}",
                        code = CritiqueFindingCode.INJURY_CONFLICT,
                        severity = CritiqueSeverity.CRITICAL,
                        category = CritiqueCategory.SAFETY_AND_GEAR,
                        deduction = 18,
                        affectedIndices = if (isBuyIn) emptyList() else listOf(idx),
                        exerciseIds = listOf(ex.id),
                        tags = hitTags,
                        textArg = matchedAreas.joinToString(", "),
                        fix = rep?.let { CritiqueFix.SwapExercise(idx, it.id, isBuyIn = isBuyIn) }
                    )
                )
            }
            if (!hasRequiredEquipment(ex, config)) {
                val rep = WorkoutFixer.findSafeReplacement(ex, existingIds, workout, config, allExercises, forbiddenTags, forBuyIn = isBuyIn)
                val missingBenchOnly = "bench" in ex.tags && !config.equipment.bench && hasPrimaryEquipment(ex, config)
                findings.add(
                    CritiqueFinding(
                        id = "gear_${if (isBuyIn) "buyin" else idx}",
                        code = if (missingBenchOnly) CritiqueFindingCode.MISSING_BENCH else CritiqueFindingCode.MISSING_EQUIPMENT,
                        severity = CritiqueSeverity.CRITICAL,
                        category = CritiqueCategory.SAFETY_AND_GEAR,
                        deduction = 14,
                        affectedIndices = if (isBuyIn) emptyList() else listOf(idx),
                        exerciseIds = listOf(ex.id),
                        textArg = if (missingBenchOnly) "Bench" else ex.equipment,
                        fix = rep?.let { CritiqueFix.SwapExercise(idx, it.id, isBuyIn = isBuyIn) }
                    )
                )
            }
        }
    }

    private fun hasPrimaryEquipment(ex: Exercise, config: WorkoutConfig): Boolean {
        val eq = config.equipment
        return when (ex.equipment) {
            "Barbell" -> eq.barbell
            "Dumbbell" -> eq.dumbbell
            "Kettlebell" -> eq.kettlebell
            "PullupBar" -> eq.pullupBar
            "Rings" -> eq.rings
            "Box" -> eq.box
            "JumpRope" -> eq.jumpRope
            "Machine" -> eq.machine
            else -> true
        }
    }

    private fun hasRequiredEquipment(ex: Exercise, config: WorkoutConfig): Boolean =
        hasPrimaryEquipment(ex, config) && (!("bench" in ex.tags) || config.equipment.bench)

    private fun computeClashTransitions(
        exercises: List<WorkoutExercise>,
        buyIn: Exercise?
    ): List<ClashTransition> {
        val result = mutableListOf<ClashTransition>()
        if (buyIn != null && exercises.isNotEmpty()) {
            val first = exercises.first().exercise
            val samePat = if (buyIn.pattern == first.pattern) buyIn.pattern else null
            val shared = sharedClashTags(buyIn, first)
            if (samePat != null || shared.isNotEmpty()) {
                result.add(
                    ClashTransition(
                        fromIndex = -1,
                        toIndex = 0,
                        fromBuyIn = true,
                        fromExerciseId = buyIn.id,
                        toExerciseId = first.id,
                        samePattern = samePat,
                        sharedClashTags = shared
                    )
                )
            }
        }
        for (i in 0 until exercises.lastIndex) {
            val a = exercises[i].exercise
            val b = exercises[i + 1].exercise
            val samePat = if (a.pattern == b.pattern) a.pattern else null
            val shared = sharedClashTags(a, b)
            if (samePat != null || shared.isNotEmpty()) {
                result.add(
                    ClashTransition(
                        fromIndex = i,
                        toIndex = i + 1,
                        fromBuyIn = false,
                        fromExerciseId = a.id,
                        toExerciseId = b.id,
                        samePattern = samePat,
                        sharedClashTags = shared
                    )
                )
            }
        }
        return result
    }

    private fun sharedClashTags(a: Exercise, b: Exercise): List<String> {
        val aSet = a.tags.filter { it in WorkoutConfigConstants.CLASH_TAGS }.toSet()
        return b.tags.filter { it in aSet }.distinct()
    }

    private fun clashCost(exercises: List<WorkoutExercise>, buyIn: Exercise?): Int {
        var total = 0
        if (buyIn != null && exercises.isNotEmpty()) {
            total += WorkoutFixer.transitionPenalty(buyIn, exercises.first().exercise)
        }
        for (i in 0 until exercises.lastIndex) {
            total += WorkoutFixer.transitionPenalty(exercises[i].exercise, exercises[i + 1].exercise)
        }
        return total
    }

    private fun addPositiveStrengths(
        findings: MutableList<CritiqueFinding>,
        isStrength: Boolean,
        checkSafety: Boolean,
        hasRecent: Boolean,
        hasWeeklyHistory: Boolean = false
    ) {
        if (checkSafety && findings.none { it.category == CritiqueCategory.SAFETY_AND_GEAR }) {
            findings.add(
                CritiqueFinding(
                    id = "pass_safety",
                    code = CritiqueFindingCode.PASS_SAFETY,
                    severity = CritiqueSeverity.STRENGTH,
                    category = CritiqueCategory.SAFETY_AND_GEAR
                )
            )
        }
        if (findings.none { it.category == CritiqueCategory.PACING_AND_FORMAT && it.severity != CritiqueSeverity.STRENGTH }) {
            findings.add(
                CritiqueFinding(
                    id = "pass_pacing",
                    code = CritiqueFindingCode.PASS_PACING,
                    severity = CritiqueSeverity.STRENGTH,
                    category = CritiqueCategory.PACING_AND_FORMAT
                )
            )
        }
        if (findings.none { it.category == CritiqueCategory.FATIGUE_AND_FLOW }) {
            findings.add(
                CritiqueFinding(
                    id = "pass_flow",
                    code = if (isStrength) CritiqueFindingCode.PASS_STRENGTH_ORDER else CritiqueFindingCode.PASS_FLOW,
                    severity = CritiqueSeverity.STRENGTH,
                    category = CritiqueCategory.FATIGUE_AND_FLOW
                )
            )
        }
        if (findings.none { it.category == CritiqueCategory.MOVEMENT_BALANCE }) {
            findings.add(
                CritiqueFinding(
                    id = "pass_balance",
                    code = CritiqueFindingCode.PASS_BALANCE,
                    severity = CritiqueSeverity.STRENGTH,
                    category = CritiqueCategory.MOVEMENT_BALANCE
                )
            )
        }
        if (hasRecent && findings.none { it.code == CritiqueFindingCode.RECENT_HISTORY_OVERLAP }) {
            findings.add(
                CritiqueFinding(
                    id = "pass_variety",
                    code = CritiqueFindingCode.PASS_VARIETY,
                    severity = CritiqueSeverity.STRENGTH,
                    category = CritiqueCategory.RECOVERY_AND_VARIETY
                )
            )
        }
        val weeklyIssueCodes = setOf(
            CritiqueFindingCode.WEEKLY_CONSECUTIVE_STACK,
            CritiqueFindingCode.WEEKLY_PULL_NEGLECTED,
            CritiqueFindingCode.WEEKLY_HIGH_FREQUENCY_FATIGUE
        )
        if (hasWeeklyHistory && findings.none { it.code in weeklyIssueCodes }) {
            findings.add(
                CritiqueFinding(
                    id = "pass_weekly",
                    code = CritiqueFindingCode.PASS_WEEKLY_BALANCE,
                    severity = CritiqueSeverity.STRENGTH,
                    category = CritiqueCategory.RECOVERY_AND_VARIETY
                )
            )
        }
    }

    private fun finalizeCritique(
        findings: List<CritiqueFinding>,
        metrics: WorkoutMetrics
    ): WorkoutCritique {
        val byCategory = findings.groupBy { it.category }
        var totalDeduction = 0
        for ((cat, list) in byCategory) {
            val cap = PILLAR_MAX_DEDUCTION[cat] ?: 15
            totalDeduction += min(cap, list.sumOf { it.deduction })
        }
        val score = (100 - totalDeduction).coerceIn(0, 100)
        val hasCritical = findings.any { it.severity == CritiqueSeverity.CRITICAL }
        val grade = when {
            score < 50 -> CritiqueGrade.HIGH_RISK
            hasCritical -> CritiqueGrade.NEEDS_WORK
            score >= 85 -> CritiqueGrade.DIALED_IN
            score >= 70 -> CritiqueGrade.SOLID
            else -> CritiqueGrade.NEEDS_WORK
        }
        val sorted = findings.sortedWith(
            compareBy<CritiqueFinding> {
                when (it.severity) {
                    CritiqueSeverity.CRITICAL -> 0
                    CritiqueSeverity.WARNING -> 1
                    CritiqueSeverity.SUGGESTION -> 2
                    CritiqueSeverity.STRENGTH -> 3
                }
            }.thenByDescending { it.deduction }
        )
        return WorkoutCritique(
            score = score,
            grade = grade,
            metrics = metrics,
            findings = sorted,
            isEmpty = false
        )
    }
}
