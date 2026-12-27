package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.RepValue

/**
 * Pure Kotlin immutable models for the offline Workout Critique & Auto-Fix engine.
 * Zero Android or Compose imports.
 */
data class CritiqueOptions(
    val checkEquipmentAndInjuries: Boolean = true,
    val checkRecentHistory: Boolean = true
)

enum class CritiqueSeverity {
    CRITICAL,
    WARNING,
    SUGGESTION,
    STRENGTH
}

enum class CritiqueCategory {
    SAFETY_AND_GEAR,
    PACING_AND_FORMAT,
    FATIGUE_AND_FLOW,
    MOVEMENT_BALANCE,
    DIFFICULTY_READINESS,
    RECOVERY_AND_VARIETY
}

enum class CritiqueGrade {
    DIALED_IN,
    SOLID,
    NEEDS_WORK,
    HIGH_RISK
}

enum class CritiqueFindingCode {
    EMPTY_WORKOUT,
    INJURY_CONFLICT,
    MISSING_EQUIPMENT,
    MISSING_BENCH,
    DUPLICATE_EXERCISE,
    INVALID_BUY_IN_FORMAT,
    BUY_IN_EXCLUDED_MOVE,
    BUY_IN_TOO_LONG,
    DEATH_BY_MULTI_MOVE,
    DEATH_BY_FIXED_MOVE,
    DEATH_BY_HIGH_SKILL,
    DEATH_BY_LONG_CAP,
    TABATA_SLOW_MOVE,
    TABATA_CAP_OUT_OF_RANGE,
    INTERVAL_UNEVEN_ROTATION,
    INTERVAL_UNREACHED_STATIONS,
    EMOM_STATION_OVER_BUDGET,
    WORKOUT_OVER_CAP,
    WORKOUT_UNDER_CAP,
    AMRAP_ROUND_TOO_LONG,
    AMRAP_ROUND_TOO_SHORT,
    LADDER_FIXED_HEAVY,
    ADJACENT_SAME_PATTERN,
    ADJACENT_CLASH_TAGS,
    PUSH_PULL_IMBALANCE,
    SINGLE_PATTERN_STACK,
    DIFFICULTY_SKILL_MISMATCH,
    DIFFICULTY_VERY_HIGH_EXCESS,
    STRENGTH_METCON_LEAK,
    STRENGTH_ORDER_INVERTED,
    STRENGTH_SUPERSET_CLASH,
    STRENGTH_GOAL_MISMATCH,
    STRENGTH_DURATION_OVER,
    STRENGTH_DURATION_UNDER,
    STRENGTH_MUSCLE_OVERLOAD,
    STRENGTH_ANTAGONIST_IMBALANCE,
    RECENT_HISTORY_OVERLAP,
    WEEKLY_CONSECUTIVE_STACK,
    WEEKLY_PULL_NEGLECTED,
    WEEKLY_HIGH_FREQUENCY_FATIGUE,
    MISSING_WARMUP,
    // Positive coaching strengths
    PASS_SAFETY,
    PASS_PACING,
    PASS_FLOW,
    PASS_BALANCE,
    PASS_STRENGTH_ORDER,
    PASS_VARIETY,
    PASS_WEEKLY_BALANCE
}

data class ClashTransition(
    val fromIndex: Int,
    val toIndex: Int,
    val fromBuyIn: Boolean = false,
    val fromExerciseId: String,
    val toExerciseId: String,
    val samePattern: String? = null,
    val sharedClashTags: List<String> = emptyList()
)

sealed class CritiqueFix {
    data object RemoveInvalidBuyIn : CritiqueFix()
    data class TrimDeathByToSingle(val keepIndex: Int) : CritiqueFix()
    data object ConvertDeathByToEmom : CritiqueFix()
    data class SwapExercise(
        val index: Int,
        val replacementId: String,
        val isBuyIn: Boolean = false
    ) : CritiqueFix()
    data class RemoveDuplicate(val index: Int) : CritiqueFix()
    data object ReorderForFlow : CritiqueFix()
    data class ScaleReps(
        val index: Int,
        val newReps: RepValue,
        val isBuyIn: Boolean = false
    ) : CritiqueFix()
    data class AdjustRounds(val newRounds: Int) : CritiqueFix()
    data class AdjustTimeCap(val newTimeCap: Int, val newRounds: Int? = null) : CritiqueFix()
    data class AdjustLadderScheme(val scheme: String, val rounds: Int) : CritiqueFix()
    data object ApplyDifficultySubstitutions : CritiqueFix()
    data class AlignStrengthPrescription(
        val index: Int,
        val sets: Int,
        val repRange: String,
        val restSeconds: Int,
        val rpeTarget: String
    ) : CritiqueFix()
    data class UnlinkClashingSuperset(val groupPrefix: String) : CritiqueFix()
    data object AttachWarmup : CritiqueFix()
}

data class CritiqueFinding(
    val id: String,
    val code: CritiqueFindingCode,
    val severity: CritiqueSeverity,
    val category: CritiqueCategory,
    val deduction: Int = 0,
    val affectedIndices: List<Int> = emptyList(),
    val exerciseIds: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val primaryValue: Int = 0,
    val secondaryValue: Int = 0,
    val textArg: String = "",
    val secondaryTextArg: String = "",
    val fix: CritiqueFix? = null
)

data class WorkoutMetrics(
    val estimatedWorkSeconds: Int = 0,
    val targetCapSeconds: Int = 0,
    val capUtilizationPercent: Int = 0,
    val perStationEmomSeconds: List<Int> = emptyList(),
    val patternCounts: Map<String, Int> = emptyMap(),
    val pushCount: Int = 0,
    val pullCount: Int = 0,
    val intensityCounts: Map<String, Int> = emptyMap(),
    val clashTransitions: List<ClashTransition> = emptyList(),
    val muscleSetCounts: Map<String, Int> = emptyMap(),
    val totalHardSets: Int = 0,
    val recentOverlapIds: Set<String> = emptySet(),
    val parsedLadderTotalReps: Int? = null,
    val parsedLadderRounds: Int? = null,
    val weeklyLoad: WeeklyLoadSummary = WeeklyLoadSummary()
)

data class WorkoutCritique(
    val score: Int,
    val grade: CritiqueGrade,
    val metrics: WorkoutMetrics,
    val findings: List<CritiqueFinding>,
    val isEmpty: Boolean = false
) {
    val criticalCount: Int get() = findings.count { it.severity == CritiqueSeverity.CRITICAL }
    val warningCount: Int get() = findings.count { it.severity == CritiqueSeverity.WARNING }
    val suggestionCount: Int get() = findings.count { it.severity == CritiqueSeverity.SUGGESTION }
    val strengthCount: Int get() = findings.count { it.severity == CritiqueSeverity.STRENGTH }
    val fixableCount: Int get() = findings.count { it.fix != null }
}
