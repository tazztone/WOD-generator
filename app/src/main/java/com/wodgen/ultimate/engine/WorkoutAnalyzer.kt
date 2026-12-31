package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.HistoryEntry
import com.wodgen.ultimate.data.RepValue
import com.wodgen.ultimate.data.TrainingMode
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutExercise
import java.util.UUID

/**
 * Pure Kotlin offline Workout Critique & Programming Analyzer facade.
 * Evaluates any custom, generated, or logged WOD or Strength workout across 6 coaching pillars
 * using WOD Gen's local biomechanics, pacing, safety, and balance rules. Zero Android/Compose imports.
 */
object WorkoutAnalyzer {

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
            StrengthWorkoutAnalyzer.analyze(workout, config, options, allExercises, injuryMap, recentExerciseIds, weeklySummary)
        } else {
            WodWorkoutAnalyzer.analyze(workout, config, options, allExercises, injuryMap, recentExerciseIds, weeklySummary)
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
}
