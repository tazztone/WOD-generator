package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.Exercise
import com.wodgen.ultimate.data.Workout
import com.wodgen.ultimate.data.WorkoutConfig
import com.wodgen.ultimate.data.WorkoutConfigConstants
import com.wodgen.ultimate.data.WorkoutExercise
import kotlin.math.min

/**
 * Shared pure-Kotlin safety, clash, positive-strength, and final scoring helpers
 * used by WOD and Strength workout analyzers.
 */
internal object WorkoutAnalyzerSupport {
    private val PILLAR_MAX_DEDUCTION = mapOf(
        CritiqueCategory.SAFETY_AND_GEAR to 30,
        CritiqueCategory.PACING_AND_FORMAT to 25,
        CritiqueCategory.FATIGUE_AND_FLOW to 20,
        CritiqueCategory.MOVEMENT_BALANCE to 15,
        CritiqueCategory.DIFFICULTY_READINESS to 15,
        CritiqueCategory.RECOVERY_AND_VARIETY to 15
    )

    fun checkSafetyAndGear(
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

    fun hasPrimaryEquipment(ex: Exercise, config: WorkoutConfig): Boolean {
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

    fun hasRequiredEquipment(ex: Exercise, config: WorkoutConfig): Boolean =
        hasPrimaryEquipment(ex, config) && (!("bench" in ex.tags) || config.equipment.bench)

    fun computeClashTransitions(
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

    fun clashCost(exercises: List<WorkoutExercise>, buyIn: Exercise?): Int {
        var total = 0
        if (buyIn != null && exercises.isNotEmpty()) {
            total += WorkoutFixer.transitionPenalty(buyIn, exercises.first().exercise)
        }
        for (i in 0 until exercises.lastIndex) {
            total += WorkoutFixer.transitionPenalty(exercises[i].exercise, exercises[i + 1].exercise)
        }
        return total
    }

    fun addPositiveStrengths(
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

    fun finalizeCritique(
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
